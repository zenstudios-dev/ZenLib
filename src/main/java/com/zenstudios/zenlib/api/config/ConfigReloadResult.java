package com.zenstudios.zenlib.api.config;

import com.zenstudios.zenlib.api.ExperimentalApi;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Outcome of a transactional {@link ManagedConfig#reload()} call.
 *
 * @param <T> immutable configuration model type
 */
@ExperimentalApi
public record ConfigReloadResult<T>(
    boolean success,
    T activeConfig,
    boolean migrated,
    int previousSchemaVersion,
    int activeSchemaVersion,
    List<ValidationError> errors) {

  public ConfigReloadResult {
    Objects.requireNonNull(activeConfig, "activeConfig");
    errors = errors == null ? List.of() : List.copyOf(errors);
  }

  public Optional<String> formattedErrors() {
    if (errors.isEmpty()) {
      return Optional.empty();
    }
    StringBuilder sb = new StringBuilder();
    for (int i = 0; i < errors.size(); i++) {
      if (i > 0) {
        sb.append(System.lineSeparator());
      }
      sb.append("- ").append(errors.get(i));
    }
    return Optional.of(sb.toString());
  }
}
