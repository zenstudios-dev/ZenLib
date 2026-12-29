package com.zenstudios.zenlib.api.message;

import com.zenstudios.zenlib.api.ExperimentalApi;
import com.zenstudios.zenlib.api.config.ValidationError;
import java.util.List;
import java.util.Set;

/**
 * Outcome of a transactional {@link MessageBundle#reload()} operation.
 *
 * @param success whether all locale files parsed and validated cleanly
 * @param loadedLocales normalized locale identifiers currently active
 * @param errors structured validation errors (empty when {@code success} is {@code true})
 */
@ExperimentalApi
public record MessageReloadResult(
    boolean success, Set<String> loadedLocales, List<ValidationError> errors) {

  public MessageReloadResult {
    loadedLocales = loadedLocales == null ? Set.of() : Set.copyOf(loadedLocales);
    errors = errors == null ? List.of() : List.copyOf(errors);
  }
}
