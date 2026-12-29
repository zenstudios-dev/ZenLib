package com.zenstudios.zenlib.internal;

import com.zenstudios.zenlib.api.config.ConfigNode;
import com.zenstudios.zenlib.api.config.MutableConfigNode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.bukkit.configuration.ConfigurationSection;

/**
 * Read-only and mutable {@link ConfigNode} adapter backed by Bukkit's {@link ConfigurationSection}.
 */
final class YamlConfigNode implements MutableConfigNode {

  private final ConfigurationSection section;

  YamlConfigNode(ConfigurationSection section) {
    this.section = Objects.requireNonNull(section, "section");
  }

  @Override
  public boolean contains(String path) {
    Objects.requireNonNull(path, "path");
    return section.contains(path);
  }

  @Override
  public Set<String> keys() {
    return Collections.unmodifiableSet(new LinkedHashSet<>(section.getKeys(false)));
  }

  @Override
  public Optional<Object> raw(String path) {
    Objects.requireNonNull(path, "path");
    return Optional.ofNullable(section.get(path));
  }

  @Override
  public String getString(String path, String defaultValue) {
    return findString(path).orElse(defaultValue);
  }

  @Override
  public Optional<String> findString(String path) {
    Objects.requireNonNull(path, "path");
    Object value = section.get(path);
    return value instanceof String s ? Optional.of(s) : Optional.empty();
  }

  @Override
  public int getInt(String path, int defaultValue) {
    return findInt(path).orElse(defaultValue);
  }

  @Override
  public Optional<Integer> findInt(String path) {
    Objects.requireNonNull(path, "path");
    Object value = section.get(path);
    if (value instanceof Number number) {
      double d = number.doubleValue();
      if (Double.isFinite(d)
          && d == Math.rint(d)
          && d >= Integer.MIN_VALUE
          && d <= Integer.MAX_VALUE) {
        return Optional.of(number.intValue());
      }
    }
    return Optional.empty();
  }

  @Override
  public long getLong(String path, long defaultValue) {
    return findLong(path).orElse(defaultValue);
  }

  @Override
  public Optional<Long> findLong(String path) {
    Objects.requireNonNull(path, "path");
    Object value = section.get(path);
    if (value instanceof Byte
        || value instanceof Short
        || value instanceof Integer
        || value instanceof Long) {
      return Optional.of(((Number) value).longValue());
    }
    if (value instanceof Number number) {
      double d = number.doubleValue();
      if (Double.isFinite(d) && d == Math.rint(d)) {
        return Optional.of(number.longValue());
      }
    }
    return Optional.empty();
  }

  @Override
  public double getDouble(String path, double defaultValue) {
    return findDouble(path).orElse(defaultValue);
  }

  @Override
  public Optional<Double> findDouble(String path) {
    Objects.requireNonNull(path, "path");
    Object value = section.get(path);
    if (value instanceof Number number) {
      double d = number.doubleValue();
      if (Double.isFinite(d)) {
        return Optional.of(d);
      }
    }
    return Optional.empty();
  }

  @Override
  public boolean getBoolean(String path, boolean defaultValue) {
    return findBoolean(path).orElse(defaultValue);
  }

  @Override
  public Optional<Boolean> findBoolean(String path) {
    Objects.requireNonNull(path, "path");
    Object value = section.get(path);
    return value instanceof Boolean b ? Optional.of(b) : Optional.empty();
  }

  @Override
  public List<String> getStringList(String path) {
    Objects.requireNonNull(path, "path");
    Object value = section.get(path);
    if (!(value instanceof List<?> rawList)) {
      return List.of();
    }
    List<String> result = new ArrayList<>(rawList.size());
    for (Object item : rawList) {
      if (item instanceof String s) {
        result.add(s);
      }
    }
    return List.copyOf(result);
  }

  @Override
  public Optional<ConfigNode> findSection(String path) {
    Objects.requireNonNull(path, "path");
    ConfigurationSection child = section.getConfigurationSection(path);
    return child == null ? Optional.empty() : Optional.of(new YamlConfigNode(child));
  }

  @Override
  public void set(String path, Object value) {
    Objects.requireNonNull(path, "path");
    section.set(path, value);
  }

  @Override
  public void setIfAbsent(String path, Object value) {
    Objects.requireNonNull(path, "path");
    if (!section.contains(path)) {
      section.set(path, value);
    }
  }

  @Override
  public boolean rename(String fromPath, String toPath) {
    Objects.requireNonNull(fromPath, "fromPath");
    Objects.requireNonNull(toPath, "toPath");
    if (!section.contains(fromPath)) {
      return false;
    }
    if (!section.contains(toPath)) {
      section.set(toPath, section.get(fromPath));
    }
    section.set(fromPath, null);
    return true;
  }

  @Override
  public void remove(String path) {
    Objects.requireNonNull(path, "path");
    section.set(path, null);
  }
}
