package com.zenstudios.zenlib.internal;

import com.zenstudios.zenlib.api.cooldown.CooldownService;
import com.zenstudios.zenlib.api.cooldown.CooldownTracker;
import java.time.Clock;
import java.time.Duration;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/** Thread-safe implementation of {@link CooldownService} and {@link CooldownTracker}. */
public final class DefaultCooldownService implements CooldownService {

  @Override
  public <K> CooldownTracker<K> createTracker() {
    return createTracker(Clock.systemUTC());
  }

  @Override
  public <K> CooldownTracker<K> createTracker(Clock clock) {
    return new DefaultCooldownTracker<>(Objects.requireNonNull(clock, "clock"));
  }

  private static final class DefaultCooldownTracker<K> implements CooldownTracker<K> {
    private final Clock clock;
    private final ConcurrentHashMap<K, Long> expiresAtMillis = new ConcurrentHashMap<>();

    private DefaultCooldownTracker(Clock clock) {
      this.clock = clock;
    }

    @Override
    public void start(K key, Duration duration) {
      Objects.requireNonNull(key, "key");
      Objects.requireNonNull(duration, "duration");
      long millis = duration.toMillis();
      if (millis <= 0L) {
        expiresAtMillis.remove(key);
        return;
      }
      expiresAtMillis.put(key, clock.millis() + millis);
    }

    @Override
    public boolean isOnCooldown(K key) {
      return !remaining(key).isZero();
    }

    @Override
    public Duration remaining(K key) {
      Objects.requireNonNull(key, "key");
      Long expires = expiresAtMillis.get(key);
      if (expires == null) {
        return Duration.ZERO;
      }
      long diff = expires - clock.millis();
      if (diff <= 0L) {
        expiresAtMillis.remove(key, expires);
        return Duration.ZERO;
      }
      return Duration.ofMillis(diff);
    }

    @Override
    public long remainingSeconds(K key) {
      long millis = remaining(key).toMillis();
      return millis <= 0L ? 0L : (millis + 999L) / 1000L;
    }

    @Override
    public void clear(K key) {
      Objects.requireNonNull(key, "key");
      expiresAtMillis.remove(key);
    }

    @Override
    public void clearAll() {
      expiresAtMillis.clear();
    }

    @Override
    public int pruneExpired() {
      long now = clock.millis();
      int removed = 0;
      for (var entry : expiresAtMillis.entrySet()) {
        if (entry.getValue() <= now && expiresAtMillis.remove(entry.getKey(), entry.getValue())) {
          removed++;
        }
      }
      return removed;
    }

    @Override
    public int size() {
      return expiresAtMillis.size();
    }
  }
}
