package com.zenstudios.zenlib.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.zenstudios.zenlib.api.message.MessageBundle;
import com.zenstudios.zenlib.api.message.MessagePlaceholder;
import com.zenstudios.zenlib.api.message.MessageReloadResult;
import com.zenstudios.zenlib.api.message.MessageService;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

final class YamlMessageServiceTest {

  private static final PlainTextComponentSerializer PLAIN =
      PlainTextComponentSerializer.plainText();

  private final YamlMessageService service = new YamlMessageService();

  @Test
  void resolvesLocaleFallbackChainAndPrefixes(@TempDir Path tempDir) {
    String enUs =
        """
        prefix: "<gray>[Zen]</gray> "
        greeting: "<green>Hello, <player>!</green>"
        only-english: "<yellow>Fallback text</yellow>"
        """;
    String es =
        """
        prefix: "<gray>[ZenES]</gray> "
        greeting: "<green>Hola, <player>!</green>"
        """;

    MessageBundle bundle =
        service.load(
            tempDir,
            Locale.US,
            MessageService.DEFAULT_PREFIX_KEY,
            Map.of(
                "en_US", () -> new ByteArrayInputStream(enUs.getBytes(StandardCharsets.UTF_8)),
                "es", () -> new ByteArrayInputStream(es.getBytes(StandardCharsets.UTF_8))));

    // es_MX falls back to language-only "es" for greeting and prefix.
    Component spanishGreeting =
        bundle.render(
            Locale.forLanguageTag("es-MX"),
            "greeting",
            MessagePlaceholder.unparsed("player", "Alex"));
    assertEquals("[ZenES] Hola, Alex!", PLAIN.serialize(spanishGreeting));

    // Missing key in "es" falls back to default "en_US".
    Component fallbackOnlyEnglish =
        bundle.renderRaw(Locale.forLanguageTag("es-MX"), "only-english");
    assertEquals("Fallback text", PLAIN.serialize(fallbackOnlyEnglish));

    // Completely missing key degrades safely to the literal key.
    assertEquals("unknown.key", PLAIN.serialize(bundle.renderRaw("unknown.key")));
  }

  @Test
  void preventsMiniMessageInjectionFromUntrustedPlaceholders(@TempDir Path tempDir) {
    String enUs =
        """
        prefix: ""
        chat: "<white><player>: <msg></white>"
        """;

    MessageBundle bundle =
        service.load(
            tempDir,
            Locale.US,
            MessageService.DEFAULT_PREFIX_KEY,
            Map.of("en_US", () -> new ByteArrayInputStream(enUs.getBytes(StandardCharsets.UTF_8))));

    String maliciousInput = "<click:run_command:/op attacker><red>FREE ITEMS</red></click>";
    Component rendered =
        bundle.renderRaw(
            "chat",
            MessagePlaceholder.unparsed("player", "Mallory"),
            MessagePlaceholder.unparsed("msg", maliciousInput));

    assertEquals("Mallory: " + maliciousInput, PLAIN.serialize(rendered));
    assertNoClickEvents(rendered);
  }

  @Test
  void transactionalReloadRejectsBrokenTemplatesWithoutLosingActiveBundle(@TempDir Path tempDir)
      throws Exception {
    String valid =
        """
        prefix: "<gray>[Zen]</gray> "
        status: "<green>Ready</green>"
        """;
    MessageBundle bundle =
        service.load(
            tempDir,
            Locale.US,
            MessageService.DEFAULT_PREFIX_KEY,
            Map.of(
                "en_US", () -> new ByteArrayInputStream(valid.getBytes(StandardCharsets.UTF_8))));

    // Write unclosed tag to en_US.yml.
    Files.writeString(
        tempDir.resolve("en_US.yml"),
        "prefix: \"\"\nstatus: \"<green>Broken\"\nstatus2: \"<red\"\n",
        StandardCharsets.UTF_8);

    MessageReloadResult failed = bundle.reload();
    assertFalse(failed.success());
    assertFalse(failed.errors().isEmpty());
    assertEquals("[Zen] Ready", PLAIN.serialize(bundle.render("status")));

    // Write valid update and deliver to Audience.
    Files.writeString(
        tempDir.resolve("en_US.yml"),
        "prefix: \"<gray>[Zen]</gray> \"\nstatus: \"<aqua>Updated</aqua>\"\n",
        StandardCharsets.UTF_8);
    MessageReloadResult ok = bundle.reload();
    assertTrue(ok.success());

    List<Component> received = new ArrayList<>();
    Audience audience =
        new Audience() {
          @Override
          public void sendMessage(Component message) {
            received.add(message);
          }
        };
    bundle.send(audience, "status");
    assertEquals(1, received.size());
    assertEquals("[Zen] Updated", PLAIN.serialize(received.getFirst()));
  }

  private static void assertNoClickEvents(Component component) {
    assertNull(component.clickEvent());
    for (Component child : component.children()) {
      assertNoClickEvents(child);
    }
  }
}
