package com.zenstudios.zenlib.api.cooldown;

import com.zenstudios.zenlib.api.ExperimentalApi;
import java.time.Duration;

/**
 * Thread-safe, key-scoped cooldown tracker with explicit expiration and pruning support.
 *
 * <p><strong>Thread safety:</strong> All methods are thread-safe and lock-free for lookups.
 *
 * @param <K> key type (typically {@link java.util.UUID} or a composite key record)
 */
@ExperimentalApi
public interface CooldownTracker<K> {

  /** Starts or replaces a cooldown for {@code key}. A zero or negative duration clears it. */
  void start(K key, Duration duration);

  /** Returns whether {@code key} currently has an active, unexpired cooldown. */
  boolean isOnCooldown(K key);

  /** Returns the remaining cooldown duration, or {@link Duration#ZERO} if not on cooldown. */
  Duration remaining(K key);

  /** Returns whole seconds remaining (rounded up), or {@code 0} if not on cooldown. */
  long remainingSeconds(K key);

  /** Clears any active cooldown for {@code key}. */
  void clear(K key);

  /** Clears all tracked cooldowns. */
  void clearAll();

  /** Removes expired entries and returns the number of entries pruned. */
  int pruneExpired();

  /** Returns the current number of stored entries (including unexpired ones). */
  int size();
}
