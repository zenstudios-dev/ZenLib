package com.zenstudios.zenlib.api;

import com.zenstudios.zenlib.api.config.ConfigService;
import com.zenstudios.zenlib.api.cooldown.CooldownService;
import com.zenstudios.zenlib.api.economy.EconomyService;
import com.zenstudios.zenlib.api.lifecycle.PluginLifecycle;
import com.zenstudios.zenlib.api.message.MessageService;
import com.zenstudios.zenlib.api.teleport.TeleportService;
import org.bukkit.plugin.Plugin;

/**
 * Primary public entry point to ZenLib's shared infrastructure.
 *
 * <p>Dependent plugins should obtain an instance via Paper's {@link
 * org.bukkit.plugin.ServicesManager} or {@link ZenLibProvider#get()} after declaring {@code ZenLib}
 * as a required server dependency in {@code paper-plugin.yml}.
 *
 * <p><strong>Thread safety:</strong> Implementations are thread-safe. Individual services document
 * their own thread-ownership rules (for example, {@link ZenScheduler} for region/entity threads).
 */
public interface ZenLibApi {

  /** Semantic version of the running ZenLib API. */
  ZenVersion apiVersion();

  /** Detected platform, Minecraft version, Java runtime, and capabilities. */
  PlatformInfo platform();

  /** Region-aware scheduler abstraction for Paper, Purpur, and Folia. */
  ZenScheduler scheduler();

  /** Shared typed service registry with plugin-ownership tracking. */
  ServiceRegistry services();

  /** Reusable YAML configuration loading, migration, and transactional reload service. */
  @ExperimentalApi
  ConfigService configs();

  /** Reusable localization, MiniMessage formatting, and safe placeholder messaging service. */
  @ExperimentalApi
  MessageService messages();

  /** Reusable thread-safe cooldown tracker factory. */
  @ExperimentalApi
  CooldownService cooldowns();

  /** Optional runtime-detected economy provider abstraction (e.g., Vault). */
  @ExperimentalApi
  EconomyService economy();

  /** Shared asynchronous teleportation, destination safety, and sound playback service. */
  @ExperimentalApi
  TeleportService teleports();

  /**
   * Creates or returns the managed {@link PluginLifecycle} scope bound to {@code owner}.
   *
   * <p>Closing the returned lifecycle disposes tracked resources in reverse order, cancels tasks
   * owned by {@code owner}, and unregisters services owned by {@code owner}. ZenLib also
   * automatically closes any open lifecycle when {@code owner} disables.
   *
   * @param owner owning plugin
   * @return lifecycle scope for {@code owner}
   */
  @ExperimentalApi
  PluginLifecycle lifecycle(Plugin owner);

  /**
   * Checks whether this ZenLib instance satisfies the caller's minimum required API version.
   *
   * @param minimumRequired minimum semantic version required by the caller
   * @return {@code true} if compatible
   */
  default boolean isApiCompatible(ZenVersion minimumRequired) {
    return apiVersion().isCompatibleWith(minimumRequired);
  }
}
