package com.zenstudios.zenlib.api.config;

import com.zenstudios.zenlib.api.ExperimentalApi;
import java.util.List;

/**
 * Accumulates structured validation errors during configuration mapping so administrators receive
 * all configuration problems in one pass.
 */
@ExperimentalApi
public interface ValidationContext {

  /** Records a validation failure at {@code path}. */
  void error(String path, String message);

  /** Validates that {@code value} is non-null and not blank. */
  default String requireNonBlank(String path, String value) {
    if (value == null || value.isBlank()) {
      error(path, "must not be blank");
      return "";
    }
    return value;
  }

  /** Validates that {@code value} lies within {@code [min, max]} inclusive. */
  default int requireRange(String path, int value, int min, int max) {
    if (value < min || value > max) {
      error(path, "must be between " + min + " and " + max + " (got " + value + ")");
    }
    return value;
  }

  /** Validates that {@code value} is strictly positive ({@code > 0}). */
  default int requirePositive(String path, int value) {
    if (value <= 0) {
      error(path, "must be > 0 (got " + value + ")");
    }
    return value;
  }

  /** Validates that {@code value} is finite and non-negative ({@code >= 0.0}). */
  default double requireNonNegative(String path, double value) {
    if (!Double.isFinite(value) || value < 0.0) {
      error(path, "must be a finite number >= 0 (got " + value + ")");
    }
    return value;
  }

  /** Returns whether any validation errors have been recorded. */
  boolean hasErrors();

  /** Returns an unmodifiable list of all recorded validation errors. */
  List<ValidationError> errors();
}
