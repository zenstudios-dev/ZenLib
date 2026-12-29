package com.zenstudios.zenlib.api;

import java.util.Objects;
import java.util.Set;

/**
 * Immutable snapshot describing the detected server platform, Minecraft version, Java runtime, and
 * available runtime capabilities.
 */
public record PlatformInfo(
    PlatformType type,
    String minecraftVersion,
    String serverName,
    String serverVersion,
    int javaFeatureVersion,
    Set<PlatformCapability> capabilities) {

  public PlatformInfo {
    Objects.requireNonNull(type, "type");
    Objects.requireNonNull(minecraftVersion, "minecraftVersion");
    Objects.requireNonNull(serverName, "serverName");
    Objects.requireNonNull(serverVersion, "serverVersion");
    Objects.requireNonNull(capabilities, "capabilities");
    capabilities = Set.copyOf(capabilities);
  }

  /**
   * Checks whether the detected server runtime supports the given capability.
   *
   * @param capability capability to test
   * @return {@code true} if available
   */
  public boolean hasCapability(PlatformCapability capability) {
    Objects.requireNonNull(capability, "capability");
    return capabilities.contains(capability);
  }
}
