package com.zenstudios.zenlib.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.zenstudios.zenlib.api.ScheduledTask;
import com.zenstudios.zenlib.api.SchedulerCapabilities;
import io.papermc.paper.threadedregions.scheduler.AsyncScheduler;
import io.papermc.paper.threadedregions.scheduler.EntityScheduler;
import io.papermc.paper.threadedregions.scheduler.GlobalRegionScheduler;
import io.papermc.paper.threadedregions.scheduler.RegionScheduler;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import org.bukkit.Location;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

final class PaperZenSchedulerTest {

  private Server server;
  private GlobalRegionScheduler globalScheduler;
  private RegionScheduler regionScheduler;
  private AsyncScheduler asyncScheduler;
  private Plugin plugin;
  private PaperZenScheduler scheduler;

  @BeforeEach
  void setUp() {
    server = mock(Server.class);
    globalScheduler = mock(GlobalRegionScheduler.class);
    regionScheduler = mock(RegionScheduler.class);
    asyncScheduler = mock(AsyncScheduler.class);
    plugin = mock(Plugin.class);

    when(server.getGlobalRegionScheduler()).thenReturn(globalScheduler);
    when(server.getRegionScheduler()).thenReturn(regionScheduler);
    when(server.getAsyncScheduler()).thenReturn(asyncScheduler);

    scheduler =
        new PaperZenScheduler(server, new SchedulerCapabilities(true, true, true, true, true));
  }

  @Test
  @SuppressWarnings("unchecked")
  void tracksAndUntracksOneShotGlobalTaskOnCompletion() {
    AtomicReference<Consumer<io.papermc.paper.threadedregions.scheduler.ScheduledTask>> captured =
        new AtomicReference<>();
    var paperTask = mock(io.papermc.paper.threadedregions.scheduler.ScheduledTask.class);
    when(globalScheduler.run(eq(plugin), any()))
        .thenAnswer(inv -> {
          captured.set(inv.getArgument(1));
          return paperTask;
        });

    AtomicBoolean ran = new AtomicBoolean();
    ScheduledTask handle = scheduler.runGlobal(plugin, () -> ran.set(true));
    assertEquals(1, scheduler.activeTaskCount(plugin));
    assertFalse(handle.isCancelled());

    captured.get().accept(paperTask);
    assertTrue(ran.get());
    assertEquals(0, scheduler.activeTaskCount(plugin));
  }

  @Test
  @SuppressWarnings("unchecked")
  void cancelTasksCancelsRegionAndEntityTasksInAdditionToGlobalAndAsync() {
    var regionHandle = mock(io.papermc.paper.threadedregions.scheduler.ScheduledTask.class);
    var entityHandle = mock(io.papermc.paper.threadedregions.scheduler.ScheduledTask.class);
    World world = mock(World.class);
    Entity entity = mock(Entity.class);
    EntityScheduler entityScheduler = mock(EntityScheduler.class);
    when(entity.getScheduler()).thenReturn(entityScheduler);

    when(regionScheduler.runAtFixedRate(
            eq(plugin), eq(world), anyInt(), anyInt(), any(), anyLong(), anyLong()))
        .thenReturn(regionHandle);
    when(entityScheduler.runAtFixedRate(eq(plugin), any(), any(), anyLong(), anyLong()))
        .thenReturn(entityHandle);

    ScheduledTask regionTask =
        scheduler.runRegionRepeating(plugin, world, 10, -4, () -> {}, 1L, 20L);
    ScheduledTask entityTask =
        scheduler.runEntityRepeating(plugin, entity, () -> {}, () -> {}, 1L, 10L);
    assertEquals(2, scheduler.activeTaskCount(plugin));

    scheduler.cancelTasks(plugin);

    assertEquals(0, scheduler.activeTaskCount(plugin));
    assertTrue(regionTask.isCancelled());
    assertTrue(entityTask.isCancelled());
    verify(regionHandle).cancel();
    verify(entityHandle).cancel();
    verify(globalScheduler).cancelTasks(plugin);
    verify(asyncScheduler).cancelTasks(plugin);
  }

  @Test
  @SuppressWarnings("unchecked")
  void invokesRetiredImmediatelyWhenEntitySchedulerReturnsNull() {
    Entity entity = mock(Entity.class);
    EntityScheduler entityScheduler = mock(EntityScheduler.class);
    when(entity.getScheduler()).thenReturn(entityScheduler);
    when(entityScheduler.run(eq(plugin), any(), any())).thenReturn(null);

    AtomicBoolean ran = new AtomicBoolean();
    AtomicBoolean retired = new AtomicBoolean();
    ScheduledTask handle =
        scheduler.runEntity(plugin, entity, () -> ran.set(true), () -> retired.set(true));

    assertFalse(ran.get());
    assertTrue(retired.get());
    assertTrue(handle.isCancelled());
    assertEquals(0, scheduler.activeTaskCount(plugin));
  }

  @Test
  void validatesDelayAndPeriodArguments() {
    World world = mock(World.class);
    Location location = new Location(world, 0, 64, 0);
    Entity entity = mock(Entity.class);

    assertThrows(
        IllegalArgumentException.class, () -> scheduler.runGlobalDelayed(plugin, () -> {}, 0));
    assertThrows(
        IllegalArgumentException.class, () -> scheduler.runGlobalRepeating(plugin, () -> {}, 1, 0));
    assertThrows(
        IllegalArgumentException.class,
        () -> scheduler.runAsyncDelayed(plugin, () -> {}, -1, TimeUnit.SECONDS));
    assertThrows(
        IllegalArgumentException.class,
        () -> scheduler.runAsyncRepeating(plugin, () -> {}, 0, 0, TimeUnit.SECONDS));
    assertThrows(
        IllegalArgumentException.class,
        () -> scheduler.runRegionDelayed(plugin, location, () -> {}, 0));
    assertThrows(
        IllegalArgumentException.class,
        () -> scheduler.runEntityDelayed(plugin, entity, () -> {}, null, 0));
  }

  @Test
  void delegatesRegionOwnershipChecks() {
    World world = mock(World.class);
    Location location = new Location(world, 16, 64, 32);
    Entity entity = mock(Entity.class);

    when(server.isPrimaryThread()).thenReturn(true);
    when(server.isOwnedByCurrentRegion(location)).thenReturn(true);
    when(server.isOwnedByCurrentRegion(world, 1, 2)).thenReturn(true);
    when(server.isOwnedByCurrentRegion(entity)).thenReturn(false);

    assertTrue(scheduler.isGlobalTickThread());
    assertTrue(scheduler.isOwnedByCurrentRegion(location));
    assertTrue(scheduler.isOwnedByCurrentRegion(world, 1, 2));
    assertFalse(scheduler.isOwnedByCurrentRegion(entity));
  }
}
