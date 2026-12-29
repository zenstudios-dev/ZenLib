package com.zenstudios.zenlib.api.config;

import com.zenstudios.zenlib.api.ExperimentalApi;
import java.util.Objects;

/**
 * Single configuration validation failure tied to a YAML path.
 *
 * @param path dot-delimited YAML key path (empty string for document-level errors)
 * @param message actionable human-readable explanation
 */
@ExperimentalApi
public record ValidationError(String path, String message) {
  public ValidationError {
    path = path == null ? "" : path;
    Objects.requireNonNull(message, "message");
  }

  @Override
  public String toString() {
    return path.isEmpty() ? message : path + ": " + message;
  }
}
