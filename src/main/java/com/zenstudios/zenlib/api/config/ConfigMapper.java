package com.zenstudios.zenlib.api.config;

import com.zenstudios.zenlib.api.ExperimentalApi;

/**
 * Maps a validated YAML document into an immutable, strongly typed configuration model {@code T}.
 *
 * @param <T> immutable configuration model type
 */
@ExperimentalApi
@FunctionalInterface
public interface ConfigMapper<T> {

  /**
   * Parses and validates {@code root}, recording any field errors into {@code validator}.
   *
   * <p>If {@code validator.hasErrors()} is {@code true} upon return, the result is discarded and
   * any previously active configuration snapshot remains untouched.
   */
  T map(ConfigNode root, ValidationContext validator);
}
