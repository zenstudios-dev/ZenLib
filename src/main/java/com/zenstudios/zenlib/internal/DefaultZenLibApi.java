package com.zenstudios.zenlib.internal;

import com.zenstudios.zenlib.api.PlatformInfo;
import com.zenstudios.zenlib.api.ServiceRegistry;
import com.zenstudios.zenlib.api.ZenLibApi;
import com.zenstudios.zenlib.api.ZenScheduler;
import com.zenstudios.zenlib.api.ZenVersion;
import com.zenstudios.zenlib.api.config.ConfigService;
import com.zenstudios.zenlib.api.cooldown.CooldownService;
import com.zenstudios.zenlib.api.economy.EconomyService;
import com.zenstudios.zenlib.api.lifecycle.PluginLifecycle;
import com.zenstudios.zenlib.api.message.MessageService;
import com.zenstudios.zenlib.api.teleport.TeleportService;
import java.util.Objects;
import org.bukkit.plugin.Plugin;

/** Internal implementation of {@link ZenLibApi} wired by {@code ZenLibPlugin}. */
public final class DefaultZenLibApi implements ZenLibApi {

  private final ZenVersion apiVersion;
  private final PlatformInfo platform;
  private final ZenScheduler scheduler;
  private final ServiceRegistry services;
  private final ConfigService configs;
  private final MessageService messages;
  private final CooldownService cooldowns;
  private final EconomyService economy;
  private final TeleportService teleports;
  private final LifecycleCoordinator lifecycles;

  public DefaultZenLibApi(
      ZenVersion apiVersion,
      PlatformInfo platform,
      ZenScheduler scheduler,
      ServiceRegistry services,
      ConfigService configs,
      MessageService messages,
      CooldownService cooldowns,
      EconomyService economy,
      TeleportService teleports,
      LifecycleCoordinator lifecycles) {
    this.apiVersion = Objects.requireNonNull(apiVersion, "apiVersion");
    this.platform = Objects.requireNonNull(platform, "platform");
    this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
    this.services = Objects.requireNonNull(services, "services");
    this.configs = Objects.requireNonNull(configs, "configs");
    this.messages = Objects.requireNonNull(messages, "messages");
    this.cooldowns = Objects.requireNonNull(cooldowns, "cooldowns");
    this.economy = Objects.requireNonNull(economy, "economy");
    this.teleports = Objects.requireNonNull(teleports, "teleports");
    this.lifecycles = Objects.requireNonNull(lifecycles, "lifecycles");
  }

  @Override
  public ZenVersion apiVersion() {
    return apiVersion;
  }

  @Override
  public PlatformInfo platform() {
    return platform;
  }

  @Override
  public ZenScheduler scheduler() {
    return scheduler;
  }

  @Override
  public ServiceRegistry services() {
    return services;
  }

  @Override
  public ConfigService configs() {
    return configs;
  }

  @Override
  public MessageService messages() {
    return messages;
  }

  @Override
  public CooldownService cooldowns() {
    return cooldowns;
  }

  @Override
  public EconomyService economy() {
    return economy;
  }

  @Override
  public TeleportService teleports() {
    return teleports;
  }

  @Override
  public PluginLifecycle lifecycle(Plugin owner) {
    return lifecycles.lifecycleFor(owner);
  }
}
