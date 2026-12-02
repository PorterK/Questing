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

/** The surprise rewards: any item in the game, picked at random, with food, tools and resources more likely. */
final class Rewards {

    /**
     * The only items never handed out: air, old pre-1.13 leftovers, and a few that arrive
     * blank and broken (a written book with no pages, a map of nothing, an empty recipe book),
     * plus barriers, bedrock and command blocks. Everything else is fair game, including
     * other creative-only items like spawn eggs.
     */
    static final Set<String> NEVER = Set.of("AIR", "CAVE_AIR", "VOID_AIR", "WRITTEN_BOOK", "FILLED_MAP", "KNOWLEDGE_BOOK",
            "BARRIER", "BEDROCK", "COMMAND_BLOCK", "CHAIN_COMMAND_BLOCK", "REPEATING_COMMAND_BLOCK", "COMMAND_BLOCK_MINECART");
    static final List<String> NEVER_PREFIXES = List.of("LEGACY_");

    /** Reward groups that come up more often than everything else. */
    enum Kind { FOOD, TOOL, RESOURCE, OTHER }

    static final List<String> TOOL_SUFFIXES = List.of(
            "_PICKAXE", "_AXE", "_SHOVEL", "_HOE", "_SWORD", "_SPEAR", "_HELMET", "_CHESTPLATE", "_LEGGINGS", "_BOOTS");
    static final Set<String> TOOLS = Set.of(
            "BOW", "CROSSBOW", "FISHING_ROD", "SHEARS", "TRIDENT", "MACE", "SHIELD", "FLINT_AND_STEEL",
            "BRUSH", "SPYGLASS", "ELYTRA", "TURTLE_HELMET", "COMPASS", "RECOVERY_COMPASS", "CLOCK", "LEAD",
            "CARROT_ON_A_STICK", "WARPED_FUNGUS_ON_A_STICK", "WOLF_ARMOR");
    static final Set<String> RESOURCES = Set.of(
            "DIAMOND", "EMERALD", "IRON_INGOT", "GOLD_INGOT", "COPPER_INGOT", "NETHERITE_INGOT", "NETHERITE_SCRAP",
            "LAPIS_LAZULI", "REDSTONE", "COAL", "CHARCOAL", "AMETHYST_SHARD", "QUARTZ", "RAW_IRON", "RAW_GOLD",
            "RAW_COPPER", "IRON_NUGGET", "GOLD_NUGGET", "DIAMOND_BLOCK", "EMERALD_BLOCK", "IRON_BLOCK",
            "GOLD_BLOCK", "COPPER_BLOCK", "LAPIS_BLOCK", "REDSTONE_BLOCK", "COAL_BLOCK", "ANCIENT_DEBRIS");

    static Kind kind(String name, boolean edible) {
        if (edible) return Kind.FOOD;
        if (RESOURCES.contains(name)) return Kind.RESOURCE;
        if (TOOLS.contains(name)) return Kind.TOOL;
        for (String suffix : TOOL_SUFFIXES) if (name.endsWith(suffix)) return Kind.TOOL;
        return Kind.OTHER;
    }

    /** Treasures that always come one at a time. */
    static final List<String> PRECIOUS = List.of(
            "NETHERITE", "DIAMOND", "EMERALD_BLOCK", "GOLD_BLOCK", "BEACON", "NETHER_STAR", "ELYTRA", "DRAGON",
            "TOTEM", "ENCHANTED_GOLDEN_APPLE", "HEAVY_CORE", "MACE", "TRIDENT", "SHULKER", "ECHO_SHARD",
            "CONDUIT", "HEART_OF_THE_SEA", "SNIFFER_EGG");

    private List<Material> pool = List.of();
    /** Running total of weights, for picking: item i is chosen when the dice land below cumulative[i]. */
    private long[] cumulative = new long[0];
    private final java.util.Map<Kind, Integer> weights = new java.util.EnumMap<>(Kind.class);
    private int maxAmount = 6;

    static boolean allowed(String name, Collection<String> excluded) {
        if (NEVER.contains(name) || excluded.contains(name)) return false;
        for (String prefix : NEVER_PREFIXES) if (name.startsWith(prefix)) return false;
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

    void rebuild(Collection<String> excluded, int maxAmount, java.util.Map<Kind, Integer> kindWeights) {
        weights.clear();
        for (Kind k : Kind.values()) weights.put(k, Math.max(0, kindWeights.getOrDefault(k, 1)));
        Set<String> upper = new java.util.HashSet<>();
        for (String e : excluded) upper.add(e.toUpperCase(Locale.ROOT).trim());
        List<Material> list = new ArrayList<>();
        for (Material m : Material.values()) {
            if (m.name().startsWith("LEGACY_")) continue;
            if (!m.isItem() || m.isAir()) continue;
            if (allowed(m.name(), upper)) list.add(m);
        }
        this.pool = List.copyOf(list);
        this.cumulative = new long[pool.size()];
        long total = 0;
        for (int i = 0; i < pool.size(); i++) {
            total += weightOf(pool.get(i));
            cumulative[i] = total;
        }
        this.maxAmount = Math.max(1, maxAmount);
    }

    int weightOf(Material m) {
        return weights.getOrDefault(kind(m.name(), m.isEdible()), 1);
    }

    /** How likely each group is, as a percentage of all rewards. */
    java.util.Map<Kind, Double> shares() {
        java.util.Map<Kind, Double> out = new java.util.EnumMap<>(Kind.class);
        long total = cumulative.length == 0 ? 0 : cumulative[cumulative.length - 1];
        for (Material m : pool) out.merge(kind(m.name(), m.isEdible()), (double) weightOf(m), Double::sum);
        if (total > 0) out.replaceAll((k, v) -> Math.round(v * 1000.0 / total) / 10.0);
        return out;
    }

    int size() { return pool.size(); }

    boolean contains(Material m) { return pool.contains(m); }

    /** A random reward. */
    ItemStack roll(Random random) {
        long total = cumulative.length == 0 ? 0 : cumulative[cumulative.length - 1];
        if (total <= 0) return new ItemStack(Material.COOKIE, 3);
        long dice = (long) (random.nextDouble() * total);
        int lo = 0, hi = cumulative.length - 1;
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (cumulative[mid] > dice) hi = mid; else lo = mid + 1;
        }
        return make(pool.get(lo), random);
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
