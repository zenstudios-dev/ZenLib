package com.zenstudios.zenlib.api;

import java.util.concurrent.TimeUnit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.plugin.Plugin;

/**
 * Region-aware scheduling abstraction for Paper, Purpur, and Folia.
 *
 * <p><strong>Threading contracts:</strong>
 *
 * <ul>
 *   <li>Use {@link #runGlobal} for global server state (console commands, global registries, world
 *       management).
 *   <li>Use {@link #runRegion} for block, chunk, and world-coordinate operations owned by a
 *       specific region.
 *   <li>Use {@link #runEntity} for entity/player state mutations; the optional {@code retired}
 *       callback runs if the entity is removed before execution.
 *   <li>Use {@link #runAsync} for non-blocking off-thread work and I/O; never touch Bukkit/Paper
 *       world or entity state directly from async tasks.
 * </ul>
 *
 * <p><strong>Lifecycle &amp; Ownership:</strong> All tasks are tracked per owning {@link Plugin}.
 * Calling {@link #cancelTasks(Plugin)} cancels every active task owned by that plugin—including
 * global, asynchronous, region, and entity tasks—and releases internal references to the plugin.
 *
 * <p><strong>Thread safety:</strong> All methods are thread-safe and may be invoked from any
 * server, region, or asynchronous thread.
 */
public interface ZenScheduler {

  /** Executes a task on the global region scheduler on the next global tick. */
  ScheduledTask runGlobal(Plugin owner, Runnable task);

  /**
   * Executes a task on the global region scheduler after {@code delayTicks} ticks.
   *
   * @throws IllegalArgumentException if {@code delayTicks < 1}
   */
  ScheduledTask runGlobalDelayed(Plugin owner, Runnable task, long delayTicks);

  /**
   * Executes a repeating task on the global region scheduler.
   *
   * @throws IllegalArgumentException if {@code initialDelayTicks < 1} or {@code periodTicks < 1}
   */
  ScheduledTask runGlobalRepeating(
      Plugin owner, Runnable task, long initialDelayTicks, long periodTicks);

  /** Executes a task asynchronously off server and region threads. */
  ScheduledTask runAsync(Plugin owner, Runnable task);

  /**
   * Executes a task asynchronously after the requested delay.
   *
   * @throws IllegalArgumentException if {@code delay < 0}
   */
  ScheduledTask runAsyncDelayed(Plugin owner, Runnable task, long delay, TimeUnit unit);

  /**
   * Executes a repeating task asynchronously at a fixed rate.
   *
   * @throws IllegalArgumentException if {@code initialDelay < 0} or {@code period <= 0}
   */
  ScheduledTask runAsyncRepeating(
      Plugin owner, Runnable task, long initialDelay, long period, TimeUnit unit);

  /** Executes a task on the region thread owning {@code location}. */
  ScheduledTask runRegion(Plugin owner, Location location, Runnable task);

  /** Executes a task on the region thread owning the chunk ({@code chunkX}, {@code chunkZ}). */
  ScheduledTask runRegion(Plugin owner, World world, int chunkX, int chunkZ, Runnable task);

  /**
   * Executes a task on the region thread owning {@code location} after {@code delayTicks} ticks.
   *
   * @throws IllegalArgumentException if {@code delayTicks < 1}
   */
  ScheduledTask runRegionDelayed(Plugin owner, Location location, Runnable task, long delayTicks);

  /**
   * Executes a task on the region thread owning ({@code chunkX}, {@code chunkZ}) after {@code
   * delayTicks} ticks.
   *
   * @throws IllegalArgumentException if {@code delayTicks < 1}
   */
  ScheduledTask runRegionDelayed(
      Plugin owner, World world, int chunkX, int chunkZ, Runnable task, long delayTicks);

  /**
   * Executes a repeating task on the region thread owning {@code location}.
   *
   * @throws IllegalArgumentException if {@code initialDelayTicks < 1} or {@code periodTicks < 1}
   */
  ScheduledTask runRegionRepeating(
      Plugin owner, Location location, Runnable task, long initialDelayTicks, long periodTicks);

  /**
   * Executes a repeating task on the region thread owning ({@code chunkX}, {@code chunkZ}).
   *
   * @throws IllegalArgumentException if {@code initialDelayTicks < 1} or {@code periodTicks < 1}
   */
  ScheduledTask runRegionRepeating(
      Plugin owner,
      World world,
      int chunkX,
      int chunkZ,
      Runnable task,
      long initialDelayTicks,
      long periodTicks);

  /**
   * Executes a task on the scheduler owning {@code entity}, invoking {@code retired} (if non-null)
   * if the entity is removed or invalid before execution.
   */
  ScheduledTask runEntity(Plugin owner, Entity entity, Runnable task, Runnable retired);

  /**
   * Executes a task on the scheduler owning {@code entity} after {@code delayTicks} ticks.
   *
   * @throws IllegalArgumentException if {@code delayTicks < 1}
   */
  ScheduledTask runEntityDelayed(
      Plugin owner, Entity entity, Runnable task, Runnable retired, long delayTicks);

  /**
   * Executes a repeating task on the scheduler owning {@code entity}.
   *
   * @throws IllegalArgumentException if {@code initialDelayTicks < 1} or {@code periodTicks < 1}
   */
  ScheduledTask runEntityRepeating(
      Plugin owner,
      Entity entity,
      Runnable task,
      Runnable retired,
      long initialDelayTicks,
      long periodTicks);

  /** Returns whether the current thread is the global tick thread. */
  boolean isGlobalTickThread();

  /** Returns whether the current thread owns the region containing {@code location}. */
  boolean isOwnedByCurrentRegion(Location location);

  /**
   * Returns whether the current thread owns the region containing ({@code chunkX}, {@code chunkZ}).
   */
  boolean isOwnedByCurrentRegion(World world, int chunkX, int chunkZ);

  /** Returns whether the current thread owns the region currently ticking {@code entity}. */
  boolean isOwnedByCurrentRegion(Entity entity);

  /** Returns the scheduling capabilities supported by the active server platform. */
  SchedulerCapabilities capabilities();

  /**
   * Cancels all tracked tasks (global, async, region, and entity) owned by {@code owner} and
   * releases tracking references to that plugin.
   */
  void cancelTasks(Plugin owner);

  /** Returns the number of currently tracked active tasks owned by {@code owner}. */
  int activeTaskCount(Plugin owner);
}
