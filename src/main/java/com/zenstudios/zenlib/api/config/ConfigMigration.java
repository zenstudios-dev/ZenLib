package com.zenstudios.zenlib.api.config;

import com.zenstudios.zenlib.api.ExperimentalApi;

/**
 * Single forward schema migration transforming a configuration document from {@link #fromVersion()}
 * to {@link #toVersion()}.
 */
@ExperimentalApi
public interface ConfigMigration {

  /** Schema version expected before this migration runs. */
  int fromVersion();

  /** Schema version produced after this migration succeeds (must be {@code > fromVersion()}). */
  int toVersion();

  /**
   * Mutates {@code root} in place while preserving user values wherever possible.
   *
   * @param root mutable YAML configuration root
   */
  void migrate(MutableConfigNode root);
}
