package com.zenstudios.zenlib.api;

import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Immutable Semantic Versioning value used for ZenLib API compatibility checks.
 *
 * @param major major version number (incompatible API changes)
 * @param minor minor version number (backward-compatible additions)
 * @param patch patch version number (backward-compatible bug fixes)
 * @param preRelease optional pre-release identifier (empty string for stable releases)
 */
public record ZenVersion(int major, int minor, int patch, String preRelease)
    implements Comparable<ZenVersion> {

  private static final Pattern SEMVER_PATTERN =
      Pattern.compile("^(\\d+)\\.(\\d+)\\.(\\d+)(?:-([0-9A-Za-z.-]+))?(?:\\+([0-9A-Za-z.-]+))?$");

  public ZenVersion {
    if (major < 0 || minor < 0 || patch < 0) {
      throw new IllegalArgumentException("Version numbers must be non-negative");
    }
    preRelease = preRelease == null ? "" : preRelease;
  }

  /**
   * Parses a semantic version string such as {@code 0.1.0}, {@code 0.1.0-SNAPSHOT}, or {@code
   * 1.2.3+mc1.21}.
   *
   * @param raw version text
   * @return parsed version
   * @throws IllegalArgumentException if {@code raw} is not a valid semantic version
   */
  public static ZenVersion parse(String raw) {
    Objects.requireNonNull(raw, "raw");
    String normalized = raw.startsWith("v") ? raw.substring(1) : raw;
    Matcher matcher = SEMVER_PATTERN.matcher(normalized.trim());
    if (!matcher.matches()) {
      throw new IllegalArgumentException("Invalid semantic version: " + raw);
    }
    return new ZenVersion(
        Integer.parseInt(matcher.group(1)),
        Integer.parseInt(matcher.group(2)),
        Integer.parseInt(matcher.group(3)),
        matcher.group(4) == null ? "" : matcher.group(4));
  }

  /**
   * Returns whether this version satisfies a plugin's minimum required API version.
   *
   * <p>Major versions must match. During {@code 0.x.y} development, minor versions must also match
   * because minor increments may introduce breaking API adjustments.
   *
   * @param minimumRequired minimum API version required by the caller
   * @return {@code true} if this version is compatible with {@code minimumRequired}
   */
  public boolean isCompatibleWith(ZenVersion minimumRequired) {
    Objects.requireNonNull(minimumRequired, "minimumRequired");
    if (this.major != minimumRequired.major) {
      return false;
    }
    if (this.major == 0 && this.minor != minimumRequired.minor) {
      return false;
    }
    return compareCore(this, minimumRequired) >= 0;
  }

  private static int compareCore(ZenVersion left, ZenVersion right) {
    int cmp = Integer.compare(left.major, right.major);
    if (cmp != 0) {
      return cmp;
    }
    cmp = Integer.compare(left.minor, right.minor);
    if (cmp != 0) {
      return cmp;
    }
    return Integer.compare(left.patch, right.patch);
  }

  @Override
  public int compareTo(ZenVersion other) {
    int core = compareCore(this, other);
    if (core != 0) {
      return core;
    }
    if (this.preRelease.isEmpty() && other.preRelease.isEmpty()) {
      return 0;
    }
    if (this.preRelease.isEmpty()) {
      return 1;
    }
    if (other.preRelease.isEmpty()) {
      return -1;
    }
    return this.preRelease.compareTo(other.preRelease);
  }

  @Override
  public String toString() {
    return preRelease.isEmpty()
        ? major + "." + minor + "." + patch
        : major + "." + minor + "." + patch + "-" + preRelease;
  }
}
