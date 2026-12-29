package com.zenstudios.zenlib.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.Test;

final class DefaultServiceRegistryTest {

  @Test
  void registersFindsAndUnregistersServices() {
    DefaultServiceRegistry registry = new DefaultServiceRegistry();
    registry.register(CharSequence.class, "zen");

    assertEquals("zen", registry.require(CharSequence.class));
    assertTrue(registry.find(CharSequence.class).isPresent());
    assertTrue(registry.unregister(CharSequence.class));
    assertFalse(registry.unregister(CharSequence.class));
    assertTrue(registry.find(CharSequence.class).isEmpty());
  }

  @Test
  void unregistersOnlyServicesOwnedByDisablingPlugin() {
    DefaultServiceRegistry registry = new DefaultServiceRegistry();
    Plugin pluginA = mock(Plugin.class);
    Plugin pluginB = mock(Plugin.class);

    registry.register(pluginA, String.class, "fromA");
    registry.register(pluginA, Integer.class, 42);
    registry.register(pluginB, Long.class, 99L);

    assertEquals(2, registry.unregisterAll(pluginA));
    assertTrue(registry.find(String.class).isEmpty());
    assertTrue(registry.find(Integer.class).isEmpty());
    assertEquals(99L, registry.require(Long.class));
    assertEquals(0, registry.unregisterAll(pluginA));
  }

  @Test
  void rejectsDuplicateRegistrationAndMissingLookup() {
    DefaultServiceRegistry registry = new DefaultServiceRegistry();
    registry.register(String.class, "first");

    assertThrows(IllegalStateException.class, () -> registry.register(String.class, "second"));
    assertThrows(IllegalStateException.class, () -> registry.require(Integer.class));
  }

  @Test
  void allowsExactlyOneWinnerUnderConcurrentRegistration() throws Exception {
    DefaultServiceRegistry registry = new DefaultServiceRegistry();
    int threads = 8;
    ExecutorService pool = Executors.newFixedThreadPool(threads);
    CountDownLatch start = new CountDownLatch(1);
    AtomicInteger wins = new AtomicInteger();

    try {
      List<Callable<Boolean>> tasks = new ArrayList<>();
      for (int i = 0; i < threads; i++) {
        String value = "worker-" + i;
        tasks.add(() -> {
          start.await(5, TimeUnit.SECONDS);
          try {
            registry.register(String.class, value);
            wins.incrementAndGet();
            return true;
          } catch (IllegalStateException duplicate) {
            return false;
          }
        });
      }
      List<Future<Boolean>> futures = new ArrayList<>();
      for (Callable<Boolean> task : tasks) {
        futures.add(pool.submit(task));
      }
      start.countDown();
      for (Future<Boolean> future : futures) {
        future.get(5, TimeUnit.SECONDS);
      }
      assertEquals(1, wins.get());
      assertTrue(registry.find(String.class).isPresent());
    } finally {
      pool.shutdownNow();
    }
  }
}
