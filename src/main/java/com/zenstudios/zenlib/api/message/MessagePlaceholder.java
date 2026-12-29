package com.zenstudios.zenlib.api.message;

import com.zenstudios.zenlib.api.ExperimentalApi;
import java.util.Objects;
import java.util.regex.Pattern;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;

/**
 * Type-safe placeholder binding for MiniMessage templates that explicitly distinguishes untrusted
 * literal text from trusted Adventure components or trusted MiniMessage fragments.
 *
 * <p><strong>Security guidance:</strong> Always use {@link #unparsed(String, String)} for any
 * player-supplied text (player names, chat input, world names, custom item names) so MiniMessage
 * tags such as {@code <click:...>} or {@code <hover:...>} are rendered literally and never
 * interpreted.
 */
@ExperimentalApi
public final class MessagePlaceholder {

  private static final Pattern KEY_PATTERN = Pattern.compile("^[a-z0-9_\\-]+$");

  private final String key;
  private final TagResolver resolver;

  private MessagePlaceholder(String key, TagResolver resolver) {
    this.key = validateKey(key);
    this.resolver = Objects.requireNonNull(resolver, "resolver");
  }

  /**
   * Binds {@code key} to literal, untrusted text. Any MiniMessage tags inside {@code literalText}
   * are escaped and rendered verbatim.
   */
  public static MessagePlaceholder unparsed(String key, String literalText) {
    Objects.requireNonNull(literalText, "literalText");
    return new MessagePlaceholder(key, Placeholder.unparsed(validateKey(key), literalText));
  }

  /** Binds {@code key} to a numeric value formatted as literal text. */
  public static MessagePlaceholder number(String key, Number value) {
    Objects.requireNonNull(value, "value");
    return unparsed(key, String.valueOf(value));
  }

  /** Binds {@code key} to a pre-built Adventure {@link Component}. */
  public static MessagePlaceholder component(String key, Component component) {
    Objects.requireNonNull(component, "component");
    return new MessagePlaceholder(key, Placeholder.component(validateKey(key), component));
  }

  /**
   * Binds {@code key} to a <strong>trusted</strong> MiniMessage template fragment.
   *
   * <p><strong>Security warning:</strong> Never pass untrusted player input to this method; use
   * {@link #unparsed(String, String)} instead.
   */
  public static MessagePlaceholder trustedParsed(String key, String trustedMiniMessage) {
    Objects.requireNonNull(trustedMiniMessage, "trustedMiniMessage");
    return new MessagePlaceholder(key, Placeholder.parsed(validateKey(key), trustedMiniMessage));
  }

  /**
   * Returns the normalized placeholder tag key (lowercase alphanumeric, {@code _}, or {@code -}).
   */
  public String key() {
    return key;
  }

  /** Returns the underlying Adventure {@link TagResolver}. */
  public TagResolver toTagResolver() {
    return resolver;
  }

  private static String validateKey(String key) {
    Objects.requireNonNull(key, "key");
    if (!KEY_PATTERN.matcher(key).matches()) {
      throw new IllegalArgumentException(
          "Placeholder key must match [a-z0-9_-]+ (MiniMessage tag rules): " + key);
    }
    return key;
  }
}
