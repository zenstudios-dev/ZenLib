package com.zenstudios.zenlib.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.Set;
import net.kyori.adventure.key.Key;
import org.bukkit.Keyed;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.WorldBorder;
import org.bukkit.block.Block;
import org.junit.jupiter.api.Test;

final class PaperTeleportServiceTest {

  @Test
  void resolvesLegacyUppercaseAndNamespacedSoundKeys() {
    Keyed teleportSound = () -> NamespacedKey.minecraft("entity.enderman.teleport");
    Map<String, Key> index = PaperTeleportService.buildSoundIndex(List.of(teleportSound));
    PaperTeleportService service = new PaperTeleportService(index);

    assertEquals(
        Key.key("minecraft", "entity.enderman.teleport"),
        service.resolveSoundKey("ENTITY_ENDERMAN_TELEPORT").orElseThrow());
    assertEquals(
        Key.key("minecraft", "entity.enderman.teleport"),
        service.resolveSoundKey("minecraft:entity.enderman.teleport").orElseThrow());
    assertEquals(
        Key.key("custom", "portal.whoosh"),
        service.resolveSoundKey("custom:portal.whoosh").orElseThrow());
    assertTrue(service.resolveSoundKey("").isEmpty());
  }

  @Test
  void evaluatesSafeAndUnsafeStandingSpots() {
    World world = mock(World.class);
    WorldBorder border = mock(WorldBorder.class);
    when(world.getMinHeight()).thenReturn(-64);
    when(world.getMaxHeight()).thenReturn(320);
    when(world.getWorldBorder()).thenReturn(border);

    Location loc = new Location(world, 10.5, 65.0, 10.5);
    when(border.isInside(loc)).thenReturn(true);

    Block feet = mock(Block.class);
    Block ground = mock(Block.class);
    Block head = mock(Block.class);
    when(world.getBlockAt(loc)).thenReturn(feet);
    when(world.getBlockAt(10, 65, 10)).thenReturn(feet);
    when(feet.getRelative(0, -1, 0)).thenReturn(ground);
    when(feet.getRelative(0, 1, 0)).thenReturn(head);

    when(ground.getType()).thenReturn(Material.STONE);
    when(ground.isSolid()).thenReturn(true);
    when(feet.getType()).thenReturn(Material.AIR);
    when(head.getType()).thenReturn(Material.AIR);
    when(feet.isPassable()).thenReturn(true);
    when(feet.isLiquid()).thenReturn(false);
    when(head.isPassable()).thenReturn(true);
    when(head.isLiquid()).thenReturn(false);

    PaperTeleportService service = new PaperTeleportService(Map.of());
    assertTrue(service.isSafeStandingSpot(loc, Set.of(Material.LAVA, Material.MAGMA_BLOCK), true));

    // Unsafe ground block rejects destination
    when(ground.getType()).thenReturn(Material.MAGMA_BLOCK);
    assertFalse(service.isSafeStandingSpot(loc, Set.of(Material.LAVA, Material.MAGMA_BLOCK), true));
  }
}
