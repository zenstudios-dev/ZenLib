package com.zenstudios.zenlib.api;

import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Lifecycle-managed accessor for the active {@link ZenLibApi} instance.
 *
 * <p>Prefer discovering {@link ZenLibApi} through Paper's {@code ServicesManager} and injecting it
 * into plugin services. This provider offers a safe fallback with clear diagnostics when ZenLib is
 * not loaded or has already shut down.
 *
 * <p><strong>Thread safety:</strong> All methods are lock-free and thread-safe.
 */
public final class ZenLibProvider {

  private static final AtomicReference<Registration> ACTIVE = new AtomicReference<>();

  private ZenLibProvider() {}

  /**
   * Returns the active {@link ZenLibApi} instance.
   *
   * @return active API instance
   * @throws IllegalStateException if ZenLib is not currently enabled
   */
  public static ZenLibApi get() {
    Registration registration = ACTIVE.get();
    if (registration == null) {
      throw new IllegalStateException(
          "ZenLib is not loaded or enabled. Ensure ZenLib is installed in plugins/ and declared"
              + " as a required dependency in paper-plugin.yml.");
    }
    return registration.api;
  }

  /** Returns the active {@link ZenLibApi} if ZenLib is enabled. */
  public static Optional<ZenLibApi> find() {
    Registration registration = ACTIVE.get();
    return registration == null ? Optional.empty() : Optional.of(registration.api);
  }

  /**
   * Verifies that ZenLib is active and compatible with {@code minimumRequired}.
   *
   * @param minimumRequired minimum ZenLib API version required by the calling plugin
   * @return active compatible {@link ZenLibApi}
   * @throws IllegalStateException if ZenLib is unavailable or incompatible
   */
  public static ZenLibApi requireCompatible(ZenVersion minimumRequired) {
    Objects.requireNonNull(minimumRequired, "minimumRequired");
    ZenLibApi api = get();
    if (!api.isApiCompatible(minimumRequired)) {
      throw new IllegalStateException(
          "Incompatible ZenLib API version: running "
              + api.apiVersion()
              + ", required compatible with "
              + minimumRequired);
    }
    return api;
  }

  /**
   * Internal lifecycle hook invoked by {@code ZenLibPlugin} on startup.
   *
   * <p>Only the returned {@link Registration} handle can unregister this API instance, preventing
   * unrelated plugins from detaching the active ZenLib runtime.
   *
   * @param api newly initialized API instance
   * @return exclusive registration handle to be closed on ZenLib shutdown
   * @throws IllegalStateException if an API instance is already registered
   */
  public static Registration register(ZenLibApi api) {
    Objects.requireNonNull(api, "api");
    Registration registration = new Registration(api);
    if (!ACTIVE.compareAndSet(null, registration)) {
      throw new IllegalStateException("ZenLibApi is already registered");
    }
    return registration;
  }

  /** Exclusive handle controlling the lifetime of a registered {@link ZenLibApi}. */
  public static final class Registration implements AutoCloseable {
    private final ZenLibApi api;

    private Registration(ZenLibApi api) {
      this.api = api;
    }

    /** Detaches the registered {@link ZenLibApi} if this registration is still active. */
    @Override
    public void close() {
      ACTIVE.compareAndSet(this, null);
    }
  }
}
