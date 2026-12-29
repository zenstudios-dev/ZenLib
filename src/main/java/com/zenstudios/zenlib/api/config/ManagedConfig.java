package com.zenstudios.zenlib.api.config;

import com.zenstudios.zenlib.api.ExperimentalApi;
import java.nio.file.Path;

/**
 * Thread-safe handle to a loaded, strongly typed configuration snapshot with transactional reload
 * support.
 *
 * <p><strong>Thread safety:</strong> {@link #current()} is lock-free and safe to call from any
 * thread. {@link #reload()} is synchronized to serialize disk I/O and atomic snapshot publication;
 * if validation fails, {@link #current()} continues returning the last known valid configuration.
 *
 * @param <T> immutable configuration model type
 */
@ExperimentalApi
public interface ManagedConfig<T> {

  /** Returns the currently active, validated configuration snapshot. */
  T current();

  /** Returns the file path backing this configuration. */
  Path file();

  /** Returns the active schema version of the loaded configuration. */
  int schemaVersion();

  /**
   * Reloads the configuration from disk, runs any pending forward migrations in memory, validates
   * the resulting model, and atomically publishes it only if all steps succeed.
   *
   * <p>Never throws on invalid user YAML or validation failures; inspect {@link
   * ConfigReloadResult#success()} and {@link ConfigReloadResult#errors()}.
   */
  ConfigReloadResult<T> reload();
}
