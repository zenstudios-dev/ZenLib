#!/usr/bin/env python3
"""Reproducible live-server runtime verification for ZenLib across Paper, Purpur, and Folia.

Downloads official server JARs (verifying SHA-256 or MD5 checksums) or reuses verified local
caches, launches isolated loopback servers, executes ZenLibVerifier + real dependent plugin
ZenVeinMine + negative dependency/version probes, and writes structured results.

Requires --accept-eula to acknowledge https://aka.ms/MinecraftEULA for disposable servers.
"""
import argparse
import hashlib
import json
import os
from pathlib import Path
import queue
import shutil
import subprocess
import threading
import time
import urllib.request
import zipfile

ROOT = Path(__file__).resolve().parents[1]
WORKSPACE = ROOT.parent
OUTPUT = ROOT / "build/runtime-verification"
REPORT = ROOT / "docs/runtime-verification.json"
AGENT = "ZenLib-RuntimeVerifier/0.1.0"

DEFAULT_TARGETS = [
    ("paper", "1.21"),
    ("paper", "1.21.11"),
    ("paper", "26.3"),
    ("paper", "26.4.1"),
    ("purpur", "26.4.1"),
    ("folia", "26.3"),
]

FATAL_PATTERNS = (
    "NoSuchMethodError",
    "NoClassDefFoundError",
    "LinkageError",
    "UnsupportedClassVersionError",
    "Thread failed main thread check",
    "Error occurred while enabling ZenLib",
    "Error occurred while disabling ZenLib",
    "Error occurred while enabling ZenLibVerifier",
    "Error occurred while enabling ZenVeinMine",
)


def fetch(url: str) -> bytes:
    req = urllib.request.Request(url, headers={"User-Agent": AGENT})
    with urllib.request.urlopen(req, timeout=120) as resp:
        return resp.read()


def fetch_json(url: str):
    return json.loads(fetch(url))


def resolve_server_download(platform: str, version: str):
    if platform == "purpur":
        info = fetch_json(f"https://api.purpurmc.org/v2/purpur/{version}/latest")
        build = str(info["build"])
        return (
            f"https://api.purpurmc.org/v2/purpur/{version}/{build}/download",
            "md5",
            info["md5"],
            build,
            info.get("metadata", {}).get("type", "unknown"),
        )
    builds = fetch_json(
        f"https://fill.papermc.io/v3/projects/{platform}/versions/{version}/builds"
    )
    latest = max(builds, key=lambda b: b["id"])
    dl = latest["downloads"]["server:default"]
    return (
        dl["url"],
        "sha256",
        dl["checksums"]["sha256"],
        str(latest["id"]),
        latest.get("channel", "UNKNOWN"),
    )


def ensure_server_jar(platform: str, version: str, target_dir: Path, cache_dirs: list[Path]):
    url, algo, checksum, build, channel = resolve_server_download(platform, version)
    jar = target_dir / "server.jar"
    if jar.exists() and hashlib.new(algo, jar.read_bytes()).hexdigest() == checksum:
        return jar, build, channel

    for cdir in cache_dirs:
        candidate = cdir / f"{platform}-{version}" / "server.jar"
        if candidate.is_file() and hashlib.new(algo, candidate.read_bytes()).hexdigest() == checksum:
            shutil.copy2(candidate, jar)
            return jar, build, channel

    payload = fetch(url)
    actual = hashlib.new(algo, payload).hexdigest()
    if actual != checksum:
        raise ValueError(f"Checksum mismatch for {platform} {version}: {actual} != {checksum}")
    jar.write_bytes(payload)
    return jar, build, channel


def copy_zenlib_for_folia_probe(src_jar: Path, dst_jar: Path, inject_folia: bool):
    if not inject_folia:
        shutil.copy2(src_jar, dst_jar)
        return
    with zipfile.ZipFile(src_jar, "r") as zin, zipfile.ZipFile(dst_jar, "w", zipfile.ZIP_DEFLATED) as zout:
        for item in zin.infolist():
            data = zin.read(item.filename)
            if item.filename == "paper-plugin.yml":
                text = data.decode("utf-8")
                if "folia-supported:" not in text:
                    text = text.rstrip() + "\nfolia-supported: true\n"
                data = text.encode("utf-8")
            zout.writestr(item, data)


def write_server_config(server_dir: Path):
    (server_dir / "eula.txt").write_text("eula=true\n", encoding="utf-8")
    (server_dir / "server.properties").write_text(
        "server-ip=127.0.0.1\n"
        "server-port=0\n"
        "online-mode=false\n"
        "white-list=false\n"
        "spawn-protection=0\n"
        "view-distance=2\n"
        "simulation-distance=2\n"
        "spawn-animals=false\n"
        "spawn-monsters=false\n"
        "generate-structures=false\n"
        "level-type=minecraft:flat\n"
        "max-tick-time=-1\n",
        encoding="utf-8",
    )


def run_server(
    server_dir: Path,
    java_bin: str,
    log_path: Path,
    stop_condition,
    timeout_s: int = 180,
):
    lines_q: queue.Queue[str] = queue.Queue()
    process = subprocess.Popen(
        [
            java_bin,
            "-Xms256M",
            "-Xmx1G",
            "-XX:ActiveProcessorCount=4",
            "-jar",
            "server.jar",
            "--nogui",
        ],
        cwd=server_dir,
        stdin=subprocess.PIPE,
        stdout=subprocess.PIPE,
        stderr=subprocess.STDOUT,
        text=True,
    )
    all_lines: list[str] = []

    def reader():
        assert process.stdout is not None
        with log_path.open("w", encoding="utf-8") as out:
            for line in process.stdout:
                out.write(line)
                out.flush()
                all_lines.append(line)
                lines_q.put(line)

    t = threading.Thread(target=reader, daemon=True)
    t.start()
    deadline = time.monotonic() + timeout_s
    seen_done = False
    condition_met = False
    try:
        while time.monotonic() < deadline:
            try:
                line = lines_q.get(timeout=0.5)
            except queue.Empty:
                if process.poll() is not None:
                    break
                continue
            if "Done (" in line:
                seen_done = True
            if seen_done and stop_condition(all_lines):
                condition_met = True
                break
        if process.poll() is None:
            assert process.stdin is not None
            process.stdin.write("stop\n")
            process.stdin.flush()
            process.wait(timeout=60)
    finally:
        if process.poll() is None:
            process.kill()
            process.wait()
        t.join(timeout=5)

    return process.returncode, "".join(all_lines), seen_done, condition_met


def verify_target(
    platform: str,
    version: str,
    java21: str,
    java25: str,
    zenlib_jar: Path,
    verifier_jar: Path,
    incompatible_jar: Path,
    dependent_jar: Path | None,
    cache_dirs: list[Path],
    inject_folia_flag: bool,
):
    server_dir = OUTPUT / f"{platform}-{version}"
    if server_dir.exists():
        # Preserve cached server.jar and libraries/versions cache while resetting plugins & worlds
        for sub in ("plugins", "world", "world_nether", "world_the_end", "logs"):
            p = server_dir / sub
            if p.exists():
                shutil.rmtree(p)
    server_dir.mkdir(parents=True, exist_ok=True)
    log_path = server_dir / "console.log"
    java_bin = java25 if version.startswith("26.") else java21

    result = {
        "platform": platform,
        "minecraft": version,
        "java": java_bin,
    }
    try:
        _, build, channel = ensure_server_jar(platform, version, server_dir, cache_dirs)
        result["build"] = build
        result["channel"] = channel
        plugins_dir = server_dir / "plugins"
        plugins_dir.mkdir(exist_ok=True)
        copy_zenlib_for_folia_probe(
            zenlib_jar, plugins_dir / zenlib_jar.name, inject_folia_flag and platform == "folia"
        )
        shutil.copy2(verifier_jar, plugins_dir / verifier_jar.name)
        shutil.copy2(incompatible_jar, plugins_dir / incompatible_jar.name)
        test_dependent = dependent_jar is not None and platform != "folia"
        if test_dependent and dependent_jar is not None:
            shutil.copy2(dependent_jar, plugins_dir / dependent_jar.name)

        write_server_config(server_dir)

        def ready_to_stop(lines: list[str]) -> bool:
            return any("ZENLIB_VERIFY_SUMMARY:" in l for l in lines)

        rc, text, seen_done, summary_seen = run_server(server_dir, java_bin, log_path, ready_to_stop)

        zenlib_enabled = "ZenLib 0.1.0-SNAPSHOT enabled on " in text
        zenlib_disabled = "ZenLib disabled." in text
        verifier_passed = "ZENLIB_VERIFY_SUMMARY: PASSED" in text
        config_messages_passed = "ZENLIB_VERIFY_CONFIG_MESSAGES: PASSED" in text
        lifecycle_passed = "ZENLIB_VERIFY_LIFECYCLE: PASSED" in text
        schedulers_passed = "ZENLIB_VERIFY_SCHEDULERS: PASSED" in text
        incompatible_detected = "ZENLIB_INCOMPATIBLE_PROBE: Detected incompatible ZenLib API" in text
        incompatible_unexpected = "ZENLIB_INCOMPATIBLE_PROBE: UNEXPECTED_ENABLE" in text
        dependent_enabled = (
            ("ZenVeinMine 0.1.0-SNAPSHOT foundation enabled (ZenLib 0.1.0-SNAPSHOT)." in text)
            if test_dependent
            else None
        )
        platform_line = next(
            (l.strip() for l in text.splitlines() if "ZENLIB_VERIFY_PLATFORM:" in l), ""
        )
        expected_type = f"type={platform.upper()}"
        platform_accurate = expected_type in platform_line
        if platform == "folia":
            platform_accurate = platform_accurate and "regionized=true" in platform_line
        else:
            platform_accurate = platform_accurate and "regionized=false" in platform_line

        fatal_hits = [p for p in FATAL_PATTERNS if p in text]
        passed = (
            rc == 0
            and seen_done
            and summary_seen
            and zenlib_enabled
            and zenlib_disabled
            and verifier_passed
            and config_messages_passed
            and lifecycle_passed
            and schedulers_passed
            and incompatible_detected
            and not incompatible_unexpected
            and platform_accurate
            and (dependent_enabled is not False)
            and not fatal_hits
        )

        result.update(
            status="passed" if passed else "failed",
            exit_code=rc,
            zenlib_enabled=zenlib_enabled,
            zenlib_disabled=zenlib_disabled,
            verifier_passed=verifier_passed,
            config_messages_passed=config_messages_passed,
            lifecycle_passed=lifecycle_passed,
            schedulers_passed=schedulers_passed,
            incompatible_probe_passed=incompatible_detected and not incompatible_unexpected,
            dependent_plugin_enabled=dependent_enabled,
            platform_detection=platform_line,
            platform_accurate=platform_accurate,
            fatal_errors=fatal_hits,
            log=str(log_path.relative_to(ROOT)),
        )
    except Exception as error:
        result.update(status="failed", error=str(error), log=str(log_path.relative_to(ROOT)))

    print(f"[{result['status'].upper()}] {platform} {version} (build {result.get('build', '?')})", flush=True)
    return result


def verify_missing_dependency(
    platform: str,
    version: str,
    java21: str,
    java25: str,
    dependent_jar: Path,
    cache_dirs: list[Path],
):
    server_dir = OUTPUT / f"missing-dep-{platform}-{version}"
    for sub in ("plugins", "world", "world_nether", "world_the_end", "logs"):
        p = server_dir / sub
        if p.exists():
            shutil.rmtree(p)
    server_dir.mkdir(parents=True, exist_ok=True)
    log_path = server_dir / "console.log"
    java_bin = java25 if version.startswith("26.") else java21

    result = {
        "scenario": "missing-zenlib-dependency",
        "platform": platform,
        "minecraft": version,
    }
    try:
        _, build, channel = ensure_server_jar(platform, version, server_dir, cache_dirs)
        result["build"] = build
        result["channel"] = channel
        plugins_dir = server_dir / "plugins"
        plugins_dir.mkdir(exist_ok=True)
        shutil.copy2(dependent_jar, plugins_dir / dependent_jar.name)
        write_server_config(server_dir)

        rc, text, seen_done, _ = run_server(server_dir, java_bin, log_path, lambda _: True, timeout_s=120)
        missing_reported = (
            "ZenLib" in text
            and any(
                marker in text
                for marker in (
                    "Unknown/missing dependency plugins",
                    "missing required dependencies",
                    "Missing dependency",
                    "Cannot load",
                    "Unknown dependency",
                )
            )
        )
        not_enabled = "ZenVeinMine 0.1.0-SNAPSHOT foundation enabled" not in text
        passed = rc == 0 and seen_done and missing_reported and not_enabled
        result.update(
            status="passed" if passed else "failed",
            exit_code=rc,
            missing_dependency_reported=missing_reported,
            dependent_blocked=not_enabled,
            log=str(log_path.relative_to(ROOT)),
        )
    except Exception as error:
        result.update(status="failed", error=str(error), log=str(log_path.relative_to(ROOT)))

    print(f"[{result['status'].upper()}] missing-dep {platform} {version}", flush=True)
    return result


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--accept-eula", action="store_true", required=True)
    parser.add_argument("--java21", default="/usr/lib/jvm/java-21-openjdk/bin/java")
    parser.add_argument("--java25", default="/usr/lib/jvm/java-25-openjdk/bin/java")
    parser.add_argument("--inject-folia-flag", action="store_true")
    parser.add_argument("--target", action="append", help="platform@version, e.g. paper@26.4.1")
    args = parser.parse_args()

    zenlib_jar = ROOT / "build/libs/ZenLib-0.1.0-SNAPSHOT.jar"
    verifier_jar = ROOT / "build/verification/ZenLibVerifier-0.1.0-SNAPSHOT.jar"
    incompatible_jar = ROOT / "build/verification/ZenLibIncompatibleProbe-0.1.0-SNAPSHOT.jar"
    dependent_jar = WORKSPACE / "ZenVeinMine/build/libs/ZenVeinMine-0.1.0-SNAPSHOT.jar"

    for required in (zenlib_jar, verifier_jar, incompatible_jar):
        if not required.is_file():
            raise SystemExit(f"Missing artifact {required}. Run ./gradlew build serverTestJars first.")

    targets = (
        [tuple(t.split("@", 1)) for t in args.target] if args.target else DEFAULT_TARGETS
    )
    cache_dirs = [WORKSPACE / "ZenTPA/build/compatibility"]
    OUTPUT.mkdir(parents=True, exist_ok=True)
    REPORT.parent.mkdir(parents=True, exist_ok=True)

    results = []
    for platform, version in targets:
        results.append(
            verify_target(
                platform,
                version,
                args.java21,
                args.java25,
                zenlib_jar,
                verifier_jar,
                incompatible_jar,
                dependent_jar if dependent_jar.is_file() else None,
                cache_dirs,
                args.inject_folia_flag,
            )
        )

    negative = None
    if dependent_jar.is_file():
        negative = verify_missing_dependency(
            "paper", "26.3", args.java21, args.java25, dependent_jar, cache_dirs
        )

    report = {
        "zenlib_jar_sha256": hashlib.sha256(zenlib_jar.read_bytes()).hexdigest(),
        "targets": results,
        "negative_tests": [negative] if negative else [],
    }
    REPORT.write_text(json.dumps(report, indent=2) + "\n", encoding="utf-8")
    print(f"Wrote report to {REPORT}")

    failed = [r for r in results if r["status"] != "passed"]
    if negative and negative["status"] != "passed":
        failed.append(negative)
    if failed:
        raise SystemExit(1)


if __name__ == "__main__":
    main()
