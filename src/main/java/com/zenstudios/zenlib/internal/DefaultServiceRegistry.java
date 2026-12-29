package com.zenstudios.zenlib.internal;

import com.zenstudios.zenlib.api.ServiceRegistry;
import java.util.Iterator;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import org.bukkit.plugin.Plugin;

/**
 * Thread-safe implementation of {@link ServiceRegistry} with optional plugin-ownership tracking.
 */
public final class DefaultServiceRegistry implements ServiceRegistry {

  private record Entry(Plugin owner, Object instance) {}

  private final ConcurrentMap<Class<?>, Entry> services = new ConcurrentHashMap<>();

  @Override
  public <T> void register(Class<T> serviceType, T implementation) {
    registerInternal(null, serviceType, implementation);
  }

  @Override
  public <T> void register(Plugin owner, Class<T> serviceType, T implementation) {
    Objects.requireNonNull(owner, "owner");
    registerInternal(owner, serviceType, implementation);
  }

  private <T> void registerInternal(Plugin owner, Class<T> serviceType, T implementation) {
    Objects.requireNonNull(serviceType, "serviceType");
    Objects.requireNonNull(implementation, "implementation");
    if (!serviceType.isInstance(implementation)) {
      throw new IllegalArgumentException(
          implementation.getClass().getName() + " does not implement " + serviceType.getName());
    }
    if (services.putIfAbsent(serviceType, new Entry(owner, implementation)) != null) {
      throw new IllegalStateException("Service already registered: " + serviceType.getName());
    }
  }

  @Override
  public <T> Optional<T> find(Class<T> serviceType) {
    Objects.requireNonNull(serviceType, "serviceType");
    Entry entry = services.get(serviceType);
    return entry == null ? Optional.empty() : Optional.of(serviceType.cast(entry.instance()));
  }

  @Override
  public <T> T require(Class<T> serviceType) {
    return find(serviceType)
        .orElseThrow(() ->
            new IllegalStateException(
                "Required ZenLib service is not registered: " + serviceType.getName()));
  }

  @Override
  public <T> boolean unregister(Class<T> serviceType) {
    Objects.requireNonNull(serviceType, "serviceType");
    return services.remove(serviceType) != null;
  }

  @Override
  public int unregisterAll(Plugin owner) {
    Objects.requireNonNull(owner, "owner");
    int removed = 0;
    Iterator<Map.Entry<Class<?>, Entry>> it = services.entrySet().iterator();
    while (it.hasNext()) {
      Map.Entry<Class<?>, Entry> entry = it.next();
      if (owner.equals(entry.getValue().owner())
          && services.remove(entry.getKey(), entry.getValue())) {
        removed++;
      }
    }
    return removed;
  }

  /** Removes all registered services during ZenLib shutdown. */
  public void clear() {
    services.clear();
  }
}
