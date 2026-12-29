package com.zenstudios.zenlib.internal;

import com.zenstudios.zenlib.api.ServiceRegistry;
import com.zenstudios.zenlib.api.ZenScheduler;
import com.zenstudios.zenlib.api.lifecycle.PluginLifecycle;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Objects;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.plugin.Plugin;

/** Thread-safe, LIFO-disposing implementation of {@link PluginLifecycle}. */
public final class DefaultPluginLifecycle implements PluginLifecycle {

  private final Plugin owner;
  private final ServiceRegistry services;
  private final ZenScheduler scheduler;
  private final Logger logger;
  private final Runnable onClosedCallback;

  private final Object lock = new Object();
  private final Deque<AutoCloseable> resources = new ArrayDeque<>();
  private boolean closed;

  public DefaultPluginLifecycle(
      Plugin owner,
      ServiceRegistry services,
      ZenScheduler scheduler,
      Logger logger,
      Runnable onClosedCallback) {
    this.owner = Objects.requireNonNull(owner, "owner");
    this.services = Objects.requireNonNull(services, "services");
    this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
    this.logger = Objects.requireNonNull(logger, "logger");
    this.onClosedCallback = onClosedCallback != null ? onClosedCallback : () -> {};
  }

  @Override
  public Plugin owner() {
    return owner;
  }

  @Override
  public boolean isClosed() {
    synchronized (lock) {
      return closed;
    }
  }

  @Override
  public void initialize(Runnable initializer) {
    Objects.requireNonNull(initializer, "initializer");
    ensureOpen();
    try {
      initializer.run();
    } catch (RuntimeException | Error error) {
      close();
      if (error instanceof Error e) {
        throw e;
      }
      throw new IllegalStateException(
          "Initialization failed for plugin " + owner.getName() + "; partial resources cleaned up",
          error);
    }
  }

  @Override
  public <T extends AutoCloseable> T track(T resource) {
    Objects.requireNonNull(resource, "resource");
    synchronized (lock) {
      ensureOpenLocked();
      resources.addLast(resource);
      return resource;
    }
  }

  @Override
  public void onClose(Runnable cleanupAction) {
    Objects.requireNonNull(cleanupAction, "cleanupAction");
    track(cleanupAction::run);
  }

  @Override
  public <T> T registerService(Class<T> serviceType, T implementation) {
    Objects.requireNonNull(serviceType, "serviceType");
    Objects.requireNonNull(implementation, "implementation");
    synchronized (lock) {
      ensureOpenLocked();
      services.register(owner, serviceType, implementation);
      if (implementation instanceof AutoCloseable closeable) {
        resources.addLast(closeable);
      }
      return implementation;
    }
  }

  @Override
  public <T> Optional<T> findService(Class<T> serviceType) {
    return services.find(serviceType);
  }

  @Override
  public <T> T requireService(Class<T> serviceType) {
    return services.require(serviceType);
  }

  @Override
  public void close() {
    Deque<AutoCloseable> toDispose;
    synchronized (lock) {
      if (closed) {
        return;
      }
      closed = true;
      toDispose = new ArrayDeque<>(resources);
      resources.clear();
    }

    try {
      scheduler.cancelTasks(owner);
    } catch (RuntimeException error) {
      logger.log(
          Level.WARNING, "Error cancelling scheduled tasks for plugin " + owner.getName(), error);
    }

    try {
      services.unregisterAll(owner);
    } catch (RuntimeException error) {
      logger.log(
          Level.WARNING, "Error unregistering services for plugin " + owner.getName(), error);
    }

    while (!toDispose.isEmpty()) {
      AutoCloseable resource = toDispose.removeLast();
      try {
        resource.close();
      } catch (Exception error) {
        logger.log(
            Level.WARNING, "Error closing managed resource for plugin " + owner.getName(), error);
      }
    }

    onClosedCallback.run();
  }

  private void ensureOpen() {
    synchronized (lock) {
      ensureOpenLocked();
    }
  }

  private void ensureOpenLocked() {
    if (closed) {
      throw new IllegalStateException(
          "PluginLifecycle for " + owner.getName() + " is already closed");
    }
  }
}
