package com.zenstudios.zenlib.api.message;

import com.zenstudios.zenlib.api.ExperimentalApi;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;

/**
 * Thread-safe, locale-aware MiniMessage localization bundle with transactional reload support.
 *
 * <p><strong>Fallback resolution order:</strong>
 *
 * <ol>
 *   <li>Exact requested locale (e.g., {@code es_MX})
 *   <li>Language-only locale (e.g., {@code es})
 *   <li>Configured active default locale (e.g., {@code en_US})
 *   <li>Bundled fallback templates provided at load time
 *   <li>Literal key fallback ({@code Component.text(key)}) if the key does not exist anywhere
 * </ol>
 *
 * <p><strong>Thread safety:</strong> All rendering and delivery methods read an immutable atomic
 * snapshot and are lock-free and thread-safe. {@link #reload()} validates all files before swapping
 * the active snapshot; invalid files leave the previous snapshot intact.
 */
@ExperimentalApi
public interface MessageBundle {

  /** Returns the active default locale tag (e.g., {@code en_US}). */
  Locale defaultLocale();

  /** Returns the normalized locale tags currently loaded in this bundle. */
  Set<String> availableLocales();

  /** Returns the raw MiniMessage template for {@code key} in {@code locale} (with fallback). */
  Optional<String> rawTemplate(Locale locale, String key);

  /** Renders the configured prefix component for {@code locale}. */
  Component prefix(Locale locale);

  /** Renders {@code key} prefixed with the bundle's prefix in the default locale. */
  Component render(String key, MessagePlaceholder... placeholders);

  /** Renders {@code key} prefixed with the bundle's prefix in {@code locale}. */
  Component render(Locale locale, String key, MessagePlaceholder... placeholders);

  /** Renders {@code key} without prefix in the default locale. */
  Component renderRaw(String key, MessagePlaceholder... placeholders);

  /** Renders {@code key} without prefix in {@code locale}. */
  Component renderRaw(Locale locale, String key, MessagePlaceholder... placeholders);

  /**
   * Sends the prefixed message for {@code key} to {@code audience}, automatically detecting the
   * player's client locale when {@code audience} is a Paper {@link org.bukkit.entity.Player}.
   */
  void send(Audience audience, String key, MessagePlaceholder... placeholders);

  /** Sends the prefixed message for {@code key} in an explicit {@code locale}. */
  void send(Audience audience, Locale locale, String key, MessagePlaceholder... placeholders);

  /** Sends the unprefixed message for {@code key} to {@code audience}. */
  void sendRaw(Audience audience, String key, MessagePlaceholder... placeholders);

  /** Sends the unprefixed message for {@code key} in an explicit {@code locale}. */
  void sendRaw(Audience audience, Locale locale, String key, MessagePlaceholder... placeholders);

  /**
   * Reloads locale YAML files from disk transactionally. Invalid templates or malformed YAML do not
   * replace the currently active bundle.
   */
  MessageReloadResult reload();
}
