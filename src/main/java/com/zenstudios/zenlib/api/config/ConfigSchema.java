package com.zenstudios.zenlib.api.config;

import com.zenstudios.zenlib.api.ExperimentalApi;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Immutable definition of a versioned YAML configuration schema, its forward migrations, and its
 * typed {@link ConfigMapper}.
 *
 * @param <T> immutable configuration model type
 */
@ExperimentalApi
public final class ConfigSchema<T> {

  public static final String DEFAULT_VERSION_KEY = "config-version";

  private final int currentVersion;
  private final String versionKey;
  private final List<ConfigMigration> migrations;
  private final ConfigMapper<T> mapper;

  private ConfigSchema(
      int currentVersion,
      String versionKey,
      List<ConfigMigration> migrations,
      ConfigMapper<T> mapper) {
    if (currentVersion < 1) {
      throw new IllegalArgumentException("currentVersion must be >= 1");
    }
    if (versionKey == null || versionKey.isBlank()) {
      throw new IllegalArgumentException("versionKey must not be blank");
    }
    this.currentVersion = currentVersion;
    this.versionKey = versionKey;
    this.migrations = List.copyOf(migrations);
    this.mapper = Objects.requireNonNull(mapper, "mapper");
  }

  public static <T> Builder<T> builder(int currentVersion, ConfigMapper<T> mapper) {
    return new Builder<>(currentVersion, mapper);
  }

  public int currentVersion() {
    return currentVersion;
  }

  public String versionKey() {
    return versionKey;
  }

  public List<ConfigMigration> migrations() {
    return migrations;
  }

  public ConfigMapper<T> mapper() {
    return mapper;
  }

  public static final class Builder<T> {
    private final int currentVersion;
    private final ConfigMapper<T> mapper;
    private String versionKey = DEFAULT_VERSION_KEY;
    private final List<ConfigMigration> migrations = new ArrayList<>();

    private Builder(int currentVersion, ConfigMapper<T> mapper) {
      this.currentVersion = currentVersion;
      this.mapper = Objects.requireNonNull(mapper, "mapper");
    }

    public Builder<T> versionKey(String versionKey) {
      this.versionKey = Objects.requireNonNull(versionKey, "versionKey");
      return this;
    }

    public Builder<T> addMigration(ConfigMigration migration) {
      Objects.requireNonNull(migration, "migration");
      if (migration.fromVersion() < 1 || migration.toVersion() <= migration.fromVersion()) {
        throw new IllegalArgumentException(
            "Invalid migration range: " + migration.fromVersion() + " -> " + migration.toVersion());
      }
      migrations.add(migration);
      return this;
    }

    public ConfigSchema<T> build() {
      return new ConfigSchema<>(currentVersion, versionKey, migrations, mapper);
    }
  }
}
