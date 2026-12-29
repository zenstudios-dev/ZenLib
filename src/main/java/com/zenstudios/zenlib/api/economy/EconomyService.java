package com.zenstudios.zenlib.api.economy;

import com.zenstudios.zenlib.api.ExperimentalApi;
import java.util.Optional;

/**
 * Runtime-detected economy bridge service.
 *
 * <p>Isolates optional third-party economy APIs (such as Vault / VaultUnlocked) so dependent
 * plugins never fail to load when no economy plugin is installed.
 *
 * <p><strong>Thread safety:</strong> {@link #provider()} and {@link #isAvailable()} are lock-free
 * and thread-safe.
 */
@ExperimentalApi
public interface EconomyService {

  /** Returns the active economy provider, if one is installed and registered. */
  Optional<EconomyProvider> provider();

  /** Returns whether an economy provider is currently available. */
  default boolean isAvailable() {
    return provider().map(EconomyProvider::isAvailable).orElse(false);
  }

  /** Re-probes the server's service manager for an economy provider (e.g., on config reload). */
  void refresh();
}
