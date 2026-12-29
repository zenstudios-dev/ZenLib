package com.zenstudios.zenlib.internal;

import com.zenstudios.zenlib.api.config.ConfigMigration;
import com.zenstudios.zenlib.api.config.ConfigReloadResult;
import com.zenstudios.zenlib.api.config.ConfigSchema;
import com.zenstudios.zenlib.api.config.ConfigService;
import com.zenstudios.zenlib.api.config.ConfigValidationException;
import com.zenstudios.zenlib.api.config.ManagedConfig;
import com.zenstudios.zenlib.api.config.ValidationContext;
import com.zenstudios.zenlib.api.config.ValidationError;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;

/** YAML implementation of {@link ConfigService} with versioned migrations and atomic reloads. */
public final class YamlConfigService implements ConfigService {

  @Override
  public <T> ManagedConfig<T> load(
      Path file, Supplier<InputStream> defaultResource, ConfigSchema<T> schema) {
    Objects.requireNonNull(file, "file");
    Objects.requireNonNull(schema, "schema");

    ensureDefaultExists(file, defaultResource);
    LoadOutcome<T> outcome = loadAndValidate(file, schema);
    if (!outcome.errors.isEmpty()) {
      throw new ConfigValidationException(
          "Failed to load configuration from " + file.getFileName(), outcome.errors);
    }
    if (outcome.migrated) {
      persistMigrated(file, outcome.previousVersion, outcome.document);
    }
    return new DefaultManagedConfig<>(
        file, defaultResource, schema, outcome.value, outcome.version);
  }

  @Override
  public <T> ManagedConfig<T> load(Plugin plugin, String fileName, ConfigSchema<T> schema) {
    Objects.requireNonNull(plugin, "plugin");
    Objects.requireNonNull(fileName, "fileName");
    Objects.requireNonNull(schema, "schema");
    Path file = plugin.getDataFolder().toPath().resolve(fileName);
    return load(file, () -> plugin.getResource(fileName), schema);
  }

  private static void ensureDefaultExists(Path file, Supplier<InputStream> defaultResource) {
    if (Files.exists(file)) {
      return;
    }
    try {
      Path parent = file.getParent();
      if (parent != null) {
        Files.createDirectories(parent);
      }
      if (defaultResource != null) {
        try (InputStream stream = defaultResource.get()) {
          if (stream != null) {
            Files.copy(stream, file);
            return;
          }
        }
      }
      Files.writeString(file, "", StandardCharsets.UTF_8);
    } catch (IOException error) {
      throw new ConfigValidationException(
          "Could not create default configuration file: " + file,
          List.of(new ValidationError("", error.getMessage())),
          error);
    }
  }

  private static <T> LoadOutcome<T> loadAndValidate(Path file, ConfigSchema<T> schema) {
    YamlConfiguration document = new YamlConfiguration();
    try {
      String content = Files.readString(file, StandardCharsets.UTF_8);
      document.loadFromString(content);
    } catch (IOException error) {
      return LoadOutcome.failure(
          List.of(new ValidationError("", "Could not read file: " + error.getMessage())));
    } catch (InvalidConfigurationException error) {
      return LoadOutcome.failure(
          List.of(new ValidationError("", "Invalid YAML syntax: " + error.getMessage())));
    }

    YamlConfigNode node = new YamlConfigNode(document);
    String versionKey = schema.versionKey();
    int detectedVersion;
    if (!node.contains(versionKey)) {
      detectedVersion = 1;
    } else {
      var parsed = node.findInt(versionKey);
      if (parsed.isEmpty() || parsed.get() < 1) {
        return LoadOutcome.failure(
            List.of(
                new ValidationError(
                    versionKey,
                    "Expected positive integer schema version (got "
                        + document.get(versionKey)
                        + ")")));
      }
      detectedVersion = parsed.get();
    }

    int targetVersion = schema.currentVersion();
    if (detectedVersion > targetVersion) {
      return LoadOutcome.failure(
          List.of(
              new ValidationError(
                  versionKey,
                  "Configuration schema version "
                      + detectedVersion
                      + " is newer than supported version "
                      + targetVersion
                      + "; refusing to downgrade")));
    }

    int currentVersion = detectedVersion;
    boolean migrated = false;
    if (currentVersion < targetVersion) {
      Map<Integer, ConfigMigration> byFrom = new HashMap<>();
      for (ConfigMigration migration : schema.migrations()) {
        if (byFrom.putIfAbsent(migration.fromVersion(), migration) != null) {
          return LoadOutcome.failure(
              List.of(
                  new ValidationError(
                      versionKey,
                      "Duplicate migration registered from version " + migration.fromVersion())));
        }
      }

      int steps = 0;
      int maxSteps = schema.migrations().size() + 1;
      while (currentVersion < targetVersion) {
        if (++steps > maxSteps) {
          return LoadOutcome.failure(
              List.of(new ValidationError(versionKey, "Migration cycle detected")));
        }
        ConfigMigration step = byFrom.get(currentVersion);
        if (step == null) {
          return LoadOutcome.failure(
              List.of(
                  new ValidationError(
                      versionKey,
                      "No migration path from schema version "
                          + currentVersion
                          + " to "
                          + targetVersion)));
        }
        if (step.toVersion() > targetVersion) {
          return LoadOutcome.failure(
              List.of(
                  new ValidationError(
                      versionKey,
                      "Migration "
                          + step.fromVersion()
                          + " -> "
                          + step.toVersion()
                          + " exceeds target version "
                          + targetVersion)));
        }
        try {
          step.migrate(node);
        } catch (RuntimeException error) {
          return LoadOutcome.failure(
              List.of(
                  new ValidationError(
                      versionKey,
                      "Migration "
                          + step.fromVersion()
                          + " -> "
                          + step.toVersion()
                          + " failed: "
                          + error.getMessage())));
        }
        currentVersion = step.toVersion();
        node.set(versionKey, currentVersion);
        migrated = true;
      }
    }

    DefaultValidationContext validator = new DefaultValidationContext();
    T mapped;
    try {
      mapped = schema.mapper().map(node, validator);
    } catch (RuntimeException error) {
      validator.error("", "Configuration mapping failed: " + error.getMessage());
      mapped = null;
    }

    if (validator.hasErrors()) {
      return LoadOutcome.failure(validator.errors());
    }
    if (mapped == null) {
      return LoadOutcome.failure(
          List.of(new ValidationError("", "ConfigMapper returned null without recording errors")));
    }

    return new LoadOutcome<>(
        mapped, document, detectedVersion, currentVersion, migrated, List.of());
  }

  private static void persistMigrated(Path file, int previousVersion, YamlConfiguration document) {
    try {
      Path backup = file.resolveSibling(file.getFileName() + ".v" + previousVersion + ".bak");
      if (Files.exists(file) && !Files.exists(backup)) {
        Files.copy(file, backup);
      }
      Path temp = file.resolveSibling(file.getFileName() + ".migrating.tmp");
      Files.writeString(temp, document.saveToString(), StandardCharsets.UTF_8);
      try {
        Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
      } catch (AtomicMoveNotSupportedException ignored) {
        Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
      }
    } catch (IOException error) {
      throw new ConfigValidationException(
          "Configuration migrated in memory but failed to save to " + file,
          List.of(new ValidationError("", error.getMessage())),
          error);
    }
  }

  private record LoadOutcome<T>(
      T value,
      YamlConfiguration document,
      int previousVersion,
      int version,
      boolean migrated,
      List<ValidationError> errors) {
    static <T> LoadOutcome<T> failure(List<ValidationError> errors) {
      return new LoadOutcome<>(null, null, 0, 0, false, List.copyOf(errors));
    }
  }

  private static final class DefaultValidationContext implements ValidationContext {
    private final List<ValidationError> errors = new ArrayList<>();

    @Override
    public void error(String path, String message) {
      errors.add(new ValidationError(path, message));
    }

    @Override
    public boolean hasErrors() {
      return !errors.isEmpty();
    }

    @Override
    public List<ValidationError> errors() {
      return List.copyOf(errors);
    }
  }

  private static final class DefaultManagedConfig<T> implements ManagedConfig<T> {
    private record Snapshot<T>(T value, int schemaVersion) {}

    private final Path file;
    private final Supplier<InputStream> defaultResource;
    private final ConfigSchema<T> schema;
    private final AtomicReference<Snapshot<T>> active;
    private final Object reloadLock = new Object();

    private DefaultManagedConfig(
        Path file,
        Supplier<InputStream> defaultResource,
        ConfigSchema<T> schema,
        T initialValue,
        int initialSchemaVersion) {
      this.file = file;
      this.defaultResource = defaultResource;
      this.schema = schema;
      this.active = new AtomicReference<>(new Snapshot<>(initialValue, initialSchemaVersion));
    }

    @Override
    public T current() {
      return active.get().value();
    }

    @Override
    public Path file() {
      return file;
    }

    @Override
    public int schemaVersion() {
      return active.get().schemaVersion();
    }

    @Override
    public ConfigReloadResult<T> reload() {
      synchronized (reloadLock) {
        Snapshot<T> previous = active.get();
        if (!Files.exists(file)) {
          try {
            ensureDefaultExists(file, defaultResource);
          } catch (ConfigValidationException error) {
            return new ConfigReloadResult<>(
                false,
                previous.value(),
                false,
                previous.schemaVersion(),
                previous.schemaVersion(),
                error.errors());
          }
        }
        LoadOutcome<T> outcome = loadAndValidate(file, schema);
        if (!outcome.errors.isEmpty()) {
          return new ConfigReloadResult<>(
              false,
              previous.value(),
              false,
              previous.schemaVersion(),
              previous.schemaVersion(),
              outcome.errors);
        }
        if (outcome.migrated) {
          try {
            persistMigrated(file, outcome.previousVersion, outcome.document);
          } catch (ConfigValidationException error) {
            return new ConfigReloadResult<>(
                false,
                previous.value(),
                false,
                previous.schemaVersion(),
                previous.schemaVersion(),
                error.errors());
          }
        }
        active.set(new Snapshot<>(outcome.value, outcome.version));
        return new ConfigReloadResult<>(
            true,
            outcome.value,
            outcome.migrated,
            outcome.previousVersion,
            outcome.version,
            List.of());
      }
    }
  }
}
