# Changelog

All notable changes to **ZenLib** will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [0.3.0-alpha.0](https://github.com/zenstudios-dev/ZenLib/compare/v0.2.0-alpha.0...v0.3.0-alpha.0) (2026-12-29)


### Features

* add shared cooldown, economy, and teleport services to ZenLib API ([21672af](https://github.com/zenstudios-dev/ZenLib/commit/21672afd33af7d3185f46a65a7f64cd2ebf51b25))
* add shared cooldown, economy, and teleport services to ZenLib API ([3998454](https://github.com/zenstudios-dev/ZenLib/commit/3998454ef80a73c5dd8c287b8d7efbfc7e01465f))
* initialize ZenLib Phase 1 core, live verification harness, and CI/CD ([1ed8885](https://github.com/zenstudios-dev/ZenLib/commit/1ed888520c1b76b654509214458ce125f68b4e51))


### Bug Fixes

* **build:** align rootProject.name with com.zenstudios:zenlib for composite build substitution ([50a2181](https://github.com/zenstudios-dev/ZenLib/commit/50a21816998d50f61cc931088f135f58c16675f8))

## [0.2.0-alpha.0](https://github.com/zenstudios-dev/ZenLib/compare/v0.1.0-alpha.0...v0.2.0-alpha.0) (2026-12-29)


### Features

* add shared cooldown, economy, and teleport services to ZenLib API ([21672af](https://github.com/zenstudios-dev/ZenLib/commit/21672afd33af7d3185f46a65a7f64cd2ebf51b25))
* add shared cooldown, economy, and teleport services to ZenLib API ([3998454](https://github.com/zenstudios-dev/ZenLib/commit/3998454ef80a73c5dd8c287b8d7efbfc7e01465f))
* initialize ZenLib Phase 1 core, live verification harness, and CI/CD ([1ed8885](https://github.com/zenstudios-dev/ZenLib/commit/1ed888520c1b76b654509214458ce125f68b4e51))


### Bug Fixes

* **build:** align rootProject.name with com.zenstudios:zenlib for composite build substitution ([50a2181](https://github.com/zenstudios-dev/ZenLib/commit/50a21816998d50f61cc931088f135f58c16675f8))

## [Unreleased]

### Added

- **Phase 1 Core Services:**
  - Complete `ZenScheduler` implementation (`PaperZenScheduler`) supporting global, region (`Location` and `World, chunkX, chunkZ`), entity (with `retired` callback), and async immediate/delayed/repeating tasks, thread-ownership checks, `SchedulerCapabilities`, and per-plugin bulk task tracking/cancellation.
  - YAML configuration management (`com.zenstudios.zenlib.api.config`): `ConfigService`, `ManagedConfig<T>`, `ConfigSchema<T>`, `ConfigNode`, `MutableConfigNode`, `ConfigMigration`, `ValidationContext`, `.bak` migration backups, downgrade protection, and transactional reloads.
  - Localization & messaging (`com.zenstudios.zenlib.api.message`): `MessageService`, `MessageBundle`, `MessagePlaceholder` (`unparsed`, `number`, `component`, `trustedParsed`), multi-locale fallback chains, MiniMessage template validation, configurable prefixes, and Adventure `Audience` delivery.
  - Lifecycle & resource management (`com.zenstudios.zenlib.api.lifecycle`): `PluginLifecycle` with LIFO disposal, failure isolation, startup rollback, owned service registration, and automatic `PluginDisableEvent` cleanup.
  - `@ExperimentalApi` stability annotation and `PlatformCapability.REGIONIZED_MULTITHREADING`.
- **Runtime Verification & Documentation:**
  - Disposable live-server verification fixtures (`src/serverTest/`) and automated runner (`scripts/runtime_verify.py`).
  - Live server verification across Paper 1.21 (`#130`), Paper 1.21.11 (`#133`), Paper 26.3 (`#278`), Paper 26.4.1 (`#93`), Purpur 26.4.1 (`#2669`), Folia 26.3 (`#31`), plus missing-dependency and incompatible-version negative probes (`docs/RUNTIME_VERIFICATION.md`, `docs/runtime-verification.json`).
  - Comprehensive developer documentation (`docs/DEVELOPER_GUIDE.md`).

### Changed

- Hardened `ZenLibProvider` with an exclusive `ZenLibProvider.Registration` handle so unrelated plugins cannot detach ZenLib.
- Made `ServiceRegistry` plugin-ownership aware (`register(Plugin, Class, T)` and `unregisterAll(Plugin)`).
- Enabled `folia-supported: true` in `paper-plugin.yml` after verifying global, async, cross-region, entity, cancellation, config, messaging, and lifecycle behavior on live Folia 26.3 (`#31`).
- Resolved Paper 1.21 vs. newer Paper/Folia `isGlobalTickThread()` compatibility via cached `MethodHandle` with `isPrimaryThread()` fallback.
