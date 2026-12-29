package com.zenstudios.zenlib.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.zenstudios.zenlib.api.config.ConfigMigration;
import com.zenstudios.zenlib.api.config.ConfigReloadResult;
import com.zenstudios.zenlib.api.config.ConfigSchema;
import com.zenstudios.zenlib.api.config.ConfigValidationException;
import com.zenstudios.zenlib.api.config.ManagedConfig;
import com.zenstudios.zenlib.api.config.MutableConfigNode;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

final class YamlConfigServiceTest {

  private record SampleSettings(int maxBlocks, String mode, boolean sneakRequired) {}

  private final YamlConfigService service = new YamlConfigService();

  @Test
  void writesDefaultFileAndLoadsTypedModel(@TempDir Path tempDir) {
    Path file = tempDir.resolve("config.yml");
    String defaultYaml =
        """
        config-version: 1
        max-blocks: 64
        mode: bfs
        sneak-required: true
        """;

    ConfigSchema<SampleSettings> schema =
        ConfigSchema.builder(1, YamlConfigServiceTest::mapSample).build();

    ManagedConfig<SampleSettings> managed =
        service.load(
            file,
            () -> new ByteArrayInputStream(defaultYaml.getBytes(StandardCharsets.UTF_8)),
            schema);

    assertTrue(Files.exists(file));
    assertEquals(1, managed.schemaVersion());
    assertEquals(new SampleSettings(64, "bfs", true), managed.current());
  }

  @Test
  void executesSequentialMigrationsPreservingUserValuesAndCreatingBackup(@TempDir Path tempDir)
      throws Exception {
    Path file = tempDir.resolve("config.yml");
    Files.writeString(
        file,
        """
        config-version: 1
        limit: 48
        sneak-required: false
        """,
        StandardCharsets.UTF_8);

    ConfigMigration v1ToV2 =
        new ConfigMigration() {
          @Override
          public int fromVersion() {
            return 1;
          }

          @Override
          public int toVersion() {
            return 2;
          }

          @Override
          public void migrate(MutableConfigNode root) {
            root.rename("limit", "max-blocks");
            root.setIfAbsent("mode", "bfs");
          }
        };

    ConfigMigration v2ToV3 =
        new ConfigMigration() {
          @Override
          public int fromVersion() {
            return 2;
          }

          @Override
          public int toVersion() {
            return 3;
          }

          @Override
          public void migrate(MutableConfigNode root) {
            root.setIfAbsent("sneak-required", true);
          }
        };

    ConfigSchema<SampleSettings> schema =
        ConfigSchema.builder(3, YamlConfigServiceTest::mapSample)
            .addMigration(v1ToV2)
            .addMigration(v2ToV3)
            .build();

    ManagedConfig<SampleSettings> managed = service.load(file, null, schema);

    assertEquals(3, managed.schemaVersion());
    assertEquals(new SampleSettings(48, "bfs", false), managed.current());
    assertTrue(Files.exists(tempDir.resolve("config.yml.v1.bak")));
    String persisted = Files.readString(file, StandardCharsets.UTF_8);
    assertTrue(persisted.contains("config-version: 3"));
    assertTrue(persisted.contains("max-blocks: 48"));
  }

  @Test
  void transactionalReloadKeepsPreviousValidSnapshotOnInvalidYamlOrValidationError(
      @TempDir Path tempDir) throws Exception {
    Path file = tempDir.resolve("config.yml");
    Files.writeString(
        file,
        """
        config-version: 1
        max-blocks: 32
        mode: bfs
        sneak-required: true
        """,
        StandardCharsets.UTF_8);

    ConfigSchema<SampleSettings> schema =
        ConfigSchema.builder(1, YamlConfigServiceTest::mapSample).build();
    ManagedConfig<SampleSettings> managed = service.load(file, null, schema);

    // Invalid validation range should not overwrite active config.
    Files.writeString(
        file,
        """
        config-version: 1
        max-blocks: -5
        mode: "   "
        sneak-required: true
        """,
        StandardCharsets.UTF_8);
    ConfigReloadResult<SampleSettings> invalidValues = managed.reload();
    assertFalse(invalidValues.success());
    assertEquals(2, invalidValues.errors().size());
    assertEquals(new SampleSettings(32, "bfs", true), managed.current());

    // Malformed YAML syntax should not overwrite active config.
    Files.writeString(file, "max-blocks: [unclosed\n", StandardCharsets.UTF_8);
    ConfigReloadResult<SampleSettings> syntaxError = managed.reload();
    assertFalse(syntaxError.success());
    assertEquals(new SampleSettings(32, "bfs", true), managed.current());

    // Valid edit publishes atomically.
    Files.writeString(
        file,
        """
        config-version: 1
        max-blocks: 96
        mode: dfs
        sneak-required: false
        """,
        StandardCharsets.UTF_8);
    ConfigReloadResult<SampleSettings> ok = managed.reload();
    assertTrue(ok.success());
    assertEquals(new SampleSettings(96, "dfs", false), managed.current());
  }

  @Test
  void rejectsDowngradesAndMissingMigrationPaths(@TempDir Path tempDir) throws Exception {
    Path newer = tempDir.resolve("newer.yml");
    Files.writeString(
        newer, "config-version: 5\nmax-blocks: 10\nmode: bfs\n", StandardCharsets.UTF_8);

    ConfigSchema<SampleSettings> v2Schema =
        ConfigSchema.builder(2, YamlConfigServiceTest::mapSample).build();

    ConfigValidationException downgrade =
        assertThrows(ConfigValidationException.class, () -> service.load(newer, null, v2Schema));
    assertTrue(downgrade.getMessage().contains("refusing to downgrade"));

    Path missingPath = tempDir.resolve("v1.yml");
    Files.writeString(
        missingPath, "config-version: 1\nmax-blocks: 10\nmode: bfs\n", StandardCharsets.UTF_8);
    ConfigValidationException gap =
        assertThrows(
            ConfigValidationException.class, () -> service.load(missingPath, null, v2Schema));
    assertTrue(gap.getMessage().contains("No migration path"));
  }

  private static SampleSettings mapSample(
      com.zenstudios.zenlib.api.config.ConfigNode root,
      com.zenstudios.zenlib.api.config.ValidationContext validator) {
    int maxBlocks = validator.requireRange("max-blocks", root.getInt("max-blocks", 0), 1, 512);
    String mode = validator.requireNonBlank("mode", root.getString("mode", ""));
    boolean sneak = root.getBoolean("sneak-required", true);
    return new SampleSettings(maxBlocks, mode, sneak);
  }
}
