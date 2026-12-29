package com.zenstudios.zenlib;

import com.zenstudios.zenlib.api.PlatformInfo;
import com.zenstudios.zenlib.api.SchedulerCapabilities;
import com.zenstudios.zenlib.api.ZenLibApi;
import com.zenstudios.zenlib.api.ZenLibProvider;
import com.zenstudios.zenlib.api.ZenScheduler;
import com.zenstudios.zenlib.api.ZenVersion;
import com.zenstudios.zenlib.api.config.ConfigService;
import com.zenstudios.zenlib.api.cooldown.CooldownService;
import com.zenstudios.zenlib.api.economy.EconomyService;
import com.zenstudios.zenlib.api.message.MessageService;
import com.zenstudios.zenlib.api.teleport.TeleportService;
import com.zenstudios.zenlib.internal.DefaultCooldownService;
import com.zenstudios.zenlib.internal.DefaultEconomyService;
import com.zenstudios.zenlib.internal.DefaultServiceRegistry;
import com.zenstudios.zenlib.internal.DefaultZenLibApi;
import com.zenstudios.zenlib.internal.LifecycleCoordinator;
import com.zenstudios.zenlib.internal.PaperPlatformDetector;
import com.zenstudios.zenlib.internal.PaperTeleportService;
import com.zenstudios.zenlib.internal.PaperZenScheduler;
import com.zenstudios.zenlib.internal.YamlConfigService;
import com.zenstudios.zenlib.internal.YamlMessageService;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.server.PluginDisableEvent;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;

/** Entrypoint for ZenLib, the shared runtime infrastructure plugin for Zen Studios plugins. */
public final class ZenLibPlugin extends JavaPlugin implements Listener {

  private DefaultServiceRegistry serviceRegistry;
  private PaperZenScheduler scheduler;
  private LifecycleCoordinator lifecycleCoordinator;
  private ZenLibProvider.Registration providerRegistration;

  @Override
  public void onEnable() {
    ZenVersion version = ZenVersion.parse(getPluginMeta().getVersion());
    PlatformInfo platform = PaperPlatformDetector.detect(getServer());
    SchedulerCapabilities schedulerCaps = PaperPlatformDetector.schedulerCapabilities(platform);

    serviceRegistry = new DefaultServiceRegistry();
    scheduler = new PaperZenScheduler(getServer(), schedulerCaps);
    ConfigService configService = new YamlConfigService();
    MessageService messageService = new YamlMessageService();
    CooldownService cooldownService = new DefaultCooldownService();
    EconomyService economyService = new DefaultEconomyService(getServer(), getLogger());
    TeleportService teleportService = new PaperTeleportService();
    lifecycleCoordinator = new LifecycleCoordinator(serviceRegistry, scheduler, getLogger());

    serviceRegistry.register(this, PlatformInfo.class, platform);
    serviceRegistry.register(this, SchedulerCapabilities.class, schedulerCaps);
    serviceRegistry.register(this, ZenScheduler.class, scheduler);
    serviceRegistry.register(this, ConfigService.class, configService);
    serviceRegistry.register(this, MessageService.class, messageService);
    serviceRegistry.register(this, CooldownService.class, cooldownService);
    serviceRegistry.register(this, EconomyService.class, economyService);
    serviceRegistry.register(this, TeleportService.class, teleportService);

    DefaultZenLibApi api =
        new DefaultZenLibApi(
            version,
            platform,
            scheduler,
            serviceRegistry,
            configService,
            messageService,
            cooldownService,
            economyService,
            teleportService,
            lifecycleCoordinator);

    providerRegistration = ZenLibProvider.register(api);
    getServer().getServicesManager().register(ZenLibApi.class, api, this, ServicePriority.Normal);
    getServer().getPluginManager().registerEvents(this, this);

    getLogger()
        .info(
            "ZenLib "
                + version
                + " enabled on "
                + platform.type()
                + " (Minecraft "
                + platform.minecraftVersion()
                + ", Java "
                + platform.javaFeatureVersion()
                + ", regionized="
                + schedulerCaps.regionizedMultithreading()
                + ")");
  }

  @EventHandler
  public void onPluginDisable(PluginDisableEvent event) {
    if (lifecycleCoordinator != null && !event.getPlugin().equals(this)) {
      lifecycleCoordinator.handlePluginDisable(event.getPlugin());
    }
  }

  @Override
  public void onDisable() {
    getServer().getServicesManager().unregisterAll(this);
    if (providerRegistration != null) {
      providerRegistration.close();
      providerRegistration = null;
    }
    if (lifecycleCoordinator != null) {
      lifecycleCoordinator.closeAll();
      lifecycleCoordinator = null;
    }
    if (scheduler != null) {
      scheduler.shutdownAll();
      scheduler = null;
    }
    if (serviceRegistry != null) {
      serviceRegistry.clear();
      serviceRegistry = null;
    }
    getLogger().info("ZenLib disabled.");
  }
}
