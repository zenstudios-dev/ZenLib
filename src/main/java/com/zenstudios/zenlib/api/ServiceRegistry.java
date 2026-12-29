package com.zenstudios.zenlib.api;

import java.util.Optional;
import org.bukkit.plugin.Plugin;

/**
 * Thread-safe typed service registry for ZenLib infrastructure services and cross-plugin APIs.
 *
 * <p><strong>Lifecycle &amp; Ownership:</strong> Services registered with an owning {@link Plugin}
 * are automatically unregistered when that plugin's {@link
 * com.zenstudios.zenlib.api.lifecycle.PluginLifecycle} closes or when the plugin disables,
 * preventing stale references to unloaded plugins.
 *
 * <p><strong>Thread safety:</strong> All operations are thread-safe.
 */
public interface ServiceRegistry {

  /**
   * Registers an unowned implementation for {@code serviceType}. Prefer {@link #register(Plugin,
   * Class, Object)} for plugin-provided services so lifecycle cleanup is automatic.
   *
   * @throws IllegalStateException if a service is already registered for {@code serviceType}
   */
  <T> void register(Class<T> serviceType, T implementation);

  /**
   * Registers an implementation for {@code serviceType} owned by {@code owner}.
   *
   * @throws IllegalStateException if a service is already registered for {@code serviceType}
   */
  <T> void register(Plugin owner, Class<T> serviceType, T implementation);

  /** Returns the registered implementation for {@code serviceType}, if present. */
  <T> Optional<T> find(Class<T> serviceType);

  /**
   * Returns the registered implementation for {@code serviceType} or throws an {@link
   * IllegalStateException} if unavailable.
   */
  <T> T require(Class<T> serviceType);

  /**
   * Unregisters the service associated with {@code serviceType}.
   *
   * @return {@code true} if a registration was removed
   */
  <T> boolean unregister(Class<T> serviceType);

  /**
   * Unregisters all services owned by {@code owner}.
   *
   * @return number of services unregistered
   */
  int unregisterAll(Plugin owner);
}
