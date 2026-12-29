package com.zenstudios.zenlib.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.zenstudios.zenlib.api.cooldown.CooldownTracker;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

final class DefaultCooldownServiceTest {

  private static final class MutableClock extends Clock {
    private final AtomicLong millis = new AtomicLong(1_000_000L);

    void advance(Duration delta) {
      millis.addAndGet(delta.toMillis());
    }

    @Override
    public ZoneId getZone() {
      return ZoneId.of("UTC");
    }

    @Override
    public Clock withZone(ZoneId zone) {
      return this;
    }

    @Override
    public Instant instant() {
      return Instant.ofEpochMilli(millis.get());
    }
  }

  @Test
  void tracksExpirationRemainingSecondsAndPruning() {
    MutableClock clock = new MutableClock();
    CooldownTracker<UUID> tracker = new DefaultCooldownService().createTracker(clock);
    UUID alice = UUID.randomUUID();
    UUID bob = UUID.randomUUID();

    assertFalse(tracker.isOnCooldown(alice));
    assertEquals(0L, tracker.remainingSeconds(alice));

    tracker.start(alice, Duration.ofSeconds(10));
    tracker.start(bob, Duration.ofSeconds(3));
    assertTrue(tracker.isOnCooldown(alice));
    assertEquals(10L, tracker.remainingSeconds(alice));

    clock.advance(Duration.ofMillis(3500));
    assertFalse(tracker.isOnCooldown(bob));
    assertEquals(7L, tracker.remainingSeconds(alice));

    tracker.start(bob, Duration.ofSeconds(1));
    clock.advance(Duration.ofSeconds(2));
    assertEquals(1, tracker.pruneExpired());
    assertEquals(1, tracker.size());

    tracker.clear(alice);
    assertFalse(tracker.isOnCooldown(alice));
    assertEquals(0, tracker.size());
  }
}
