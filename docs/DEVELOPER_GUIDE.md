# ZenLib Developer Guide

This guide documents ZenLib's Phase 1 architecture, public API contracts, thread-safety guarantees, compatibility rules, and usage patterns for Zen Studios plugins.

---

## 1. Architecture Overview

ZenLib is an independently deployed Paper plugin (`com.zenstudios.zenlib.ZenLibPlugin`) that exposes shared runtime services to dependent plugins across Paper's plugin classloader boundary.

- **Public API (`com.zenstudios.zenlib.api.*`):** Stable and `@ExperimentalApi`-annotated interfaces, immutable records, and value types. Dependent plugins must only import from `com.zenstudios.zenlib.api` and its subpackages (`config`, `message`, `lifecycle`).
- **Internal Implementation (`com.zenstudios.zenlib.internal.*`):** Private Paper/YAML/Adventure implementations. Do **not** import internal classes; they may change without notice.
- **Lifecycle Leak Prevention:** `ZenLibPlugin` listens to `PluginDisableEvent`. Whenever a dependent plugin disables, ZenLib automatically closes any unclosed `PluginLifecycle` owned by that plugin, cancels all tracked `ZenScheduler` tasks owned by it, and unregisters any `ServiceRegistry` entries owned by it.

---

## 2. Dependency Setup & Local Development Workflow

### Runtime Metadata (`paper-plugin.yml`)

Paper isolates plugin classloaders by default, so dependent plugins **must** set `join-classpath: true`:

```yaml
dependencies:
  server:
    ZenLib:
      load: BEFORE
      required: true
      join-classpath: true
```

Never shade `ZenLib` into a dependent plugin JAR.

### Gradle Composite Build (`settings.gradle.kts` & `build.gradle.kts`)

```kotlin
// settings.gradle.kts
val zenLibDir = providers.gradleProperty("zenLibDir").orNull?.let(::file) ?: file("../ZenLib")
if (zenLibDir.resolve("settings.gradle.kts").isFile) {
  includeBuild(zenLibDir)
}
```

```kotlin
// build.gradle.kts
dependencies {
  compileOnly("io.papermc.paper:paper-api:1.21-R0.1-SNAPSHOT")
  compileOnly("com.zenstudios:zenlib:0.1.0-SNAPSHOT")

  testImplementation("io.papermc.paper:paper-api:1.21-R0.1-SNAPSHOT")
  testImplementation("com.zenstudios:zenlib:0.1.0-SNAPSHOT")
}
```

- When `../ZenLib` is present, Gradle substitutes `com.zenstudios:zenlib` directly with the local composite build.
- Pass `-PzenLibDir=/path/to/ZenLib` to point elsewhere, or run `./gradlew publishToMavenLocal` inside `ZenLib` to resolve from `~/.m2/repository`.

### Discovering & Verifying `ZenLibApi`

```java
ZenLibApi api = getServer().getServicesManager().load(ZenLibApi.class);
if (api == null) {
  api = ZenLibProvider.find().orElse(null);
}
if (api == null || !api.isApiCompatible(ZenVersion.parse("0.1.0"))) {
  getLogger().severe("Compatible ZenLib (>= 0.1.0) is required.");
  getServer().getPluginManager().disablePlugin(this);
  return;
}
```

Prefer discovering `ZenLibApi` once during startup and constructor-injecting the services your plugin uses (`ZenScheduler`, `ConfigService`, `MessageService`, `PluginLifecycle`) instead of calling static locators inside business logic.

---

## 3. Scheduling Guidance (`ZenScheduler`)

Choose the scheduler that matches the thread ownership of the data you touch:

| Operation | Scheduler Method | Ownership Guarantee |
|---|---|---|
| Global server state, console commands, world registration | `runGlobal` / `runGlobalDelayed` / `runGlobalRepeating` | Executes on the global tick thread (`isGlobalTickThread() == true`). |
| Block reads/writes, chunk operations, world coordinates | `runRegion` / `runRegionDelayed` / `runRegionRepeating` (by `Location` or `World, chunkX, chunkZ`) | Executes on the region thread owning those coordinates (`isOwnedByCurrentRegion(...) == true`). |
| Player or entity state (inventory, health, teleport prep, effects) | `runEntity` / `runEntityDelayed` / `runEntityRepeating` | Executes on the scheduler owning the entity (`isOwnedByCurrentRegion(entity) == true`); invokes `retired` if the entity is removed before running. |
| File/database I/O, HTTP requests, heavy CPU computation | `runAsync` / `runAsyncDelayed` / `runAsyncRepeating` | Executes off server and region threads. Never mutate Bukkit/Paper world or entity objects directly from async tasks. |

### Key Guarantees & Best Practices

- **Chunk Coordinates over `Location`:** On Folia, prefer `runRegion(owner, world, chunkX, chunkZ, task)` when operating on chunk coordinates to avoid allocating or passing cross-region `Location` objects unnecessarily.
- **Entity Retirement:** Always provide a `retired` callback (or cleanup lambda) on `runEntity*` whenever holding locks, leases, or pending state for a player/entity.
- **Complete Bulk Cancellation:** Paper's native `RegionScheduler` and `EntityScheduler` lack a bulk `cancelTasks(Plugin)` method. `ZenScheduler` tracks all active tasks per owning plugin and guarantees `cancelTasks(owner)` cancels global, async, region, **and** entity tasks while removing completed tasks automatically.
- **Capability Detection:** Inspect `api.scheduler().capabilities().regionizedMultithreading()` to distinguish Folia from Paper/Purpur without reflection.

---

## 4. Configuration Management (`ConfigService` & `ManagedConfig<T>`)

ZenLib maps YAML files into immutable Java records via explicit `ConfigMapper<T>` functions, runs sequential forward schema migrations with `.bak` backups, and enforces transactional reloads so invalid edits never overwrite an active configuration.

```java
public record VeinSettings(int maxBlocks, int maxDistance, boolean requireSneak) {}

ConfigMigration v1ToV2 = new ConfigMigration() {
  @Override public int fromVersion() { return 1; }
  @Override public int toVersion() { return 2; }
  @Override public void migrate(MutableConfigNode root) {
    root.rename("block-limit", "max-blocks");
    root.setIfAbsent("max-distance", 8);
  }
};

ConfigSchema<VeinSettings> schema = ConfigSchema.builder(2, (node, validator) -> {
      int maxBlocks = validator.requireRange("max-blocks", node.getInt("max-blocks", 32), 1, 256);
      int maxDistance = validator.requireRange("max-distance", node.getInt("max-distance", 8), 1, 32);
      boolean sneak = node.getBoolean("require-sneak", true);
      return new VeinSettings(maxBlocks, maxDistance, sneak);
    })
    .addMigration(v1ToV2)
    .build();

ManagedConfig<VeinSettings> config = api.configs().load(this, "config.yml", schema);
VeinSettings active = config.current(); // lock-free read from any thread

// Transactional reload:
ConfigReloadResult<VeinSettings> result = config.reload();
if (!result.success()) {
  getLogger().warning("Reload rejected; keeping previous config:\n" + result.formattedErrors().orElse(""));
}
```

### Configuration Safety Guarantees

- **User Value Preservation:** Migrations mutate the loaded YAML document in place, create `<file>.v<old>.bak`, and replace the target file atomically only after post-migration validation succeeds.
- **Downgrade Protection:** Refuses to load a file whose `config-version` is greater than `schema.currentVersion()`.
- **Multi-Error Diagnostics:** `ValidationContext` collects all validation failures in one pass.

---

## 5. Localization & Messaging (`MessageService` & `MessageBundle`)

`MessageBundle` loads locale YAML files (`messages/<locale>.yml`), supports Adventure MiniMessage formatting, resolves per-key fallbacks (`es_MX -> es -> en_US -> bundled default -> literal key`), and enforces safe separation between trusted templates and untrusted player text.

```java
MessageBundle messages = api.messages().load(this, Locale.US, "en_US", "es");

// Safe untrusted player input — MiniMessage tags are escaped and rendered literally:
messages.send(
    player,
    "vein.mined",
    MessagePlaceholder.unparsed("player", player.getName()),
    MessagePlaceholder.number("count", minedBlocks));

// Trusted pre-built Adventure Component:
Component badge = Component.text("[VIP]");
messages.send(player, "chat.welcome", MessagePlaceholder.component("badge", badge));

// Transactional reload:
MessageReloadResult reload = messages.reload();
if (!reload.success()) {
  getLogger().warning("Message reload rejected: " + reload.errors());
}
```

### Security Rule for Placeholders

- **Always** use `MessagePlaceholder.unparsed(key, text)` or `MessagePlaceholder.number(key, n)` for any player-supplied or external string.
- Reserve `MessagePlaceholder.trustedParsed(key, miniMessage)` strictly for administrator-authored or static plugin templates.

---

## 6. Lifecycle & Resource Management (`PluginLifecycle`)

Use `PluginLifecycle` to manage startup rollback, service registration, resource disposal, and task cleanup cleanly without global mutable state:

```java
private PluginLifecycle lifecycle;

@Override
public void onEnable() {
  ZenLibApi api = ZenLibProvider.requireCompatible(ZenVersion.parse("0.1.0"));
  lifecycle = api.lifecycle(this);
  lifecycle.initialize(() -> {
    var store = lifecycle.track(new MyAsyncStore());
    lifecycle.registerService(MyPluginApi.class, new DefaultMyPluginApi(store));
  });
}

@Override
public void onDisable() {
  if (lifecycle != null) {
    lifecycle.close(); // cancels tasks, unregisters owned services, closes resources in LIFO order
    lifecycle = null;
  }
}
```

If `initialize(...)` throws partway through startup, every resource and service already registered in that scope is immediately cleaned up before rethrowing a diagnostic `IllegalStateException`.

---

## 7. Thread-Safety Guarantees

| API Type | Thread Safety | Notes |
|---|---|---|
| `ZenLibApi`, `ZenLibProvider` | Thread-safe (lock-free reads) | `ZenLibProvider.Registration` exclusively controls attach/detach. |
| `ZenVersion`, `PlatformInfo`, `SchedulerCapabilities`, `ValidationError` | Immutable & thread-safe | Safe to share freely across regions and async threads. |
| `ZenScheduler`, `ScheduledTask` | Thread-safe | Task execution obeys the target scheduler's thread ownership contract. |
| `ServiceRegistry` | Thread-safe (`ConcurrentHashMap`) | Owner-tagged entries auto-clean on plugin disable. |
| `ConfigService`, `ManagedConfig<T>` | Thread-safe | `current()` is lock-free; `reload()` is serialized; avoid calling `reload()` on hot tick loops. |
| `MessageService`, `MessageBundle` | Thread-safe | `render*` and `send*` are lock-free; `reload()` is serialized. |
| `PluginLifecycle` | Thread-safe | `close()` is idempotent and disposes resources in LIFO order. |

---

## 8. Compatibility & API Versioning Policy

- **Supported Platforms & Versions:** Paper, Purpur, and Folia across **Minecraft 1.21 – 26.4.1** (wherever published server builds exist). Spigot and CraftBukkit are unsupported.
- **Bytecode & Server Java:** ZenLib ships Java 21 bytecode (`--release 21`) compiled against `paper-api:1.21-R0.1-SNAPSHOT`. Minecraft 1.21.x servers require Java 21; Minecraft 26.x servers require Java 25.
- **Semantic Versioning & Stability:**
  - ZenLib follows [Semantic Versioning 2.0.0](https://semver.org/).
  - During `0.x.y`, `ZenVersion.isCompatibleWith` requires matching `major` (`0`) **and** `minor` (`x`) versions because `0.x` minor releases may refine APIs before `1.0.0`.
  - Types and methods annotated with `@ExperimentalApi` (`ConfigService`, `MessageService`, `PluginLifecycle`, and their subpackages) are validated in Phase 1 but remain open to ergonomic refinement until `1.0.0`.
  - Starting with `1.0.0`, breaking changes to non-experimental public APIs will only occur in major versions (`2.0.0`, etc.), with deprecation periods where practical.

---

## Shared Cooldowns, Economy, and Teleportation Services

ZenLib provides lightweight, thread-safe shared infrastructure for cooldown tracking, economy providers, and Folia-safe teleportation:

### Cooldowns (`com.zenstudios.zenlib.api.cooldown`)

```java
CooldownTracker<UUID> cooldowns = zenLib.cooldowns().createTracker();
if (!cooldowns.isOnCooldown(player.getUniqueId())) {
  cooldowns.start(player.getUniqueId(), Duration.ofSeconds(30));
}
long secondsLeft = cooldowns.remainingSeconds(player.getUniqueId());
```

`CooldownTracker` is backed by a `ConcurrentHashMap` and safe to query or mutate from any region, entity, or async thread.

### Economy (`com.zenstudios.zenlib.api.economy`)

```java
Optional<EconomyProvider> economy = zenLib.economy().provider();
if (economy.isEmpty()) {
  // Fail-closed: refuse paid action rather than granting it for free
}
EconomyResult res = economy.get().withdraw(player, 25.0);
if (!res.isSuccess()) {
  // Handle insufficient funds or provider failure explicitly
}
```

Vault is discovered reflectively via an isolated adapter (`VaultEconomyAdapter`) so plugins without Vault installed never encounter `NoClassDefFoundError`. Custom providers may be registered via `zenLib.economy().registerProvider(provider)`.

### Teleportation (`com.zenstudios.zenlib.api.teleport`)

```java
// Validate a destination on its owning region thread
boolean safe = zenLib.teleports().isSafeStandingSpot(destination, unsafeMaterials, true);

// Execute Folia-safe asynchronous teleportation
zenLib.teleports().teleportAsync(player, destination).whenComplete((ok, err) -> {
  // Handle completion on the player's entity thread
});

// Play a legacy Bukkit enum name or namespaced Adventure sound key safely
zenLib.teleports().playSound(player, "ENTITY_ENDERMAN_TELEPORT", 1.0f, 1.0f);
```

