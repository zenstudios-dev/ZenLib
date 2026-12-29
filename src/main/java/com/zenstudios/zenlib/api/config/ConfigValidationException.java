package com.zenstudios.zenlib.api.config;

import com.zenstudios.zenlib.api.ExperimentalApi;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/** Thrown when loading or migrating a configuration fails syntax, schema, or validation checks. */
@ExperimentalApi
public final class ConfigValidationException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  private final transient List<ValidationError> errors;

  public ConfigValidationException(String summary, List<ValidationError> errors) {
    super(formatMessage(summary, errors));
    this.errors = List.copyOf(Objects.requireNonNull(errors, "errors"));
  }

  public ConfigValidationException(String summary, List<ValidationError> errors, Throwable cause) {
    super(formatMessage(summary, errors), cause);
    this.errors = List.copyOf(Objects.requireNonNull(errors, "errors"));
  }

  /** Returns the unmodifiable list of structured validation errors. */
  public List<ValidationError> errors() {
    return errors == null ? List.of() : errors;
  }

  private static String formatMessage(String summary, List<ValidationError> errors) {
    Objects.requireNonNull(summary, "summary");
    if (errors == null || errors.isEmpty()) {
      return summary;
    }
    String details =
        errors.stream().map(e -> "  - " + e).collect(Collectors.joining(System.lineSeparator()));
    return summary + System.lineSeparator() + details;
  }
}
