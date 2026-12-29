package com.zenstudios.zenlib.api.config;

import com.zenstudios.zenlib.api.ExperimentalApi;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.function.Supplier;
import org.bukkit.plugin.Plugin;

/**
 * Shared YAML configuration loading, schema migration, and transactional reload service.
 *
 * <p><strong>Thread safety:</strong> Stateless and thread-safe. Callers should avoid performing
 * blocking disk I/O on hot server or region tick paths.
 */
@ExperimentalApi
public interface ConfigService {

  /**
   * Loads (or creates from {@code defaultResource}) a YAML configuration file, executes any forward
   * migrations declared in {@code schema}, validates the result, and returns a {@link
   * ManagedConfig}.
   *
   * @param file target YAML file on disk
   * @param defaultResource optional supplier returning the bundled default YAML stream (may return
   *     {@code null} if no default file should be written)
   * @param schema versioned schema, migrations, and typed mapper
   * @return validated managed configuration
   * @throws ConfigValidationException if syntax, schema version, migration, or validation fails
   */
  <T> ManagedConfig<T> load(
      Path file, Supplier<InputStream> defaultResource, ConfigSchema<T> schema);

  /**
   * Convenience overload loading {@code fileName} from {@code plugin.getDataFolder()}, copying the
   * bundled classpath resource of the same name if absent.
   */
  <T> ManagedConfig<T> load(Plugin plugin, String fileName, ConfigSchema<T> schema);
}
