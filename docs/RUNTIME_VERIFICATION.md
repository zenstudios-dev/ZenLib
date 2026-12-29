# ZenLib Runtime Verification

This document records the reproducible live-server integration testing environment, procedures, verified results, and remaining limitations for **ZenLib `0.1.0-SNAPSHOT`**.

---

## 1. Test Environment & Reproducibility

Live server verification is automated by [scripts/runtime_verify.py](../scripts/runtime_verify.py) using disposable loopback servers under ignored `build/runtime-verification/`.

Two test-only fixture plugins (compiled from `src/serverTest/` and **never** included in `ZenLib-0.1.0-SNAPSHOT.jar`) plus an actual dependent plugin (`ZenVeinMine-0.1.0-SNAPSHOT.jar`) exercise ZenLib on real server instances:

1. **`ZenLibVerifier`** (`build/verification/ZenLibVerifier-0.1.0-SNAPSHOT.jar`) — verifies:
   - Cross-classloader API access (`ServicesManager.load(ZenLibApi.class)` equals `ZenLibProvider.get()`).
   - Accurate `PlatformType`, Minecraft version, Java version, and `regionizedMultithreading` capability detection.
   - `ZenScheduler`: global (immediate, delayed, repeating + cancel, `isGlobalTickThread`), async (immediate, delayed, repeating + cancel), cross-region at chunks `(0, 0)` and `(100, 100)` (1,600 blocks apart; `isOwnedByCurrentRegion`, delayed, repeating + cancel), and entity scheduling on a spawned `ArmorStand` (`isOwnedByCurrentRegion` + `retired` callback after entity removal).
   - `ConfigService`: v1 -> v2 schema migration preserving user values, `.v1.bak` backup creation, and transactional invalid-reload rejection.
   - `MessageService`: multi-locale fallback (`es_MX -> es -> en_US`), untrusted MiniMessage injection escaping (`<click:run_command:/op>` rendered literally), and Adventure `Audience` delivery to console.
   - `PluginLifecycle` & `ServiceRegistry`: LIFO disposal order, service unregistration, and bulk task cancellation (`activeTaskCount == 0`).
   - Incompatible version diagnostic rejection (`ZenLibProvider.requireCompatible(ZenVersion.parse("99.0.0"))`).
2. **`ZenLibIncompatibleProbe`** (`build/verification/ZenLibIncompatibleProbe-0.1.0-SNAPSHOT.jar`) — separate dependent plugin requiring ZenLib `99.0.0`; verifies clean error logging and self-disable without crashing the server.
3. **`ZenVeinMine`** (`../ZenVeinMine/build/libs/ZenVeinMine-0.1.0-SNAPSHOT.jar`) — real dependent Zen Studios plugin verifying load ordering (`load: BEFORE`), cross-classloader API access, and Paper's missing-dependency rejection when ZenLib is absent.

### Reproducing Locally

```bash
# 1. Build ZenLib, test fixtures, and ZenVeinMine
(cd ZenLib && ./gradlew clean check build serverTestJars --no-daemon)
(cd ZenVeinMine && ./gradlew clean check build --no-daemon)

# 2. Run live server verification (acknowledging https://aka.ms/MinecraftEULA for disposable servers)
python3 ZenLib/scripts/runtime_verify.py --accept-eula \
  --java21 /usr/lib/jvm/java-21-openjdk/bin/java \
  --java25 /usr/lib/jvm/java-25-openjdk/bin/java
```

Machine-readable results are written to [docs/runtime-verification.json](runtime-verification.json).

---

## 2. Verified Live Server Matrix

Verified on **2026-12-28** using the identical production JAR (`ZenLib-0.1.0-SNAPSHOT.jar`, Java 21 bytecode, `paper-plugin.yml` with `folia-supported: true`).

| Platform | Minecraft | Build & Channel | Server Java | ZenLib Start/Stop | Platform Detection | Schedulers & Cross-Region | Config & Messages | Lifecycle & Cleanup | Dependent / Probes | Result |
|---|---|---|---|---|---|---|---|---|---|---|
| Paper | 1.21 | `#130` (STABLE) | Java 21 | Passed | `PAPER`, `regionized=false` | Passed | Passed | Passed | `ZenVeinMine` + IncompatibleProbe passed | **PASSED** |
| Paper | 1.21.11 | `#133` (STABLE) | Java 21 | Passed | `PAPER`, `regionized=false` | Passed | Passed | Passed | `ZenVeinMine` + IncompatibleProbe passed | **PASSED** |
| Paper | 26.3 | `#278` (STABLE) | Java 25 | Passed | `PAPER`, `regionized=false` | Passed | Passed | Passed | `ZenVeinMine` + IncompatibleProbe passed | **PASSED** |
| Paper | 26.4.1 | `#93` (BETA) | Java 25 | Passed | `PAPER`, `regionized=false` | Passed | Passed | Passed | `ZenVeinMine` + IncompatibleProbe passed | **PASSED** |
| Purpur | 26.4.1 | `#2669` (experimental) | Java 25 | Passed | `PURPUR`, `regionized=false` | Passed | Passed | Passed | `ZenVeinMine` + IncompatibleProbe passed | **PASSED** |
| Folia | 26.3 | `#31` (STABLE) | Java 25 | Passed | `FOLIA`, `regionized=true` | Passed (chunks `(0,0)` & `(100,100)` + entity) | Passed | Passed | IncompatibleProbe passed | **PASSED** |

### Negative Dependency Verification

| Scenario | Server | Expected Behavior | Result |
|---|---|---|---|
| Missing `ZenLib` JAR with `ZenVeinMine` installed | Paper 26.3 `#278` (Java 25) | Paper logs `UnknownDependencyException: Unknown/missing dependency plugins: [ZenLib]` and blocks `ZenVeinMine` from loading | **PASSED** |
| Incompatible minimum ZenLib version (`99.0.0`) | All 6 targets above | `ZenLibIncompatibleProbe` logs clear version mismatch diagnostic and cleanly disables itself | **PASSED** |

Zero linkage errors (`NoSuchMethodError`, `NoClassDefFoundError`, `LinkageError`, `UnsupportedClassVersionError`) or main-thread/region check failures occurred across all 7 live server runs.

---

## 3. Compatibility Findings & Resolved Issues

- **`Server.isGlobalTickThread()` API Availability:** `paper-api:1.21-R0.1-SNAPSHOT` does not expose `Server.isGlobalTickThread()` at compile time (present on newer Paper/Folia runtimes). `PaperZenScheduler` resolves `isGlobalTickThread()` once via `MethodHandles.publicLookup()` and falls back to `server.isPrimaryThread()` on Paper 1.21 — verified cleanly on both Paper 1.21 and Folia 26.3.
- **Folia Metadata Qualification:** `folia-supported: true` was added to `ZenLib`'s `paper-plugin.yml` **only after** live Folia 26.3 verification passed global, async, cross-region (`(0,0)` vs `(100,100)`), entity, cancellation, config, localization, and lifecycle tests.

---

## 4. Remaining Limitations & Unverified Areas

- **Folia 26.4 / 26.4.1 Unavailable:** PaperMC has not published a Folia build for Minecraft 26.4 or 26.4.1 (latest published Folia release is `26.3` build `#31`).
- **Intermediate Minor Versions:** Intermediate releases (1.21.1–1.21.10, 26.1–26.2, Purpur 1.21–26.3, Folia 1.21.4–26.2) were not individually booted in this pass; compatibility is inferred from tested endpoints (1.21, 1.21.11, 26.3, 26.4.1).
- **Live Player Client Locale Detection:** Console `Audience` delivery and explicit `Locale` resolution were exercised live; live Minecraft client connection tests for `Player#locale()` remain to be exercised alongside gameplay plugins.
- **Dependent Plugin Folia Flag:** The 8 scaffold plugins (`Ascension`, `ZenBounties`, `ZenChat`, `ZenGraves`, `ZenGUI`, `ZenSecurity`, `ZenVaults`, `ZenVeinMine`) intentionally omit `folia-supported: true` until their own gameplay implementations are verified on Folia.
