package com.zenstudios.zenlib.api.lifecycle;

import com.zenstudios.zenlib.api.ExperimentalApi;
import java.util.Optional;
import org.bukkit.plugin.Plugin;

/**
 * Plugin-owned lifecycle and resource scope coordinating service registration, resource disposal,
 * and scheduled task cleanup.
 *
 * <p><strong>Ownership &amp; Shutdown:</strong>
 *
 * <ul>
 *   <li>Every resource tracked via {@link #track(AutoCloseable)} or {@link #onClose(Runnable)} is
 *       disposed in reverse registration (LIFO) order when {@link #close()} runs.
 *   <li>Every service registered via {@link #registerService(Class, Object)} is automatically
 *       unregistered from ZenLib's {@link com.zenstudios.zenlib.api.ServiceRegistry} on close.
 *   <li>All {@link com.zenstudios.zenlib.api.ZenScheduler} tasks owned by {@link #owner()} are
 *       cancelled on close.
 *   <li>Disposal failures from one resource are logged and do not prevent subsequent resources,
 *       services, or tasks from being cleaned up.
 *   <li>ZenLib automatically closes open lifecycles when the owning plugin disables so global
 *       registries never retain references to disabled plugins.
 * </ul>
 *
 * <p><strong>Thread safety:</strong> All methods are thread-safe. {@link #close()} is idempotent.
 */
@ExperimentalApi
public interface PluginLifecycle extends AutoCloseable {

  /** Returns the plugin that owns this lifecycle scope. */
  Plugin owner();

  /** Returns whether this lifecycle scope has been closed. */
  boolean isClosed();

  /**
   * Executes {@code initializer} inside this lifecycle scope. If {@code initializer} throws, any
   * resources, services, or tasks already registered in this scope are immediately cleaned up
   * before rethrowing a diagnostic {@link IllegalStateException} (preserving the original cause).
   */
  void initialize(Runnable initializer);

  /**
   * Tracks an {@link AutoCloseable} resource for LIFO disposal on shutdown and returns it for
   * convenient inline wiring.
   *
   * @throws IllegalStateException if this lifecycle is already closed
   */
  <T extends AutoCloseable> T track(T resource);

  /**
   * Registers a cleanup action to execute in LIFO order on shutdown.
   *
   * @throws IllegalStateException if this lifecycle is already closed
   */
  void onClose(Runnable cleanupAction);

  /**
   * Registers {@code implementation} under {@code serviceType} in ZenLib's shared {@link
   * com.zenstudios.zenlib.api.ServiceRegistry} tagged with {@link #owner()}. If {@code
   * implementation} implements {@link AutoCloseable}, it is also automatically tracked for
   * disposal.
   *
   * @throws IllegalStateException if this lifecycle is closed or the service is already registered
   */
  <T> T registerService(Class<T> serviceType, T implementation);

  /** Looks up a service from ZenLib's shared {@link com.zenstudios.zenlib.api.ServiceRegistry}. */
  <T> Optional<T> findService(Class<T> serviceType);

  /** Looks up a required service from ZenLib's shared service registry. */
  <T> T requireService(Class<T> serviceType);

  /**
   * Idempotently disposes all tracked resources (LIFO), unregisters owned services, and cancels all
   * owned scheduled tasks. Never throws checked exceptions.
   */
  @Override
  void close();
}
