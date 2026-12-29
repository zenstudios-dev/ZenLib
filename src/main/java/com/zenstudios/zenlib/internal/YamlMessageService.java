package com.zenstudios.zenlib.internal;

import com.zenstudios.zenlib.api.config.ConfigValidationException;
import com.zenstudios.zenlib.api.config.ValidationError;
import com.zenstudios.zenlib.api.message.MessageBundle;
import com.zenstudios.zenlib.api.message.MessagePlaceholder;
import com.zenstudios.zenlib.api.message.MessageReloadResult;
import com.zenstudios.zenlib.api.message.MessageService;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;
import java.util.stream.Stream;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.ParsingException;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/** YAML + Adventure MiniMessage implementation of {@link MessageService}. */
public final class YamlMessageService implements MessageService {

  private static final MiniMessage MINI_MESSAGE = MiniMessage.miniMessage();

  @Override
  public MessageBundle load(
      Path directory,
      Locale defaultLocale,
      String prefixKey,
      Map<String, Supplier<InputStream>> bundledDefaults) {
    Objects.requireNonNull(directory, "directory");
    Objects.requireNonNull(defaultLocale, "defaultLocale");
    Objects.requireNonNull(bundledDefaults, "bundledDefaults");

    String normalizedDefault = normalizeLocale(defaultLocale);
    Map<String, Map<String, String>> bundledTemplates = new LinkedHashMap<>();
    List<ValidationError> bundledErrors = new ArrayList<>();

    try {
      Files.createDirectories(directory);
    } catch (IOException error) {
      throw new ConfigValidationException(
          "Could not create messages directory: " + directory,
          List.of(new ValidationError("", error.getMessage())),
          error);
    }

    for (Map.Entry<String, Supplier<InputStream>> entry : bundledDefaults.entrySet()) {
      String tag = normalizeLocaleTag(entry.getKey());
      Path target = directory.resolve(tag + ".yml");
      try {
        if (!Files.exists(target)) {
          try (InputStream stream = entry.getValue().get()) {
            if (stream != null) {
              Files.copy(stream, target);
            }
          }
        }
        try (InputStream stream = entry.getValue().get()) {
          if (stream != null) {
            YamlConfiguration yaml = new YamlConfiguration();
            try (InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
              yaml.load(reader);
            }
            Map<String, String> flat = new LinkedHashMap<>();
            flattenAndValidate(tag + " (bundled)", yaml, "", flat, bundledErrors);
            bundledTemplates.put(tag, Map.copyOf(flat));
          }
        }
      } catch (IOException | InvalidConfigurationException error) {
        bundledErrors.add(
            new ValidationError(tag, "Failed to load bundled locale: " + error.getMessage()));
      }
    }

    if (!bundledErrors.isEmpty()) {
      throw new ConfigValidationException("Invalid bundled message templates", bundledErrors);
    }

    SnapshotLoad load = loadDiskSnapshot(directory, normalizedDefault, prefixKey, bundledTemplates);
    if (!load.errors.isEmpty()) {
      throw new ConfigValidationException(
          "Failed to load message bundle from " + directory, load.errors);
    }

    return new DefaultMessageBundle(
        directory, defaultLocale, normalizedDefault, prefixKey, bundledTemplates, load.snapshot);
  }

  @Override
  public MessageBundle load(Plugin plugin, Locale defaultLocale, String... bundledLocaleTags) {
    Objects.requireNonNull(plugin, "plugin");
    Objects.requireNonNull(defaultLocale, "defaultLocale");
    Path dir = plugin.getDataFolder().toPath().resolve("messages");
    Map<String, Supplier<InputStream>> defaults = new LinkedHashMap<>();
    if (bundledLocaleTags != null) {
      for (String tag : bundledLocaleTags) {
        String normalized = normalizeLocaleTag(tag);
        defaults.put(normalized, () -> plugin.getResource("messages/" + normalized + ".yml"));
      }
    }
    return load(dir, defaultLocale, DEFAULT_PREFIX_KEY, defaults);
  }

  static String normalizeLocale(Locale locale) {
    Objects.requireNonNull(locale, "locale");
    String language = locale.getLanguage().toLowerCase(Locale.ROOT);
    String country = locale.getCountry().toUpperCase(Locale.ROOT);
    if (language.isEmpty()) {
      return "en_US";
    }
    return country.isEmpty() ? language : language + "_" + country;
  }

  static String normalizeLocaleTag(String raw) {
    Objects.requireNonNull(raw, "raw");
    String cleaned = raw.trim().replace('-', '_');
    if (cleaned.isEmpty()) {
      throw new IllegalArgumentException("Locale tag must not be blank");
    }
    String[] parts = cleaned.split("_");
    if (parts.length == 1) {
      return parts[0].toLowerCase(Locale.ROOT);
    }
    return parts[0].toLowerCase(Locale.ROOT) + "_" + parts[1].toUpperCase(Locale.ROOT);
  }

  private static SnapshotLoad loadDiskSnapshot(
      Path directory,
      String normalizedDefault,
      String prefixKey,
      Map<String, Map<String, String>> bundledTemplates) {
    List<ValidationError> errors = new ArrayList<>();
    Map<String, Map<String, String>> locales = new LinkedHashMap<>();

    // Seed with bundled defaults so keys missing from customized user files fall back seamlessly.
    for (Map.Entry<String, Map<String, String>> bundled : bundledTemplates.entrySet()) {
      locales.put(bundled.getKey(), new LinkedHashMap<>(bundled.getValue()));
    }

    if (Files.isDirectory(directory)) {
      try (Stream<Path> paths = Files.list(directory)) {
        List<Path> ymlFiles =
            paths
                .filter(Files::isRegularFile)
                .filter(p -> p.getFileName().toString().endsWith(".yml"))
                .sorted()
                .toList();
        for (Path file : ymlFiles) {
          String fileName = file.getFileName().toString();
          String tag = normalizeLocaleTag(fileName.substring(0, fileName.length() - 4));
          YamlConfiguration yaml = new YamlConfiguration();
          try {
            yaml.loadFromString(Files.readString(file, StandardCharsets.UTF_8));
          } catch (IOException error) {
            errors.add(new ValidationError(fileName, "Could not read file: " + error.getMessage()));
            continue;
          } catch (InvalidConfigurationException error) {
            errors.add(new ValidationError(fileName, "Invalid YAML syntax: " + error.getMessage()));
            continue;
          }

          Map<String, String> parsed = new LinkedHashMap<>();
          flattenAndValidate(fileName, yaml, "", parsed, errors);
          Map<String, String> merged =
              locales.computeIfAbsent(tag, ignored -> new LinkedHashMap<>());
          merged.putAll(parsed);
        }
      } catch (IOException error) {
        errors.add(
            new ValidationError("", "Could not list messages directory: " + error.getMessage()));
      }
    }

    if (!errors.isEmpty()) {
      return new SnapshotLoad(null, errors);
    }

    Map<String, Map<String, String>> frozen = new LinkedHashMap<>();
    Map<String, Component> prefixes = new HashMap<>();
    for (Map.Entry<String, Map<String, String>> entry : locales.entrySet()) {
      Map<String, String> map = Map.copyOf(entry.getValue());
      frozen.put(entry.getKey(), map);
      if (prefixKey != null && !prefixKey.isBlank()) {
        String rawPrefix = map.get(prefixKey);
        if (rawPrefix != null && !rawPrefix.isEmpty()) {
          prefixes.put(entry.getKey(), MINI_MESSAGE.deserialize(rawPrefix));
        }
      }
    }

    return new SnapshotLoad(
        new BundleSnapshot(normalizedDefault, Map.copyOf(frozen), Map.copyOf(prefixes), prefixKey),
        List.of());
  }

  private static void flattenAndValidate(
      String source,
      ConfigurationSection section,
      String prefix,
      Map<String, String> out,
      List<ValidationError> errors) {
    for (String key : section.getKeys(false)) {
      String fullKey = prefix.isEmpty() ? key : prefix + "." + key;
      Object value = section.get(key);
      if (value instanceof ConfigurationSection child) {
        flattenAndValidate(source, child, fullKey, out, errors);
      } else if (value instanceof String template) {
        validateTemplate(source, fullKey, template, errors);
        out.put(fullKey, template);
      } else if (value instanceof List<?> list) {
        List<String> lines = new ArrayList<>(list.size());
        boolean validList = true;
        for (Object item : list) {
          if (!(item instanceof String line)) {
            errors.add(
                new ValidationError(
                    source + ":" + fullKey, "Multi-line message entries must all be strings"));
            validList = false;
            break;
          }
          lines.add(line);
        }
        if (validList) {
          String joined = String.join("\n", lines);
          validateTemplate(source, fullKey, joined, errors);
          out.put(fullKey, joined);
        }
      } else {
        errors.add(
            new ValidationError(
                source + ":" + fullKey,
                "Message template must be a string or list of strings (got "
                    + (value == null ? "null" : value.getClass().getSimpleName())
                    + ")"));
      }
    }
  }

  private static void validateTemplate(
      String source, String key, String template, List<ValidationError> errors) {
    String syntaxIssue = findBracketSyntaxIssue(template);
    if (syntaxIssue != null) {
      errors.add(new ValidationError(source + ":" + key, syntaxIssue));
      return;
    }
    try {
      MINI_MESSAGE.deserialize(template);
    } catch (ParsingException error) {
      errors.add(
          new ValidationError(
              source + ":" + key, "Invalid MiniMessage template: " + error.getMessage()));
    }
  }

  private static String findBracketSyntaxIssue(String template) {
    boolean inTag = false;
    int tagStart = -1;
    boolean inSingleQuote = false;
    boolean inDoubleQuote = false;
    for (int i = 0; i < template.length(); i++) {
      char c = template.charAt(i);
      if (c == '\\' && i + 1 < template.length()) {
        i++;
        continue;
      }
      if (!inTag) {
        if (c == '<') {
          inTag = true;
          tagStart = i;
          inSingleQuote = false;
          inDoubleQuote = false;
        }
      } else {
        if (c == '\'' && !inDoubleQuote) {
          inSingleQuote = !inSingleQuote;
        } else if (c == '"' && !inSingleQuote) {
          inDoubleQuote = !inDoubleQuote;
        } else if (!inSingleQuote && !inDoubleQuote) {
          if (c == '>') {
            String inner = template.substring(tagStart + 1, i).trim();
            if (inner.isEmpty() || inner.equals("/")) {
              return "Empty MiniMessage tag at index " + tagStart;
            }
            inTag = false;
          } else if (c == '<') {
            return "Unclosed MiniMessage tag starting at index " + tagStart;
          }
        }
      }
    }
    if (inTag) {
      return "Unclosed MiniMessage tag starting at index " + tagStart;
    }
    return null;
  }

  private record SnapshotLoad(BundleSnapshot snapshot, List<ValidationError> errors) {}

  private record BundleSnapshot(
      String defaultLocaleTag,
      Map<String, Map<String, String>> locales,
      Map<String, Component> prefixes,
      String prefixKey) {

    Optional<String> resolveTemplate(String requestedTag, String key) {
      for (String candidate : fallbackChain(requestedTag)) {
        Map<String, String> table = locales.get(candidate);
        if (table != null && table.containsKey(key)) {
          return Optional.of(table.get(key));
        }
      }
      return Optional.empty();
    }

    Component resolvePrefix(String requestedTag) {
      if (prefixKey == null || prefixKey.isBlank()) {
        return Component.empty();
      }
      for (String candidate : fallbackChain(requestedTag)) {
        Component prefix = prefixes.get(candidate);
        if (prefix != null) {
          return prefix;
        }
      }
      return Component.empty();
    }

    private Set<String> fallbackChain(String requestedTag) {
      Set<String> chain = new LinkedHashSet<>();
      if (requestedTag != null && !requestedTag.isEmpty()) {
        chain.add(requestedTag);
        int sep = requestedTag.indexOf('_');
        if (sep > 0) {
          chain.add(requestedTag.substring(0, sep));
        }
      }
      chain.add(defaultLocaleTag);
      int defaultSep = defaultLocaleTag.indexOf('_');
      if (defaultSep > 0) {
        chain.add(defaultLocaleTag.substring(0, defaultSep));
      }
      return chain;
    }
  }

  private static final class DefaultMessageBundle implements MessageBundle {
    private final Path directory;
    private final Locale defaultLocale;
    private final String defaultLocaleTag;
    private final String prefixKey;
    private final Map<String, Map<String, String>> bundledTemplates;
    private final AtomicReference<BundleSnapshot> active;
    private final Object reloadLock = new Object();

    private DefaultMessageBundle(
        Path directory,
        Locale defaultLocale,
        String defaultLocaleTag,
        String prefixKey,
        Map<String, Map<String, String>> bundledTemplates,
        BundleSnapshot initial) {
      this.directory = directory;
      this.defaultLocale = defaultLocale;
      this.defaultLocaleTag = defaultLocaleTag;
      this.prefixKey = prefixKey;
      this.bundledTemplates = Map.copyOf(bundledTemplates);
      this.active = new AtomicReference<>(initial);
    }

    @Override
    public Locale defaultLocale() {
      return defaultLocale;
    }

    @Override
    public Set<String> availableLocales() {
      return active.get().locales().keySet();
    }

    @Override
    public Optional<String> rawTemplate(Locale locale, String key) {
      Objects.requireNonNull(key, "key");
      String tag = locale == null ? defaultLocaleTag : normalizeLocale(locale);
      return active.get().resolveTemplate(tag, key);
    }

    @Override
    public Component prefix(Locale locale) {
      String tag = locale == null ? defaultLocaleTag : normalizeLocale(locale);
      return active.get().resolvePrefix(tag);
    }

    @Override
    public Component render(String key, MessagePlaceholder... placeholders) {
      return render(defaultLocale, key, placeholders);
    }

    @Override
    public Component render(Locale locale, String key, MessagePlaceholder... placeholders) {
      Component body = renderRaw(locale, key, placeholders);
      Component prefix = prefix(locale);
      return prefix.equals(Component.empty()) ? body : prefix.append(body);
    }

    @Override
    public Component renderRaw(String key, MessagePlaceholder... placeholders) {
      return renderRaw(defaultLocale, key, placeholders);
    }

    @Override
    public Component renderRaw(Locale locale, String key, MessagePlaceholder... placeholders) {
      Objects.requireNonNull(key, "key");
      String tag = locale == null ? defaultLocaleTag : normalizeLocale(locale);
      Optional<String> template = active.get().resolveTemplate(tag, key);
      if (template.isEmpty()) {
        return Component.text(key);
      }
      if (placeholders == null || placeholders.length == 0) {
        return MINI_MESSAGE.deserialize(template.get());
      }
      TagResolver.Builder resolver = TagResolver.builder();
      for (MessagePlaceholder placeholder : placeholders) {
        if (placeholder != null) {
          resolver.resolver(placeholder.toTagResolver());
        }
      }
      return MINI_MESSAGE.deserialize(template.get(), resolver.build());
    }

    @Override
    public void send(Audience audience, String key, MessagePlaceholder... placeholders) {
      Objects.requireNonNull(audience, "audience");
      send(audience, resolveAudienceLocale(audience), key, placeholders);
    }

    @Override
    public void send(
        Audience audience, Locale locale, String key, MessagePlaceholder... placeholders) {
      Objects.requireNonNull(audience, "audience");
      audience.sendMessage(render(locale, key, placeholders));
    }

    @Override
    public void sendRaw(Audience audience, String key, MessagePlaceholder... placeholders) {
      Objects.requireNonNull(audience, "audience");
      sendRaw(audience, resolveAudienceLocale(audience), key, placeholders);
    }

    @Override
    public void sendRaw(
        Audience audience, Locale locale, String key, MessagePlaceholder... placeholders) {
      Objects.requireNonNull(audience, "audience");
      audience.sendMessage(renderRaw(locale, key, placeholders));
    }

    @Override
    public MessageReloadResult reload() {
      synchronized (reloadLock) {
        SnapshotLoad load =
            loadDiskSnapshot(directory, defaultLocaleTag, prefixKey, bundledTemplates);
        if (!load.errors.isEmpty()) {
          return new MessageReloadResult(false, active.get().locales().keySet(), load.errors);
        }
        active.set(load.snapshot);
        return new MessageReloadResult(true, load.snapshot.locales().keySet(), List.of());
      }
    }

    private Locale resolveAudienceLocale(Audience audience) {
      if (audience instanceof Player player) {
        Locale clientLocale = player.locale();
        if (clientLocale != null) {
          return clientLocale;
        }
      }
      return defaultLocale;
    }
  }
}
