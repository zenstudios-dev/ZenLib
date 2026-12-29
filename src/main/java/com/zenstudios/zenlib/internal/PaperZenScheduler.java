package com.zenstudios.zenlib.internal;

import com.zenstudios.zenlib.api.ScheduledTask;
import com.zenstudios.zenlib.api.SchedulerCapabilities;
import com.zenstudios.zenlib.api.ZenScheduler;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import org.bukkit.Location;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.plugin.Plugin;

/**
 * Paper-native implementation of {@link ZenScheduler} delegating directly to Paper's global,
 * region, entity, and async schedulers with per-plugin lifecycle tracking.
 *
 * <p>Paper's region and entity schedulers do not provide a bulk {@code cancelTasks(Plugin)} API, so
 * this implementation tracks active tasks per owning plugin and automatically removes completed or
 * cancelled handles to prevent memory or classloader leaks.
 */
public final class PaperZenScheduler implements ZenScheduler {

  private final Server server;
  private final SchedulerCapabilities capabilities;
  private final MethodHandle globalTickThreadHandle;
  private final ConcurrentHashMap<Plugin, Set<TrackedTask>> tasksByOwner =
      new ConcurrentHashMap<>();

  public PaperZenScheduler(Server server, SchedulerCapabilities capabilities) {
    this.server = Objects.requireNonNull(server, "server");
    this.capabilities = Objects.requireNonNull(capabilities, "capabilities");
    this.globalTickThreadHandle = resolveGlobalTickThreadHandle(server);
  }

  private static MethodHandle resolveGlobalTickThreadHandle(Server server) {
    try {
      return MethodHandles.publicLookup()
          .findVirtual(
              server.getClass(), "isGlobalTickThread", MethodType.methodType(boolean.class));
    } catch (NoSuchMethodException | IllegalAccessException ignored) {
      return null;
    }
  }

  @Override
  public ScheduledTask runGlobal(Plugin owner, Runnable task) {
    Objects.requireNonNull(owner, "owner");
    Objects.requireNonNull(task, "task");
    TrackedTask tracked = register(owner);
    var handle =
        server.getGlobalRegionScheduler().run(owner, ignored -> executeOneShot(tracked, task));
    return tracked.bind(handle);
  }

  @Override
  public ScheduledTask runGlobalDelayed(Plugin owner, Runnable task, long delayTicks) {
    Objects.requireNonNull(owner, "owner");
    Objects.requireNonNull(task, "task");
    requirePositiveTicks("delayTicks", delayTicks);
    TrackedTask tracked = register(owner);
    var handle =
        server
            .getGlobalRegionScheduler()
            .runDelayed(owner, ignored -> executeOneShot(tracked, task), delayTicks);
    return tracked.bind(handle);
  }

  @Override
  public ScheduledTask runGlobalRepeating(
      Plugin owner, Runnable task, long initialDelayTicks, long periodTicks) {
    Objects.requireNonNull(owner, "owner");
    Objects.requireNonNull(task, "task");
    requirePositiveTicks("initialDelayTicks", initialDelayTicks);
    requirePositiveTicks("periodTicks", periodTicks);
    TrackedTask tracked = register(owner);
    var handle =
        server
            .getGlobalRegionScheduler()
            .runAtFixedRate(
                owner, ignored -> executeRepeating(tracked, task), initialDelayTicks, periodTicks);
    return tracked.bind(handle);
  }

  @Override
  public ScheduledTask runAsync(Plugin owner, Runnable task) {
    Objects.requireNonNull(owner, "owner");
    Objects.requireNonNull(task, "task");
    TrackedTask tracked = register(owner);
    var handle = server.getAsyncScheduler().runNow(owner, ignored -> executeOneShot(tracked, task));
    return tracked.bind(handle);
  }

  @Override
  public ScheduledTask runAsyncDelayed(Plugin owner, Runnable task, long delay, TimeUnit unit) {
    Objects.requireNonNull(owner, "owner");
    Objects.requireNonNull(task, "task");
    Objects.requireNonNull(unit, "unit");
    requireNonNegative("delay", delay);
    TrackedTask tracked = register(owner);
    var handle =
        server
            .getAsyncScheduler()
            .runDelayed(owner, ignored -> executeOneShot(tracked, task), delay, unit);
    return tracked.bind(handle);
  }

  @Override
  public ScheduledTask runAsyncRepeating(
      Plugin owner, Runnable task, long initialDelay, long period, TimeUnit unit) {
    Objects.requireNonNull(owner, "owner");
    Objects.requireNonNull(task, "task");
    Objects.requireNonNull(unit, "unit");
    requireNonNegative("initialDelay", initialDelay);
    requirePositive("period", period);
    TrackedTask tracked = register(owner);
    var handle =
        server
            .getAsyncScheduler()
            .runAtFixedRate(
                owner, ignored -> executeRepeating(tracked, task), initialDelay, period, unit);
    return tracked.bind(handle);
  }

  @Override
  public ScheduledTask runRegion(Plugin owner, Location location, Runnable task) {
    Objects.requireNonNull(owner, "owner");
    Objects.requireNonNull(location, "location");
    Objects.requireNonNull(task, "task");
    TrackedTask tracked = register(owner);
    var handle =
        server.getRegionScheduler().run(owner, location, ignored -> executeOneShot(tracked, task));
    return tracked.bind(handle);
  }

  @Override
  public ScheduledTask runRegion(Plugin owner, World world, int chunkX, int chunkZ, Runnable task) {
    Objects.requireNonNull(owner, "owner");
    Objects.requireNonNull(world, "world");
    Objects.requireNonNull(task, "task");
    TrackedTask tracked = register(owner);
    var handle =
        server
            .getRegionScheduler()
            .run(owner, world, chunkX, chunkZ, ignored -> executeOneShot(tracked, task));
    return tracked.bind(handle);
  }

  @Override
  public ScheduledTask runRegionDelayed(
      Plugin owner, Location location, Runnable task, long delayTicks) {
    Objects.requireNonNull(owner, "owner");
    Objects.requireNonNull(location, "location");
    Objects.requireNonNull(task, "task");
    requirePositiveTicks("delayTicks", delayTicks);
    TrackedTask tracked = register(owner);
    var handle =
        server
            .getRegionScheduler()
            .runDelayed(owner, location, ignored -> executeOneShot(tracked, task), delayTicks);
    return tracked.bind(handle);
  }

  @Override
  public ScheduledTask runRegionDelayed(
      Plugin owner, World world, int chunkX, int chunkZ, Runnable task, long delayTicks) {
    Objects.requireNonNull(owner, "owner");
    Objects.requireNonNull(world, "world");
    Objects.requireNonNull(task, "task");
    requirePositiveTicks("delayTicks", delayTicks);
    TrackedTask tracked = register(owner);
    var handle =
        server
            .getRegionScheduler()
            .runDelayed(
                owner, world, chunkX, chunkZ, ignored -> executeOneShot(tracked, task), delayTicks);
    return tracked.bind(handle);
  }

  @Override
  public ScheduledTask runRegionRepeating(
      Plugin owner, Location location, Runnable task, long initialDelayTicks, long periodTicks) {
    Objects.requireNonNull(owner, "owner");
    Objects.requireNonNull(location, "location");
    Objects.requireNonNull(task, "task");
    requirePositiveTicks("initialDelayTicks", initialDelayTicks);
    requirePositiveTicks("periodTicks", periodTicks);
    TrackedTask tracked = register(owner);
    var handle =
        server
            .getRegionScheduler()
            .runAtFixedRate(
                owner,
                location,
                ignored -> executeRepeating(tracked, task),
                initialDelayTicks,
                periodTicks);
    return tracked.bind(handle);
  }

  @Override
  public ScheduledTask runRegionRepeating(
      Plugin owner,
      World world,
      int chunkX,
      int chunkZ,
      Runnable task,
      long initialDelayTicks,
      long periodTicks) {
    Objects.requireNonNull(owner, "owner");
    Objects.requireNonNull(world, "world");
    Objects.requireNonNull(task, "task");
    requirePositiveTicks("initialDelayTicks", initialDelayTicks);
    requirePositiveTicks("periodTicks", periodTicks);
    TrackedTask tracked = register(owner);
    var handle =
        server
            .getRegionScheduler()
            .runAtFixedRate(
                owner,
                world,
                chunkX,
                chunkZ,
                ignored -> executeRepeating(tracked, task),
                initialDelayTicks,
                periodTicks);
    return tracked.bind(handle);
  }

  @Override
  public ScheduledTask runEntity(Plugin owner, Entity entity, Runnable task, Runnable retired) {
    Objects.requireNonNull(owner, "owner");
    Objects.requireNonNull(entity, "entity");
    Objects.requireNonNull(task, "task");
    Runnable onRetired = retired != null ? retired : () -> {};
    TrackedTask tracked = register(owner);
    var handle =
        entity
            .getScheduler()
            .run(
                owner,
                ignored -> executeOneShot(tracked, task),
                () -> executeRetired(tracked, onRetired));
    return bindEntityHandle(tracked, handle, onRetired);
  }

  @Override
  public ScheduledTask runEntityDelayed(
      Plugin owner, Entity entity, Runnable task, Runnable retired, long delayTicks) {
    Objects.requireNonNull(owner, "owner");
    Objects.requireNonNull(entity, "entity");
    Objects.requireNonNull(task, "task");
    requirePositiveTicks("delayTicks", delayTicks);
    Runnable onRetired = retired != null ? retired : () -> {};
    TrackedTask tracked = register(owner);
    var handle =
        entity
            .getScheduler()
            .runDelayed(
                owner,
                ignored -> executeOneShot(tracked, task),
                () -> executeRetired(tracked, onRetired),
                delayTicks);
    return bindEntityHandle(tracked, handle, onRetired);
  }

  @Override
  public ScheduledTask runEntityRepeating(
      Plugin owner,
      Entity entity,
      Runnable task,
      Runnable retired,
      long initialDelayTicks,
      long periodTicks) {
    Objects.requireNonNull(owner, "owner");
    Objects.requireNonNull(entity, "entity");
    Objects.requireNonNull(task, "task");
    requirePositiveTicks("initialDelayTicks", initialDelayTicks);
    requirePositiveTicks("periodTicks", periodTicks);
    Runnable onRetired = retired != null ? retired : () -> {};
    TrackedTask tracked = register(owner);
    var handle =
        entity
            .getScheduler()
            .runAtFixedRate(
                owner,
                ignored -> executeRepeating(tracked, task),
                () -> executeRetired(tracked, onRetired),
                initialDelayTicks,
                periodTicks);
    return bindEntityHandle(tracked, handle, onRetired);
  }

  @Override
  public boolean isGlobalTickThread() {
    if (globalTickThreadHandle != null) {
      try {
        return (boolean) globalTickThreadHandle.invoke(server);
      } catch (Throwable ignored) {
        // Fall through to primary-thread check on non-Folia runtimes.
      }
    }
    return server.isPrimaryThread();
  }

  @Override
  public boolean isOwnedByCurrentRegion(Location location) {
    Objects.requireNonNull(location, "location");
    return server.isOwnedByCurrentRegion(location);
  }

  @Override
  public boolean isOwnedByCurrentRegion(World world, int chunkX, int chunkZ) {
    Objects.requireNonNull(world, "world");
    return server.isOwnedByCurrentRegion(world, chunkX, chunkZ);
  }

  @Override
  public boolean isOwnedByCurrentRegion(Entity entity) {
    Objects.requireNonNull(entity, "entity");
    return server.isOwnedByCurrentRegion(entity);
  }

  @Override
  public SchedulerCapabilities capabilities() {
    return capabilities;
  }

  @Override
  public void cancelTasks(Plugin owner) {
    Objects.requireNonNull(owner, "owner");
    Set<TrackedTask> tracked = tasksByOwner.remove(owner);
    if (tracked != null) {
      for (TrackedTask task : tracked) {
        task.cancel();
      }
      tracked.clear();
    }
    server.getGlobalRegionScheduler().cancelTasks(owner);
    server.getAsyncScheduler().cancelTasks(owner);
  }

  @Override
  public int activeTaskCount(Plugin owner) {
    Objects.requireNonNull(owner, "owner");
    Set<TrackedTask> tracked = tasksByOwner.get(owner);
    return tracked == null ? 0 : tracked.size();
  }

  /** Cancels every tracked task across all plugins during ZenLib shutdown. */
  public void shutdownAll() {
    for (Plugin owner : Set.copyOf(tasksByOwner.keySet())) {
      cancelTasks(owner);
    }
    tasksByOwner.clear();
  }

  private TrackedTask register(Plugin owner) {
    TrackedTask tracked = new TrackedTask(owner, this::untrack);
    tasksByOwner.computeIfAbsent(owner, ignored -> ConcurrentHashMap.newKeySet()).add(tracked);
    return tracked;
  }

  private void untrack(Plugin owner, TrackedTask task) {
    tasksByOwner.computeIfPresent(
        owner,
        (key, set) -> {
          set.remove(task);
          return set.isEmpty() ? null : set;
        });
  }

  private void executeOneShot(TrackedTask tracked, Runnable task) {
    try {
      if (!tracked.isCancelled()) {
        task.run();
      }
    } finally {
      tracked.markFinished();
    }
  }

  private void executeRepeating(TrackedTask tracked, Runnable task) {
    if (tracked.isCancelled()) {
      tracked.markFinished();
      return;
    }
    task.run();
  }

  private void executeRetired(TrackedTask tracked, Runnable retired) {
    try {
      if (!tracked.isCancelled()) {
        retired.run();
      }
    } finally {
      tracked.markFinished();
    }
  }

  private ScheduledTask bindEntityHandle(
      TrackedTask tracked,
      io.papermc.paper.threadedregions.scheduler.ScheduledTask handle,
      Runnable onRetired) {
    if (handle == null) {
      tracked.cancel();
      onRetired.run();
      return tracked;
    }
    return tracked.bind(handle);
  }

  private static void requirePositiveTicks(String name, long ticks) {
    if (ticks < 1L) {
      throw new IllegalArgumentException(name + " must be >= 1 (got " + ticks + ")");
    }
  }

  private static void requireNonNegative(String name, long value) {
    if (value < 0L) {
      throw new IllegalArgumentException(name + " must be >= 0 (got " + value + ")");
    }
  }

  private static void requirePositive(String name, long value) {
    if (value <= 0L) {
      throw new IllegalArgumentException(name + " must be > 0 (got " + value + ")");
    }
  }

  @FunctionalInterface
  private interface Untracker {
    void untrack(Plugin owner, TrackedTask task);
  }

  private static final class TrackedTask implements ScheduledTask {
    private final Plugin owner;
    private final Untracker untracker;
    private final AtomicBoolean cancelled = new AtomicBoolean(false);
    private final AtomicReference<io.papermc.paper.threadedregions.scheduler.ScheduledTask>
        delegate = new AtomicReference<>();

    private TrackedTask(Plugin owner, Untracker untracker) {
      this.owner = owner;
      this.untracker = untracker;
    }

    private ScheduledTask bind(io.papermc.paper.threadedregions.scheduler.ScheduledTask handle) {
      delegate.set(handle);
      if (cancelled.get()) {
        handle.cancel();
      }
      return this;
    }

    private void markFinished() {
      untracker.untrack(owner, this);
    }

    @Override
    public void cancel() {
      if (cancelled.compareAndSet(false, true)) {
        var handle = delegate.get();
        if (handle != null) {
          handle.cancel();
        }
        untracker.untrack(owner, this);
      }
    }

    @Override
    public boolean isCancelled() {
      if (cancelled.get()) {
        return true;
      }
      var handle = delegate.get();
      return handle != null && handle.isCancelled();
    }
  }
}
