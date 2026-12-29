package com.zenstudios.zenlib.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.zenstudios.zenlib.api.ZenScheduler;
import com.zenstudios.zenlib.api.lifecycle.PluginLifecycle;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.Test;

final class PluginLifecycleTest {

  private interface SampleService extends AutoCloseable {
    @Override
    void close();
  }

  @Test
  void disposesResourcesInLifoOrderAndIsolatesDisposalFailures() {
    DefaultServiceRegistry registry = new DefaultServiceRegistry();
    ZenScheduler scheduler = mock(ZenScheduler.class);
    Plugin plugin = mock(Plugin.class);
    when(plugin.getName()).thenReturn("SamplePlugin");

    LifecycleCoordinator coordinator =
        new LifecycleCoordinator(registry, scheduler, Logger.getAnonymousLogger());
    PluginLifecycle lifecycle = coordinator.lifecycleFor(plugin);

    List<String> order = new ArrayList<>();
    lifecycle.onClose(() -> order.add("first"));
    lifecycle.track(() -> {
      order.add("failing-second");
      throw new IllegalStateException("boom");
    });
    SampleService service = () -> order.add("third-service");
    lifecycle.registerService(SampleService.class, service);

    assertEquals(1, coordinator.activeLifecycleCount());
    assertTrue(registry.find(SampleService.class).isPresent());

    lifecycle.close();
    lifecycle.close(); // idempotent

    assertTrue(lifecycle.isClosed());
    assertEquals(0, coordinator.activeLifecycleCount());
    assertEquals(List.of("third-service", "failing-second", "first"), order);
    assertTrue(registry.find(SampleService.class).isEmpty());
    verify(scheduler).cancelTasks(plugin);
  }

  @Test
  void initializeFailureCleansUpPartiallyCreatedResources() {
    DefaultServiceRegistry registry = new DefaultServiceRegistry();
    ZenScheduler scheduler = mock(ZenScheduler.class);
    Plugin plugin = mock(Plugin.class);
    when(plugin.getName()).thenReturn("FailingPlugin");

    LifecycleCoordinator coordinator =
        new LifecycleCoordinator(registry, scheduler, Logger.getAnonymousLogger());
    PluginLifecycle lifecycle = coordinator.lifecycleFor(plugin);

    List<String> cleaned = new ArrayList<>();
    IllegalStateException failure =
        assertThrows(
            IllegalStateException.class,
            () ->
                lifecycle.initialize(() -> {
                  lifecycle.onClose(() -> cleaned.add("db"));
                  lifecycle.registerService(String.class, "partial");
                  throw new IllegalArgumentException("bad config");
                }));

    assertTrue(failure.getMessage().contains("FailingPlugin"));
    assertTrue(lifecycle.isClosed());
    assertEquals(List.of("db"), cleaned);
    assertTrue(registry.find(String.class).isEmpty());
    verify(scheduler).cancelTasks(plugin);
  }

  @Test
  void handlePluginDisableCleansUpLeakedPluginScopesAndDirectRegistrations() {
    DefaultServiceRegistry registry = new DefaultServiceRegistry();
    ZenScheduler scheduler = mock(ZenScheduler.class);
    Plugin plugin = mock(Plugin.class);
    when(plugin.getName()).thenReturn("LeakyPlugin");

    LifecycleCoordinator coordinator =
        new LifecycleCoordinator(registry, scheduler, Logger.getAnonymousLogger());
    registry.register(plugin, String.class, "direct-service");

    coordinator.handlePluginDisable(plugin);

    assertTrue(registry.find(String.class).isEmpty());
    verify(scheduler).cancelTasks(plugin);
  }
}
