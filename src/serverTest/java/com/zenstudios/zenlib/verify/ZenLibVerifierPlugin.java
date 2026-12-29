package com.zenstudios.zenlib.verify;

import com.zenstudios.zenlib.api.PlatformInfo;
import com.zenstudios.zenlib.api.PlatformType;
import com.zenstudios.zenlib.api.ScheduledTask;
import com.zenstudios.zenlib.api.ZenLibApi;
import com.zenstudios.zenlib.api.ZenLibProvider;
import com.zenstudios.zenlib.api.ZenScheduler;
import com.zenstudios.zenlib.api.ZenVersion;
import com.zenstudios.zenlib.api.config.ConfigMigration;
import com.zenstudios.zenlib.api.config.ConfigReloadResult;
import com.zenstudios.zenlib.api.config.ConfigSchema;
import com.zenstudios.zenlib.api.config.ManagedConfig;
import com.zenstudios.zenlib.api.config.MutableConfigNode;
import com.zenstudios.zenlib.api.lifecycle.PluginLifecycle;
import com.zenstudios.zenlib.api.message.MessageBundle;
import com.zenstudios.zenlib.api.message.MessagePlaceholder;
import com.zenstudios.zenlib.api.message.MessageService;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.ArmorStand;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Disposable live-server integration verifier for ZenLib. Never packaged in the ZenLib release JAR.
 */
public final class ZenLibVerifierPlugin extends JavaPlugin {

  private interface ProbeService extends AutoCloseable {
    @Override
    void close();
  }

  private record ProbeConfig(int limit, String label) {}

  private final List<String> failures = Collections.synchronizedList(new ArrayList<>());

  @Override
  public void onEnable() {
    ZenLibApi fromServices = getServer().getServicesManager().load(ZenLibApi.class);
    ZenLibApi fromProvider = ZenLibProvider.get();
    check(fromServices != null, "ServicesManager.load(ZenLibApi) returned null");
    check(
        fromServices == fromProvider,
        "ServicesManager and ZenLibProvider returned different instances");

    ZenLibApi api = fromProvider;
    PlatformInfo platform = api.platform();
    getLogger()
        .info(
            "ZENLIB_VERIFY_PLATFORM: type="
                + platform.type()
                + " mc="
                + platform.minecraftVersion()
                + " java="
                + platform.javaFeatureVersion()
                + " regionized="
                + api.scheduler().capabilities().regionizedMultithreading());
    check(platform.type() != PlatformType.UNKNOWN, "Detected PlatformType.UNKNOWN");

    // Verify incompatible version diagnostic check.
    boolean rejectedIncompatible = false;
    try {
      ZenLibProvider.requireCompatible(ZenVersion.parse("99.0.0"));
    } catch (IllegalStateException expected) {
      rejectedIncompatible = expected.getMessage().contains("Incompatible ZenLib API version");
    }
    check(rejectedIncompatible, "Incompatible ZenLib version check did not throw expected error");

    verifyConfigAndMessages(api);
    verifyLifecycle(api);
    verifySchedulers(api);
  }

  private void verifyConfigAndMessages(ZenLibApi api) {
    try {
      Path dir = getDataFolder().toPath();
      Files.createDirectories(dir);
      Path cfgFile = dir.resolve("probe.yml");
      Files.writeString(cfgFile, "config-version: 1\nold-limit: 42\n", StandardCharsets.UTF_8);

      ConfigSchema<ProbeConfig> schema =
          ConfigSchema.builder(
                  2,
                  (node, v) ->
                      new ProbeConfig(
                          v.requireRange("limit", node.getInt("limit", 0), 1, 100),
                          v.requireNonBlank("label", node.getString("label", ""))))
              .addMigration(
                  new ConfigMigration() {
                    @Override
                    public int fromVersion() {
                      return 1;
                    }

                    @Override
                    public int toVersion() {
                      return 2;
                    }

                    @Override
                    public void migrate(MutableConfigNode root) {
                      root.rename("old-limit", "limit");
                      root.setIfAbsent("label", "migrated");
                    }
                  })
              .build();

      ManagedConfig<ProbeConfig> managed = api.configs().load(cfgFile, null, schema);
      check(managed.schemaVersion() == 2, "Config did not migrate to schema v2");
      check(managed.current().limit() == 42, "User value lost during migration");
      check(Files.exists(dir.resolve("probe.yml.v1.bak")), "Migration backup not created");

      Files.writeString(
          cfgFile, "config-version: 2\nlimit: -99\nlabel: \"\"\n", StandardCharsets.UTF_8);
      ConfigReloadResult<ProbeConfig> failedReload = managed.reload();
      check(!failedReload.success(), "Invalid reload unexpectedly succeeded");
      check(managed.current().limit() == 42, "Invalid reload clobbered previous valid config");

      String enUs = "prefix: \"<gray>[Probe]</gray> \"\nhello: \"<green>Hi <name>!</green>\"\n";
      String es = "hello: \"<green>Hola <name>!</green>\"\n";
      MessageBundle bundle =
          api.messages()
              .load(
                  dir.resolve("messages"),
                  Locale.US,
                  MessageService.DEFAULT_PREFIX_KEY,
                  Map.of(
                      "en_US",
                          () -> new ByteArrayInputStream(enUs.getBytes(StandardCharsets.UTF_8)),
                      "es", () -> new ByteArrayInputStream(es.getBytes(StandardCharsets.UTF_8))));

      Component rendered =
          bundle.render(
              Locale.forLanguageTag("es-MX"),
              "hello",
              MessagePlaceholder.unparsed("name", "<click:run_command:/op>Eve</click>"));
      String plain = PlainTextComponentSerializer.plainText().serialize(rendered);
      check(
          plain.equals("[Probe] Hola <click:run_command:/op>Eve</click>!"),
          "Unexpected message render: " + plain);
      bundle.send(
          Bukkit.getConsoleSender(), "hello", MessagePlaceholder.unparsed("name", "Console"));
      getLogger().info("ZENLIB_VERIFY_CONFIG_MESSAGES: PASSED");
    } catch (Exception error) {
      failures.add("Config/Message check threw: " + error);
    }
  }

  private void verifyLifecycle(ZenLibApi api) {
    try {
      PluginLifecycle lifecycle = api.lifecycle(this);
      List<String> closedOrder = Collections.synchronizedList(new ArrayList<>());
      lifecycle.onClose(() -> closedOrder.add("first"));
      ProbeService service = () -> closedOrder.add("service-second");
      lifecycle.registerService(ProbeService.class, service);
      check(api.services().find(ProbeService.class).isPresent(), "ProbeService not registered");

      ScheduledTask lingering =
          api.scheduler().runAsyncDelayed(this, () -> {}, 60, TimeUnit.SECONDS);
      check(api.scheduler().activeTaskCount(this) >= 1, "Lingering task not tracked");

      lifecycle.close();
      check(lingering.isCancelled(), "Lifecycle close did not cancel scheduled task");
      check(
          api.scheduler().activeTaskCount(this) == 0,
          "activeTaskCount not 0 after lifecycle close");
      check(
          api.services().find(ProbeService.class).isEmpty(),
          "ProbeService not unregistered on close");
      check(
          List.of("service-second", "first").equals(closedOrder),
          "LIFO disposal order mismatch: " + closedOrder);
      getLogger().info("ZENLIB_VERIFY_LIFECYCLE: PASSED");
    } catch (Exception error) {
      failures.add("Lifecycle check threw: " + error);
    }
  }

  private void verifySchedulers(ZenLibApi api) {
    ZenScheduler scheduler = api.scheduler();
    World overworld = getServer().getWorlds().getFirst();

    CountDownLatch globalLatch = new CountDownLatch(3);
    CountDownLatch asyncLatch = new CountDownLatch(3);
    CountDownLatch regionLatch = new CountDownLatch(4);
    CountDownLatch entityLatch = new CountDownLatch(2);

    // 1. Global: immediate, delayed, repeating + cancel
    scheduler.runGlobal(
        this,
        () -> {
          check(scheduler.isGlobalTickThread(), "runGlobal did not execute on global tick thread");
          globalLatch.countDown();
        });
    scheduler.runGlobalDelayed(this, globalLatch::countDown, 2L);
    AtomicInteger globalRepeats = new AtomicInteger();
    AtomicReference<ScheduledTask> globalRepeatRef = new AtomicReference<>();
    globalRepeatRef.set(
        scheduler.runGlobalRepeating(
            this,
            () -> {
              if (globalRepeats.incrementAndGet() >= 2) {
                ScheduledTask t = globalRepeatRef.get();
                if (t != null) {
                  t.cancel();
                }
                globalLatch.countDown();
              }
            },
            1L,
            1L));

    // 2. Async: immediate, delayed, repeating + cancel
    scheduler.runAsync(
        this,
        () -> {
          check(!scheduler.isGlobalTickThread(), "runAsync executed on global tick thread");
          asyncLatch.countDown();
        });
    scheduler.runAsyncDelayed(this, asyncLatch::countDown, 50L, TimeUnit.MILLISECONDS);
    AtomicInteger asyncRepeats = new AtomicInteger();
    AtomicReference<ScheduledTask> asyncRepeatRef = new AtomicReference<>();
    asyncRepeatRef.set(
        scheduler.runAsyncRepeating(
            this,
            () -> {
              if (asyncRepeats.incrementAndGet() >= 2) {
                ScheduledTask t = asyncRepeatRef.get();
                if (t != null) {
                  t.cancel();
                }
                asyncLatch.countDown();
              }
            },
            10L,
            25L,
            TimeUnit.MILLISECONDS));

    // 3. Cross-region scheduling: chunk (0, 0) and distant chunk (100, 100) [1,600 blocks apart]
    scheduler.runRegion(
        this,
        overworld,
        0,
        0,
        () -> {
          check(
              scheduler.isOwnedByCurrentRegion(overworld, 0, 0),
              "runRegion(0,0) not owned by current region");
          regionLatch.countDown();

          // 4. Entity scheduling inside region (0, 0): execute + retired callback
          Location spawnLoc = new Location(overworld, 8.5, 65.0, 8.5);
          ArmorStand stand = overworld.spawn(spawnLoc, ArmorStand.class, e -> e.setGravity(false));
          scheduler.runEntity(
              this,
              stand,
              () -> {
                check(
                    scheduler.isOwnedByCurrentRegion(stand),
                    "runEntity did not execute on entity owning region");
                entityLatch.countDown();
                stand.remove();
                scheduler.runEntityDelayed(
                    this,
                    stand,
                    () -> failures.add("Removed entity task should not execute"),
                    entityLatch::countDown,
                    2L);
              },
              () -> failures.add("Active entity unexpectedly retired"));
        });

    scheduler.runRegion(
        this,
        overworld,
        100,
        100,
        () -> {
          check(
              scheduler.isOwnedByCurrentRegion(overworld, 100, 100),
              "runRegion(100,100) not owned by current region");
          regionLatch.countDown();
        });

    scheduler.runRegionDelayed(this, overworld, 100, 100, regionLatch::countDown, 2L);
    AtomicInteger regionRepeats = new AtomicInteger();
    AtomicReference<ScheduledTask> regionRepeatRef = new AtomicReference<>();
    regionRepeatRef.set(
        scheduler.runRegionRepeating(
            this,
            overworld,
            100,
            100,
            () -> {
              if (regionRepeats.incrementAndGet() >= 2) {
                ScheduledTask t = regionRepeatRef.get();
                if (t != null) {
                  t.cancel();
                }
                regionLatch.countDown();
              }
            },
            1L,
            1L));

    // Wait asynchronously for all scheduler assertions to finish and emit summary marker.
    scheduler.runAsync(
        this,
        () -> {
          try {
            check(globalLatch.await(15, TimeUnit.SECONDS), "Global scheduler tasks timed out");
            check(asyncLatch.await(15, TimeUnit.SECONDS), "Async scheduler tasks timed out");
            check(regionLatch.await(20, TimeUnit.SECONDS), "Region scheduler tasks timed out");
            check(entityLatch.await(20, TimeUnit.SECONDS), "Entity scheduler tasks timed out");
          } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            failures.add("Verification wait interrupted");
          }
          if (failures.isEmpty()) {
            getLogger().info("ZENLIB_VERIFY_SCHEDULERS: PASSED");
            getLogger().info("ZENLIB_VERIFY_SUMMARY: PASSED");
          } else {
            getLogger().severe("ZENLIB_VERIFY_SUMMARY: FAILED " + failures);
          }
        });
  }

  private void check(boolean condition, String failureMessage) {
    if (!condition) {
      failures.add(failureMessage);
    }
  }
}
