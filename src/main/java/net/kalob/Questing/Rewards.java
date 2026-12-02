package net.kalob.Questing;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Registry;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionType;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;

/** The surprise rewards: any item in the game, picked at random. */
final class Rewards {

    /** Creative-only or broken-when-given items that are never handed out. */
    static final Set<String> NEVER = Set.of(
            "COMMAND_BLOCK", "CHAIN_COMMAND_BLOCK", "REPEATING_COMMAND_BLOCK", "COMMAND_BLOCK_MINECART",
            "STRUCTURE_BLOCK", "STRUCTURE_VOID", "JIGSAW", "BARRIER", "LIGHT", "DEBUG_STICK", "KNOWLEDGE_BOOK",
            "BEDROCK", "END_PORTAL_FRAME", "REINFORCED_DEEPSLATE", "SPAWNER", "TRIAL_SPAWNER", "VAULT",
            "TEST_BLOCK", "TEST_INSTANCE_BLOCK", "PETRIFIED_OAK_SLAB", "BUDDING_AMETHYST", "FARMLAND",
            "WRITTEN_BOOK", "FILLED_MAP", "FROGSPAWN", "AIR", "CAVE_AIR", "VOID_AIR");
    static final List<String> NEVER_PREFIXES = List.of("LEGACY_", "INFESTED_");
    static final List<String> NEVER_SUFFIXES = List.of("_SPAWN_EGG");

    /** Treasures that always come one at a time. */
    static final List<String> PRECIOUS = List.of(
            "NETHERITE", "DIAMOND", "EMERALD_BLOCK", "GOLD_BLOCK", "BEACON", "NETHER_STAR", "ELYTRA", "DRAGON",
            "TOTEM", "ENCHANTED_GOLDEN_APPLE", "HEAVY_CORE", "MACE", "TRIDENT", "SHULKER", "ECHO_SHARD",
            "CONDUIT", "HEART_OF_THE_SEA", "SNIFFER_EGG");

    private List<Material> pool = List.of();
    private int maxAmount = 6;

    static boolean allowed(String name, Collection<String> excluded) {
        if (NEVER.contains(name) || excluded.contains(name)) return false;
        for (String prefix : NEVER_PREFIXES) if (name.startsWith(prefix)) return false;
        for (String suffix : NEVER_SUFFIXES) if (name.endsWith(suffix)) return false;
        return true;
    }

    static boolean precious(String name) {
        for (String word : PRECIOUS) if (name.contains(word)) return true;
        return false;
    }

    /** The most of this item one reward can be. */
    static int maxAmount(String name, int maxStackSize, int configured) {
        if (maxStackSize <= 1 || precious(name)) return 1;
        if (maxStackSize <= 16) return Math.max(1, Math.min(3, configured));
        return Math.max(1, configured);
    }

    void rebuild(Collection<String> excluded, int maxAmount) {
        Set<String> upper = new java.util.HashSet<>();
        for (String e : excluded) upper.add(e.toUpperCase(Locale.ROOT).trim());
        List<Material> list = new ArrayList<>();
        for (Material m : Material.values()) {
            if (m.name().startsWith("LEGACY_")) continue;
            if (!m.isItem() || m.isAir()) continue;
            if (allowed(m.name(), upper)) list.add(m);
        }
        this.pool = List.copyOf(list);
        this.maxAmount = Math.max(1, maxAmount);
    }

    int size() { return pool.size(); }

    boolean contains(Material m) { return pool.contains(m); }

    /** A random reward. */
    ItemStack roll(Random random) {
        if (pool.isEmpty()) return new ItemStack(Material.COOKIE, 3);
        return make(pool.get(random.nextInt(pool.size())), random);
    }

    /** Builds a reward of this item, with a random amount and any finishing touches it needs. */
    ItemStack make(Material material, Random random) {
        int most = maxAmount(material.name(), material.getMaxStackSize(), maxAmount);
        ItemStack item = new ItemStack(material, 1 + random.nextInt(most));

        if (material == Material.ENCHANTED_BOOK) {
            // A blank enchanted book is useless, so put a real enchantment on it.
            try {
                ItemStack book = Bukkit.getItemFactory().enchantWithLevels(new ItemStack(Material.BOOK), 5 + random.nextInt(26), false, random);
                if (book.getType() == Material.ENCHANTED_BOOK) return book;
            } catch (RuntimeException ignored) {
                // fall through to a plain book
            }
            return new ItemStack(Material.BOOK, item.getAmount());
        }

        ItemMeta meta = item.getItemMeta();
        if (meta instanceof PotionMeta potion) {
            // Potions and tipped arrows get a random real effect instead of plain water.
            List<PotionType> types = new ArrayList<>();
            for (PotionType type : Registry.POTION) types.add(type);
            if (!types.isEmpty()) {
                potion.setBasePotionType(types.get(random.nextInt(types.size())));
                item.setItemMeta(potion);
            }
        }
        return item;
    }
}
