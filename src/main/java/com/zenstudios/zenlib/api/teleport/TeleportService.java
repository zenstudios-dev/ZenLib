package com.zenstudios.zenlib.api.teleport;

import com.zenstudios.zenlib.api.ExperimentalApi;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

/**
 * Shared asynchronous teleportation, destination safety, and version-safe sound playback service
 * for Paper, Purpur, and Folia.
 *
 * <p><strong>Thread ownership:</strong>
 *
 * <ul>
 *   <li>{@link #teleportAsync(Entity, Location)} delegates to Paper's Folia-safe asynchronous
 *       teleport API.
 *   <li>{@link #isSafeStandingSpot(Location, Set, boolean)} accesses blocks and world state and
 *       <strong>must</strong> be called on the region thread owning {@code location}.
 *   <li>{@link #playSound(Player, String, float, float)} should be invoked on the player's owning
 *       entity scheduler.
 * </ul>
 */
@ExperimentalApi
public interface TeleportService {

  /** Asynchronously teleports {@code entity} to {@code destination}. */
  CompletableFuture<Boolean> teleportAsync(Entity entity, Location destination);

  /**
   * Evaluates whether {@code location} is a safe standing spot (inside world border and height
   * bounds, solid supporting ground when required, passable feet/head clearance, and free of {@code
   * unsafeMaterials}).
   *
   * <p><strong>Must be called on the region thread owning {@code location}.</strong>
   */
  boolean isSafeStandingSpot(
      Location location, Set<Material> unsafeMaterials, boolean requireSolidGround);

  /**
   * Plays a sound to {@code player} accepting both legacy uppercase Bukkit names (e.g., {@code
   * ENTITY_ENDERMAN_TELEPORT}) and namespaced Adventure keys (e.g., {@code
   * minecraft:entity.enderman.teleport}).
   *
   * @return {@code true} if the sound name resolved and played; {@code false} if blank or unknown
   */
  boolean playSound(Player player, String soundKeyOrLegacyName, float volume, float pitch);
}
