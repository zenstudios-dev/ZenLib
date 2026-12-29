package com.zenstudios.zenlib.api.cooldown;

import com.zenstudios.zenlib.api.ExperimentalApi;
import java.time.Clock;

/**
 * Factory service for creating thread-safe {@link CooldownTracker} instances.
 *
 * <p><strong>Thread safety:</strong> Stateless and thread-safe.
 */
@ExperimentalApi
public interface CooldownService {

  /** Creates a cooldown tracker using {@link Clock#systemUTC()}. */
  <K> CooldownTracker<K> createTracker();

  /**
   * Creates a cooldown tracker using the supplied {@link Clock} (ideal for deterministic tests).
   */
  <K> CooldownTracker<K> createTracker(Clock clock);
}
