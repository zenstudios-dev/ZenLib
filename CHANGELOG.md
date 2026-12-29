# Changelog

All notable changes to **ZenLib** will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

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
