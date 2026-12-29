package com.zenstudios.zenlib.internal;

import com.zenstudios.zenlib.api.teleport.TeleportService;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Pattern;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import org.bukkit.Keyed;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Registry;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

/** Paper/Purpur/Folia implementation of {@link TeleportService}. */
public final class PaperTeleportService implements TeleportService {

  private static final Pattern VALID_KEY_PATTERN = Pattern.compile("^[a-z0-9_./-]+$");

  private final Map<String, Key> soundLookup;

  public PaperTeleportService() {
    this(buildSoundIndex(Registry.SOUNDS));
  }

  PaperTeleportService(Map<String, Key> soundLookup) {
    this.soundLookup = Map.copyOf(soundLookup);
  }

  static Map<String, Key> buildSoundIndex(Iterable<? extends Keyed> registry) {
    Map<String, Key> names = new HashMap<>();
    if (registry == null) {
      return Map.of();
    }
    for (Keyed entry : registry) {
      var key = entry.getKey();
      Key adventureKey = Key.key(key.getNamespace(), key.getKey());
      names.put(adventureKey.asString().toLowerCase(Locale.ROOT), adventureKey);
      if ("minecraft".equals(key.getNamespace())) {
        names.put(key.getKey().toLowerCase(Locale.ROOT), adventureKey);
        names.put(key.getKey().replace('.', '_').toUpperCase(Locale.ROOT), adventureKey);
      }
    }
    return Map.copyOf(names);
  }

  @Override
  public CompletableFuture<Boolean> teleportAsync(Entity entity, Location destination) {
    Objects.requireNonNull(entity, "entity");
    Objects.requireNonNull(destination, "destination");
    return entity.teleportAsync(destination);
  }

  @Override
  public boolean isSafeStandingSpot(
      Location location, Set<Material> unsafeMaterials, boolean requireSolidGround) {
    Objects.requireNonNull(location, "location");
    Objects.requireNonNull(unsafeMaterials, "unsafeMaterials");
    World world = location.getWorld();
    if (world == null) {
      return false;
    }
    int blockY = location.getBlockY();
    if (blockY <= world.getMinHeight() || blockY + 1 >= world.getMaxHeight()) {
      return false;
    }
    if (!world.getWorldBorder().isInside(location)) {
      return false;
    }
    Block feet = location.getBlock();
    Block ground = feet.getRelative(0, -1, 0);
    Block head = feet.getRelative(0, 1, 0);
    Material groundType = ground.getType();
    Material feetType = feet.getType();
    Material headType = head.getType();

    if (unsafeMaterials.contains(groundType)
        || unsafeMaterials.contains(feetType)
        || unsafeMaterials.contains(headType)) {
      return false;
    }
    if (requireSolidGround && !ground.isSolid()) {
      return false;
    }
    return feet.isPassable() && !feet.isLiquid() && head.isPassable() && !head.isLiquid();
  }

  @Override
  public boolean playSound(Player player, String soundKeyOrLegacyName, float volume, float pitch) {
    Objects.requireNonNull(player, "player");
    Optional<Key> resolved = resolveSoundKey(soundKeyOrLegacyName);
    if (resolved.isEmpty()) {
      return false;
    }
    player.playSound(Sound.sound(resolved.get(), Sound.Source.MASTER, volume, pitch));
    return true;
  }

  Optional<Key> resolveSoundKey(String raw) {
    if (raw == null || raw.isBlank()) {
      return Optional.empty();
    }
    String trimmed = raw.trim();
    Key direct = soundLookup.get(trimmed);
    if (direct != null) {
      return Optional.of(direct);
    }
    Key lower = soundLookup.get(trimmed.toLowerCase(Locale.ROOT));
    if (lower != null) {
      return Optional.of(lower);
    }
    Key upper = soundLookup.get(trimmed.toUpperCase(Locale.ROOT));
    if (upper != null) {
      return Optional.of(upper);
    }
    // Accept explicit namespaced keys (e.g., custom resource-pack sounds like "custom:teleport").
    int colon = trimmed.indexOf(':');
    if (colon > 0 && colon < trimmed.length() - 1) {
      String ns = trimmed.substring(0, colon).toLowerCase(Locale.ROOT);
      String val = trimmed.substring(colon + 1).toLowerCase(Locale.ROOT);
      if (VALID_KEY_PATTERN.matcher(ns).matches() && VALID_KEY_PATTERN.matcher(val).matches()) {
        return Optional.of(Key.key(ns, val));
      }
    }
    return Optional.empty();
  }
}
