package com.zenstudios.zenlib.internal;

import com.zenstudios.zenlib.api.PlatformCapability;
import com.zenstudios.zenlib.api.PlatformInfo;
import com.zenstudios.zenlib.api.PlatformType;
import com.zenstudios.zenlib.api.SchedulerCapabilities;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Objects;
import org.bukkit.Server;

/**
 * Detects server platform identity and runtime capabilities without referencing server internals.
 */
public final class PaperPlatformDetector {

  private static final String FOLIA_MARKER_CLASS =
      "io.papermc.paper.threadedregions.RegionizedServer";
  private static final String LIFECYCLE_EVENTS_CLASS =
      "io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents";

  private PaperPlatformDetector() {}

  /** Detects the active runtime platform from the running Paper {@link Server}. */
  public static PlatformInfo detect(Server server) {
    Objects.requireNonNull(server, "server");
    boolean foliaRuntime = classPresent(FOLIA_MARKER_CLASS);
    boolean lifecycleEvents = classPresent(LIFECYCLE_EVENTS_CLASS);
    boolean foliaSchedulers = hasRegionScheduler(server);
    return detect(
        server.getName(),
        server.getVersion(),
        server.getMinecraftVersion(),
        Runtime.version().feature(),
        foliaRuntime,
        foliaSchedulers,
        lifecycleEvents);
  }

  /** Pure detection entry point usable in unit tests without a live Minecraft server. */
  public static PlatformInfo detect(
      String serverName,
      String serverVersion,
      String minecraftVersion,
      int javaFeatureVersion,
      boolean foliaRuntime,
      boolean foliaSchedulers,
      boolean lifecycleEvents) {
    Objects.requireNonNull(serverName, "serverName");
    Objects.requireNonNull(serverVersion, "serverVersion");
    Objects.requireNonNull(minecraftVersion, "minecraftVersion");

    PlatformType type = resolveType(serverName, serverVersion, foliaRuntime);
    EnumSet<PlatformCapability> capabilities = EnumSet.noneOf(PlatformCapability.class);
    if (foliaSchedulers) {
      capabilities.add(PlatformCapability.FOLIA_SCHEDULERS);
    }
    if (type == PlatformType.FOLIA || foliaRuntime) {
      capabilities.add(PlatformCapability.REGIONIZED_MULTITHREADING);
    }
    if (lifecycleEvents) {
      capabilities.add(PlatformCapability.LIFECYCLE_EVENTS);
    }
    if (type != PlatformType.UNKNOWN) {
      capabilities.add(PlatformCapability.ASYNC_CHUNK_LOADING);
      capabilities.add(PlatformCapability.ADVENTURE_NATIVE);
    }

    return new PlatformInfo(
        type, minecraftVersion, serverName, serverVersion, javaFeatureVersion, capabilities);
  }

  /** Derives scheduling capabilities from {@link PlatformInfo}. */
  public static SchedulerCapabilities schedulerCapabilities(PlatformInfo platform) {
    Objects.requireNonNull(platform, "platform");
    boolean foliaSchedulers = platform.hasCapability(PlatformCapability.FOLIA_SCHEDULERS);
    boolean regionized = platform.hasCapability(PlatformCapability.REGIONIZED_MULTITHREADING);
    return new SchedulerCapabilities(
        foliaSchedulers, foliaSchedulers, foliaSchedulers, foliaSchedulers, regionized);
  }

  private static PlatformType resolveType(
      String serverName, String serverVersion, boolean foliaRuntime) {
    String combined = (serverName + " " + serverVersion).toLowerCase(Locale.ROOT);
    if (foliaRuntime || combined.contains("folia")) {
      return PlatformType.FOLIA;
    }
    if (combined.contains("purpur")) {
      return PlatformType.PURPUR;
    }
    if (combined.contains("paper")) {
      return PlatformType.PAPER;
    }
    return PlatformType.UNKNOWN;
  }

  private static boolean hasRegionScheduler(Server server) {
    try {
      return server.getRegionScheduler() != null;
    } catch (LinkageError | UnsupportedOperationException ignored) {
      return false;
    }
  }

  private static boolean classPresent(String className) {
    try {
      Class.forName(className, false, PaperPlatformDetector.class.getClassLoader());
      return true;
    } catch (ClassNotFoundException | LinkageError ignored) {
      return false;
    }
  }
}
