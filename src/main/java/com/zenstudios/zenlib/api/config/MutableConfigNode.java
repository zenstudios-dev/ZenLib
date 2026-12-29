package com.zenstudios.zenlib.api.config;

import com.zenstudios.zenlib.api.ExperimentalApi;

/**
 * Mutable YAML configuration node supplied exclusively to {@link ConfigMigration} steps.
 *
 * <p>Migrations should preserve existing user values whenever renaming, restructuring, or adding
 * keys.
 */
@ExperimentalApi
public interface MutableConfigNode extends ConfigNode {

  /** Sets the value at {@code path}, creating intermediate sections as needed. */
  void set(String path, Object value);

  /** Sets {@code value} at {@code path} only if no value is currently present there. */
  void setIfAbsent(String path, Object value);

  /**
   * Moves an existing value from {@code fromPath} to {@code toPath} when {@code fromPath} exists
   * and {@code toPath} is absent, removing {@code fromPath}.
   *
   * @return {@code true} if a value was moved
   */
  boolean rename(String fromPath, String toPath);

  /** Removes the key or section at {@code path}. */
  void remove(String path);
}
