package com.zenstudios.zenlib.api.message;

import com.zenstudios.zenlib.api.ExperimentalApi;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;
import org.bukkit.plugin.Plugin;

/**
 * Shared localization and Adventure MiniMessage bundle loader.
 *
 * <p><strong>Thread safety:</strong> Stateless and thread-safe.
 */
@ExperimentalApi
public interface MessageService {

  /** Default YAML key used for the optional message prefix. */
  String DEFAULT_PREFIX_KEY = "prefix";

  /**
   * Loads a multi-locale {@link MessageBundle} from {@code directory}, writing any missing bundled
   * locale files from {@code bundledDefaults} (map of locale tag such as {@code en_US} to stream
   * supplier).
   *
   * @param directory folder containing {@code <locale>.yml} files
   * @param defaultLocale default fallback locale (e.g., {@link Locale#US})
   * @param prefixKey YAML key holding the optional prefix template (empty/missing disables prefix)
   * @param bundledDefaults bundled default YAML streams keyed by locale tag (e.g., {@code en_US})
   * @return validated, reloadable {@link MessageBundle}
   * @throws com.zenstudios.zenlib.api.config.ConfigValidationException if initial load fails
   */
  MessageBundle load(
      Path directory,
      Locale defaultLocale,
      String prefixKey,
      Map<String, Supplier<InputStream>> bundledDefaults);

  /**
   * Convenience overload loading locale files from {@code plugin.getDataFolder()/messages/} using
   * classpath resources under {@code messages/<locale>.yml}.
   */
  MessageBundle load(Plugin plugin, Locale defaultLocale, String... bundledLocaleTags);
}
