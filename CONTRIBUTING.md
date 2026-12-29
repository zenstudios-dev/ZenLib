# Contributing to ZenLib

Thank you for your interest in contributing to **ZenLib** and the **Zen Studios** plugin ecosystem.

## Engineering Standards

- **Java & Bytecode:** Write clean Java 21 code targeting Java 21 bytecode (`--release 21`). All compiler warnings are treated as errors (`-Xlint:all -Werror`).
- **API Boundaries:** Public contracts belong in `com.zenstudios.zenlib.api` with clear Javadoc. Keep implementation details in `com.zenstudios.zenlib.internal`.
- **No Plugin Business Logic:** ZenLib provides shared infrastructure only and must never depend on another Zen Studios plugin.
- **No Server Internals:** Prefer public Paper and Adventure APIs. Do not introduce direct NMS or CraftBukkit dependencies.
- **Folia Safety:** Use Paper's global, region, entity, and async schedulers. Never assume single-threaded world access or block server/region threads.
- **No Shaded Bloat:** Avoid shading dependencies unless strictly necessary; relocate any required shaded artifacts.

## Local Development Commands

```bash
./gradlew spotlessApply              # Format Java and Gradle Kotlin DSL files
./gradlew spotlessCheck              # Verify formatting without modifying files
./gradlew clean check build          # Compile, check formatting, run tests, and build JARs
./gradlew publishToMavenLocal        # Publish snapshot artifact to ~/.m2 for standalone builds
./gradlew clean check build -PbuildJava=25
```

## Testing Expectations

- Design pure logic (parsers, validators, registries, platform classification) to be unit-testable with JUnit 5 without launching Minecraft.
- Do not add vacuous tests solely to inflate coverage.
- Document whether changes were unit-tested only or verified on live Paper, Purpur, and Folia servers.

## Pull Request Checklist

1. Ensure `./gradlew clean check build --no-daemon` passes on JDK 21 (and JDK 25 if available).
2. Update `CHANGELOG.md` under `[Unreleased]` for user- or developer-visible changes.
3. Update `README.md` if public APIs, compatibility claims, or configuration change.
4. Keep commits focused and descriptive.
