# ZenLib

[![Build](https://github.com/zenstudios-dev/ZenLib/actions/workflows/build.yml/badge.svg)](https://github.com/zenstudios-dev/ZenLib/actions/workflows/build.yml) [![License](https://img.shields.io/badge/License-LGPL--3.0-blue.svg)](LICENSE) [![Java](https://img.shields.io/badge/Java-21%2B-orange.svg)](https://adoptium.net/) [![Minecraft](https://img.shields.io/badge/Minecraft-1.21%E2%80%9326.4.1-brightgreen.svg)](docs/RUNTIME_VERIFICATION.md) [![Platforms](https://img.shields.io/badge/Platforms-Paper%20%7C%20Purpur%20%7C%20Folia-004F8C.svg)](docs/RUNTIME_VERIFICATION.md)

Foundational shared infrastructure plugin for the **Zen Studios** Minecraft plugin ecosystem.

> **Status:** Phase 1 — Core Infrastructure Implemented & Runtime-Verified (`0.1.0-SNAPSHOT`). Scheduling, configuration management, localization/messaging, and lifecycle/resource management are implemented, unit-tested, and verified on live Paper, Purpur, and Folia servers.

---

## Project Overview

ZenLib is an independently installed Paper/Purpur/Folia plugin that provides shared infrastructure and a small, documented public API for all Zen Studios plugins. Rather than shading duplicated infrastructure into every plugin JAR, ZenLib runs once on the server and exposes typed services via Paper's `ServicesManager` and `ZenLibProvider`.

ZenLib contains no plugin-specific gameplay logic and never depends on any other Zen Studios plugin.

---

## Implemented vs. Planned Functionality

### Implemented (Phase 0 & Phase 1 Core)

- **Core Entry Points & Versioning (`com.zenstudios.zenlib.api`):**
  - `ZenLibApi`, `ZenLibProvider` (exclusive registration handle preventing third-party detachment), `ZenVersion` (SemVer parser & compatibility rules), `@ExperimentalApi`.
  - `PlatformInfo`, `PlatformType`, `PlatformCapability`, and `SchedulerCapabilities` for Paper, Purpur, and Folia detection without NMS or CraftBukkit internals.
  - Owner-aware, thread-safe `ServiceRegistry` (`register(Plugin, Class, T)` and `unregisterAll(Plugin)`).
- **Region-Aware Scheduling (`ZenScheduler`):**
  - Explicit global, region (`Location` and `World, chunkX, chunkZ`), entity (with `retired` callback), and async scheduling for immediate, delayed, and repeating tasks.
  - Per-plugin task tracking guaranteeing `cancelTasks(Plugin)` cancels global, async, region, **and** entity tasks without leaking plugin references.
  - Thread-ownership assertions (`isGlobalTickThread`, `isOwnedByCurrentRegion`) compatible across Paper 1.21 through 26.4.1 and Folia 26.3.
- **Configuration Management (`com.zenstudios.zenlib.api.config`, `@ExperimentalApi`):**
  - Typed YAML mapping (`ConfigNode`, `ConfigMapper<T>`), multi-error `ValidationContext`, schema versioning and sequential forward `ConfigMigration`s (preserving user values with `.bak` backups and atomic writes), downgrade protection, and transactional `ManagedConfig<T>#reload()`.
- **Localization & Messaging (`com.zenstudios.zenlib.api.message`, `@ExperimentalApi`):**
  - Multi-locale YAML `MessageBundle` with fallback chain (`es_MX -> es -> en_US -> bundled -> key`), Adventure `Component` + MiniMessage formatting, configurable prefixes, template validation, transactional reload, and `MessagePlaceholder.unparsed` vs `component` vs `trustedParsed` to prevent MiniMessage injection from player input.
- **Lifecycle & Resource Management (`com.zenstudios.zenlib.api.lifecycle`, `@ExperimentalApi`):**
  - `PluginLifecycle` with LIFO `AutoCloseable` disposal, disposal failure isolation, startup rollback (`initialize`), owned service registration, bulk task cleanup, and automatic `PluginDisableEvent` cleanup so ZenLib never retains references to disabled plugins.
- **Live Server Verification Harness (`scripts/runtime_verify.py` & `src/serverTest/`):**
  - Reproducible verification across Paper, Purpur, and Folia, plus negative probes for missing and incompatible ZenLib dependencies.

### Planned (Not Yet Implemented)

- Paper Lifecycle Brigadier command helpers (deferred until dependent plugins need shared command abstractions).
- Async SQLite database infrastructure with schema migrations and extensible storage interfaces (future MySQL/PostgreSQL support).
- Inventory GUI primitives, item builders/serializers, and PDC utilities.
- Optional runtime-detected integration abstractions (Vault/economy, LuckPerms, PlaceholderAPI, WorldGuard, Nexo, ItemsAdder).

---

## Compatibility

### Minecraft & Server Platform Compatibility Matrix

ZenLib targets **Minecraft 1.21 through 26.4.1** on **Paper, Purpur, and Folia** (wherever published server builds exist). Spigot and CraftBukkit are unsupported.

| Minecraft Version | Required Server Java | Paper | Purpur | Folia | Testing Status |
|---|---|---|---|---|---|
| 1.21 | Java 21 | **Verified** (`#130`) | Intended | Unavailable | Live server verified (2026-12-28) |
| 1.21.1 – 1.21.10 | Java 21 | Intended | Intended | Intended (1.21.4–1.21.8) | Inferred from tested endpoints |
| 1.21.11 | Java 21 | **Verified** (`#133`) | Intended | Intended | Live server verified (2026-12-28) |
| 26.1 – 26.2 | Java 25 | Intended | Intended (26.1.2, 26.2) | Intended (26.1.2, 26.2) | Inferred from tested endpoints |
| 26.3 | Java 25 | **Verified** (`#278`, STABLE) | Intended | **Verified** (`#31`, STABLE) | Live server verified including cross-region & entity schedulers |
| 26.4 | Java 25 | Experimental | Experimental | Unavailable | Unverified |
| 26.4.1 (Primary Target) | Java 25 | **Verified** (`#93`, BETA) | **Verified** (`#2669`, exp.) | Unavailable (latest Folia is `26.3`) | Live server verified (2026-12-28) |

See [docs/RUNTIME_VERIFICATION.md](docs/RUNTIME_VERIFICATION.md) for exact build numbers, assertions exercised, negative dependency checks, and unresolved limitations.

### Java Requirements

- **Runtime (Minecraft 1.21.x):** Java 21 or newer
- **Runtime (Minecraft 26.x):** Java 25 or newer
- **Build Toolchain:** JDK 21 (default) or JDK 25 (`-PbuildJava=25`); Gradle 9.9.4 Wrapper supports JDK 17–27

---

## Dependencies & Optional Integrations

- **Required Dependencies:** None.
- **Optional Integrations:** None implemented yet.

---

## Installation

> No official releases have been published yet. To install a local snapshot build:

1. Build `ZenLib-0.1.0-SNAPSHOT.jar` from source (`./gradlew clean check build --no-daemon`).
2. Place `ZenLib-0.1.0-SNAPSHOT.jar` into your Paper, Purpur, or Folia server's `plugins/` directory.
3. Install dependent Zen Studios plugins alongside ZenLib and start the server.

Do **not** shade ZenLib into dependent plugins.

---

## Configuration, Commands & Permissions

ZenLib does not create its own user-facing configuration files, commands, or permissions in Phase 1. Plugins using ZenLib manage their own configs and message bundles through `ZenLibApi#configs()` and `ZenLibApi#messages()`.

---

## Building & Verification

```bash
./gradlew clean check build --no-daemon                 # Compile (Java 21 bytecode), Spotless, unit tests, JARs
./gradlew clean check build --no-daemon -PbuildJava=25  # Build with JDK 25
./gradlew publishToMavenLocal --no-daemon               # Publish to ~/.m2 for standalone builds
./gradlew serverTestJars --no-daemon                    # Build disposable live-server verification fixtures
```

Run live server verification (acknowledging the Minecraft EULA for disposable local test servers):

```bash
python3 scripts/runtime_verify.py --accept-eula \
  --java21 /usr/lib/jvm/java-21-openjdk/bin/java \
  --java25 /usr/lib/jvm/java-25-openjdk/bin/java
```

---

## Developer Documentation & Local Setup

See [docs/DEVELOPER_GUIDE.md](docs/DEVELOPER_GUIDE.md) for:

- Dependency setup (`paper-plugin.yml` `join-classpath: true` & Gradle composite builds)
- Scheduler selection guidance and Folia region ownership rules
- Configuration loading, schema migration, and transactional reload examples
- Localization, fallback chains, and safe placeholder substitution
- Lifecycle & resource disposal patterns
- Thread-safety guarantees and SemVer / `@ExperimentalApi` versioning policy

---

## Development Roadmap

- **Phase 0 — Project Foundation & Documentation (Complete):** Gradle Kotlin DSL build, initial public API, CI workflow, and documentation.
- **Phase 0.5 & Phase 1 — Runtime Verification & ZenLib Core (Current / Complete):** Full Paper/Purpur/Folia `ZenScheduler`, versioned YAML `ConfigService`, Adventure/MiniMessage `MessageService`, `PluginLifecycle`, live server verification across 1.21–26.4.1 & Folia 26.3, and developer guide.
- **Phase 2 — Persistence & Command Foundations (Next, driven by dependent plugins):** Async SQLite infrastructure with schema migrations and shared Paper Lifecycle command helpers as plugins require them.
- **Phase 3 — GUI, Item & Economy Abstractions:** Inventory GUI primitives, version-safe item serialization, and optional economy facades.
- **Phase 4 — External Plugin Integrations:** Optional runtime-detected bridges for LuckPerms, PlaceholderAPI, WorldGuard, Nexo, and ItemsAdder.
- **Phase 5 — API Stabilization & 1.0 Release:** Graduate validated `@ExperimentalApi` services, publish Maven artifacts, and freeze `1.0.0`.

---

## Known Limitations

- Folia does not currently publish a 26.4 or 26.4.1 server build (verified on Folia 26.3 `#31`).
- Config, messaging, and lifecycle APIs are marked `@ExperimentalApi` until validated in production dependent plugins (starting with ZenVeinMine).
- No public Maven repository hosts ZenLib artifacts yet; local builds use sibling composite builds (`../ZenLib`) or `publishToMavenLocal`.

---

## Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md) for coding conventions, formatting checks, testing expectations, and pull request guidelines.

---

## License

ZenLib is licensed under the **GNU Lesser General Public License v3.0 (LGPL-3.0)**. See [LICENSE](LICENSE) and [COPYING](COPYING) for the full license texts.
