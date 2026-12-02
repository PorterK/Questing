package net.kalob.Questing;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class RewardsTest {

    @Test
    void creativeOnlyThingsAreLeftOut() {
        assertFalse(Rewards.allowed("COMMAND_BLOCK", Set.of()));
        assertFalse(Rewards.allowed("BARRIER", Set.of()));
        assertFalse(Rewards.allowed("CREEPER_SPAWN_EGG", Set.of()));
        assertFalse(Rewards.allowed("INFESTED_STONE", Set.of()));
        assertFalse(Rewards.allowed("LEGACY_WOOD", Set.of()));
        assertTrue(Rewards.allowed("PINK_TULIP", Set.of()));
        assertTrue(Rewards.allowed("DIAMOND", Set.of()));
        assertTrue(Rewards.allowed("ELYTRA", Set.of()));
        assertFalse(Rewards.allowed("ELYTRA", Set.of("ELYTRA")), "config exclusions apply");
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
