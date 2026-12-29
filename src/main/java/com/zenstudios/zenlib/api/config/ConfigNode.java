package com.zenstudios.zenlib.api.config;

import com.zenstudios.zenlib.api.ExperimentalApi;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Read-only view of a YAML configuration section passed to {@link ConfigMapper}.
 *
 * <p>All returned collections are unmodifiable snapshots.
 */
@ExperimentalApi
public interface ConfigNode {

  /** Returns whether a value or subsection exists at {@code path}. */
  boolean contains(String path);

  /** Returns the direct child keys of this section in document order. */
  Set<String> keys();

  /** Returns the raw YAML value at {@code path}, if present. */
  Optional<Object> raw(String path);

  /** Returns a string value at {@code path}, or {@code defaultValue} if missing or not a string. */
  String getString(String path, String defaultValue);

  /** Returns an exact string value at {@code path}, if present and of type {@link String}. */
  Optional<String> findString(String path);

  /** Returns an integer value at {@code path}, or {@code defaultValue} if missing or invalid. */
  int getInt(String path, int defaultValue);

  /** Returns an exact integer value at {@code path} if present and integral. */
  Optional<Integer> findInt(String path);

  /** Returns a long value at {@code path}, or {@code defaultValue} if missing or invalid. */
  long getLong(String path, long defaultValue);

  /** Returns an exact long value at {@code path} if present and integral. */
  Optional<Long> findLong(String path);

  /**
   * Returns a finite double value at {@code path}, or {@code defaultValue} if missing or invalid.
   */
  double getDouble(String path, double defaultValue);

  /** Returns a finite double value at {@code path}, if present and numeric. */
  Optional<Double> findDouble(String path);

  /** Returns a boolean value at {@code path}, or {@code defaultValue} if missing or non-boolean. */
  boolean getBoolean(String path, boolean defaultValue);

  /** Returns a boolean value at {@code path}, if present and of type {@link Boolean}. */
  Optional<Boolean> findBoolean(String path);

  /** Returns an unmodifiable list of strings at {@code path}, or an empty list if missing. */
  List<String> getStringList(String path);

  /** Returns a child section at {@code path}, if present and a YAML mapping. */
  Optional<ConfigNode> findSection(String path);
}
