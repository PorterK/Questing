package net.kalob.Questing;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class RewardsTest {

    @Test
    void creativeOnlyThingsAreIn() {
        assertFalse(Rewards.allowed("COMMAND_BLOCK", Set.of()));
        assertFalse(Rewards.allowed("REPEATING_COMMAND_BLOCK", Set.of()));
        assertFalse(Rewards.allowed("COMMAND_BLOCK_MINECART", Set.of()));
        assertFalse(Rewards.allowed("BARRIER", Set.of()));
        assertFalse(Rewards.allowed("BEDROCK", Set.of()));
        assertTrue(Rewards.allowed("STRUCTURE_BLOCK", Set.of()));
        assertTrue(Rewards.allowed("CREEPER_SPAWN_EGG", Set.of()));
        assertFalse(Rewards.allowed("AIR", Set.of()));
        assertFalse(Rewards.allowed("FILLED_MAP", Set.of()));
        assertFalse(Rewards.allowed("LEGACY_WOOD", Set.of()));
        assertTrue(Rewards.allowed("PINK_TULIP", Set.of()));
        assertTrue(Rewards.allowed("DIAMOND", Set.of()));
        assertTrue(Rewards.allowed("ELYTRA", Set.of()));
        assertFalse(Rewards.allowed("ELYTRA", Set.of("ELYTRA")), "config exclusions apply");
    }

    @Test
    void kinds() {
        assertEquals(Rewards.Kind.FOOD, Rewards.kind("BREAD", true));
        assertEquals(Rewards.Kind.TOOL, Rewards.kind("IRON_PICKAXE", false));
        assertEquals(Rewards.Kind.TOOL, Rewards.kind("DIAMOND_CHESTPLATE", false));
        assertEquals(Rewards.Kind.TOOL, Rewards.kind("FISHING_ROD", false));
        assertEquals(Rewards.Kind.RESOURCE, Rewards.kind("DIAMOND", false));
        assertEquals(Rewards.Kind.RESOURCE, Rewards.kind("IRON_INGOT", false));
        assertEquals(Rewards.Kind.OTHER, Rewards.kind("PINK_WOOL", false));
        assertEquals(Rewards.Kind.OTHER, Rewards.kind("COMMAND_BLOCK", false));
    }

    @Test
    void amounts() {
        assertEquals(1, Rewards.maxAmount("DIAMOND_SWORD", 1, 6));
        assertEquals(1, Rewards.maxAmount("DIAMOND", 64, 6), "treasures come alone");
        assertEquals(1, Rewards.maxAmount("NETHERITE_SCRAP", 64, 6));
        assertEquals(1, Rewards.maxAmount("ENCHANTED_GOLDEN_APPLE", 64, 6));
        assertEquals(3, Rewards.maxAmount("ENDER_PEARL", 16, 6));
        assertEquals(6, Rewards.maxAmount("PINK_TULIP", 64, 6));
        assertEquals(1, Rewards.maxAmount("PINK_TULIP", 64, 1));
    }
}
