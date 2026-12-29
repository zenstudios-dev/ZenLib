package com.zenstudios.zenlib.internal;

import com.zenstudios.zenlib.api.ServiceRegistry;
import com.zenstudios.zenlib.api.ZenScheduler;
import com.zenstudios.zenlib.api.lifecycle.PluginLifecycle;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;
import org.bukkit.plugin.Plugin;

/**
 * Coordinates active {@link PluginLifecycle} scopes so disabling plugins never leave dangling
 * tasks, services, or classloader references inside ZenLib.
 */
public final class LifecycleCoordinator {

  private final ServiceRegistry services;
  private final ZenScheduler scheduler;
  private final Logger logger;
  private final ConcurrentHashMap<Plugin, DefaultPluginLifecycle> lifecycles =
      new ConcurrentHashMap<>();

  public LifecycleCoordinator(ServiceRegistry services, ZenScheduler scheduler, Logger logger) {
    this.services = Objects.requireNonNull(services, "services");
    this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
    this.logger = Objects.requireNonNull(logger, "logger");
  }

  /** Returns an existing open lifecycle for {@code owner} or creates a new one. */
  public PluginLifecycle lifecycleFor(Plugin owner) {
    Objects.requireNonNull(owner, "owner");
    return lifecycles.compute(
        owner,
        (plugin, existing) -> {
          if (existing != null && !existing.isClosed()) {
            return existing;
          }
          return new DefaultPluginLifecycle(
              plugin, services, scheduler, logger, () -> lifecycles.remove(plugin));
        });
  }

  /** Cleans up any lifecycle, tasks, and services owned by {@code plugin} when it disables. */
  public void handlePluginDisable(Plugin plugin) {
    Objects.requireNonNull(plugin, "plugin");
    DefaultPluginLifecycle lifecycle = lifecycles.remove(plugin);
    if (lifecycle != null) {
      lifecycle.close();
    } else {
      scheduler.cancelTasks(plugin);
      services.unregisterAll(plugin);
    }
  }

  /** Closes all tracked plugin lifecycles during ZenLib shutdown. */
  public void closeAll() {
    for (Plugin owner : Set.copyOf(lifecycles.keySet())) {
      handlePluginDisable(owner);
    }
    lifecycles.clear();
  }

  /** Returns the number of currently tracked open plugin lifecycles. */
  public int activeLifecycleCount() {
    return lifecycles.size();
  }
}
