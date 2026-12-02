package net.kalob.Questing;

import org.bukkit.Material;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.Predicate;

import static net.kalob.Questing.Trigger.*;

/** Every quest that can be handed out, and the dice for picking new ones. */
final class QuestPool {

    static final String[] FLOWERS = {
            "DANDELION", "POPPY", "BLUE_ORCHID", "ALLIUM", "AZURE_BLUET", "RED_TULIP", "ORANGE_TULIP",
            "WHITE_TULIP", "PINK_TULIP", "OXEYE_DAISY", "CORNFLOWER", "LILY_OF_THE_VALLEY", "SUNFLOWER",
            "LILAC", "ROSE_BUSH", "PEONY", "TORCHFLOWER", "PINK_PETALS", "WILDFLOWERS", "OPEN_EYEBLOSSOM",
            "CLOSED_EYEBLOSSOM", "PITCHER_PLANT", "CACTUS_FLOWER"
    };

    /** Food check, done against the real item (only used on a running server). */
    static final Predicate<String> EDIBLE = name -> {
        Material material = Material.getMaterial(name);
        return material != null && material.isEdible();
    };

    private final List<QuestTemplate> templates;
    private final Map<String, QuestTemplate> byId = new LinkedHashMap<>();

    QuestPool(List<QuestTemplate> templates) {
        this.templates = List.copyOf(templates);
        for (QuestTemplate t : templates) {
            if (byId.put(t.id(), t) != null) throw new IllegalArgumentException("Duplicate quest id " + t.id());
        }
    }

    List<QuestTemplate> templates() { return templates; }

    QuestTemplate get(String id) { return byId.get(id); }

    /**
     * Picks a new quest. Tries not to repeat {@code avoidIds} and not to share a trigger
     * family with {@code avoidTriggers}, so the three quests on screen stay varied.
     * Each kind of activity (fishing, farming, mining...) gets an equal chance first,
     * then one quest of that kind is picked.
     */
    Quest roll(Random random, Collection<String> avoidIds, Collection<Trigger> avoidTriggers) {
        Set<Trigger> avoidFamilies = new LinkedHashSet<>();
        for (Trigger t : avoidTriggers) avoidFamilies.add(t.family());
        List<QuestTemplate> candidates = new ArrayList<>();
        for (QuestTemplate t : templates) {
            if (!avoidIds.contains(t.id()) && !avoidFamilies.contains(t.trigger().family())) candidates.add(t);
        }
        if (candidates.isEmpty()) {
            for (QuestTemplate t : templates) if (!avoidIds.contains(t.id())) candidates.add(t);
        }
        if (candidates.isEmpty()) candidates.addAll(templates);

        List<Trigger> kinds = new ArrayList<>(new LinkedHashSet<>(candidates.stream().map(QuestTemplate::trigger).toList()));
        Trigger kind = kinds.get(random.nextInt(kinds.size()));
        List<QuestTemplate> ofKind = candidates.stream().filter(t -> t.trigger() == kind).toList();
        QuestTemplate template = ofKind.get(random.nextInt(ofKind.size()));
        return new Quest(template, goal(template, random), 0);
    }

    static int goal(QuestTemplate t, Random random) {
        int goal = t.min() + random.nextInt(t.max() - t.min() + 1);
        if (t.max() >= 100) goal = Math.max(10, Math.round(goal / 10f) * 10);
        return goal;
    }

    /** Names used by quests that don't exist on this server (checked by the self-test). */
    List<String> unknownNames() {
        List<String> unknown = new ArrayList<>();
        for (QuestTemplate t : templates) {
            boolean mobs = t.trigger() == KILL || t.trigger() == KILL_MONSTER || t.trigger() == BREED
                    || t.trigger() == SHEAR || t.trigger() == TAME;
            for (String name : t.names()) {
                boolean exists;
                if (mobs) {
                    exists = false;
                    for (org.bukkit.entity.EntityType type : org.bukkit.entity.EntityType.values()) {
                        if (type.name().equals(name)) { exists = true; break; }
                    }
                } else {
                    exists = Material.getMaterial(name) != null;
                }
                if (!exists) unknown.add(t.id() + ":" + name);
            }
        }
        return unknown;
    }

    // ---- the quests ----------------------------------------------------------------------------

    static QuestPool standard() {
        List<QuestTemplate> all = new ArrayList<>();

        // Fishing
        all.add(q("fishing", FISH, "≈", "Reel in a catch fishing", "Reel in {n} catches fishing", 3, 6).label("Go fishing").build());

        // Farming
        all.add(q("harvest_wheat", HARVEST, "☘", "Harvest {n} wheat", "Harvest {n} wheat", 8, 20).names("WHEAT").build());
        all.add(q("harvest_carrots", HARVEST, "☘", "Harvest a carrot", "Harvest {n} carrots", 8, 16).names("CARROTS").build());
        all.add(q("harvest_potatoes", HARVEST, "☘", "Harvest a potato", "Harvest {n} potatoes", 8, 16).names("POTATOES").label("Dig potatoes").build());
        all.add(q("harvest_beetroots", HARVEST, "☘", "Harvest a beetroot", "Harvest {n} beetroots", 6, 12).names("BEETROOTS").label("Pick beetroots").build());
        all.add(q("harvest_crops", HARVEST, "☘", "Harvest a crop", "Harvest {n} crops", 12, 24)
                .names("WHEAT", "CARROTS", "POTATOES", "BEETROOTS", "NETHER_WART", "COCOA", "SWEET_BERRY_BUSH",
                        "CAVE_VINES", "CAVE_VINES_PLANT", "PITCHER_CROP").build());
        all.add(q("pick_berries", HARVEST, "♥", "Pick a bunch of berries", "Pick {n} bunches of berries", 3, 6)
                .names("SWEET_BERRY_BUSH", "CAVE_VINES", "CAVE_VINES_PLANT").label("Pick berries").build());

        // Gathering
        all.add(q("pick_pumpkins", BREAK, "☘", "Pick a pumpkin", "Pick {n} pumpkins", 2, 5).names("PUMPKIN").build());
        all.add(q("pick_melons", BREAK, "☘", "Pick a melon", "Pick {n} melons", 2, 5).names("MELON").build());
        all.add(q("pick_flowers", BREAK, "✿", "Pick a flower", "Pick {n} flowers", 4, 10).names(FLOWERS).build());
        all.add(q("chop_logs", BREAK, "⚒", "Chop a log", "Chop {n} logs", 10, 24)
                .suffixes("_LOG").names("CRIMSON_STEM", "WARPED_STEM").build());
        all.add(q("mine_coal", BREAK, "⛏", "Mine a coal ore", "Mine {n} coal ore", 3, 8)
                .names("COAL_ORE", "DEEPSLATE_COAL_ORE").build());
        all.add(q("mine_iron", BREAK, "⛏", "Mine an iron ore", "Mine {n} iron ore", 3, 6)
                .names("IRON_ORE", "DEEPSLATE_IRON_ORE").build());
        all.add(q("mine_copper", BREAK, "⛏", "Mine a copper ore", "Mine {n} copper ore", 3, 8)
                .names("COPPER_ORE", "DEEPSLATE_COPPER_ORE").build());
        all.add(q("mine_stone", BREAK, "⛏", "Mine a stone", "Mine {n} stone", 24, 48)
                .names("STONE", "COBBLESTONE", "DEEPSLATE", "COBBLED_DEEPSLATE", "ANDESITE", "DIORITE", "GRANITE", "TUFF").build());
        all.add(q("dig_dirt", BREAK, "⛏", "Dig a dirt block", "Dig {n} dirt", 16, 32)
                .names("DIRT", "GRASS_BLOCK", "COARSE_DIRT", "ROOTED_DIRT", "PODZOL", "MYCELIUM", "MUD").label("Dig dirt").build());
        all.add(q("dig_sand", BREAK, "⛏", "Dig a sand block", "Dig {n} sand", 12, 24).names("SAND", "RED_SAND").label("Dig sand").build());

        // Planting and building
        all.add(q("plant_saplings", PLACE, "❀", "Plant a sapling", "Plant {n} saplings", 3, 6)
                .suffixes("_SAPLING").names("MANGROVE_PROPAGULE", "AZALEA", "FLOWERING_AZALEA").build());
        all.add(q("plant_seeds", PLACE, "❀", "Plant a seed", "Plant {n} seeds", 10, 20)
                .names("WHEAT", "CARROTS", "POTATOES", "BEETROOTS", "MELON_STEM", "PUMPKIN_STEM", "TORCHFLOWER_CROP",
                        "PITCHER_CROP", "NETHER_WART").build());
        all.add(q("plant_flowers", PLACE, "✿", "Plant a flower", "Plant {n} flowers", 3, 8).names(FLOWERS).build());
        all.add(q("build", PLACE, "▦", "Place a block building", "Place {n} blocks building", 32, 64).label("Place blocks").build());

        // Adventuring
        all.add(q("defeat_zombies", KILL, "⚔", "Defeat a zombie", "Defeat {n} zombies", 3, 6)
                .names("ZOMBIE", "HUSK", "DROWNED", "ZOMBIE_VILLAGER").build());
        all.add(q("defeat_skeletons", KILL, "⚔", "Defeat a skeleton", "Defeat {n} skeletons", 3, 6)
                .names("SKELETON", "STRAY", "BOGGED").label("Beat skeletons").build());
        all.add(q("defeat_spiders", KILL, "⚔", "Defeat a spider", "Defeat {n} spiders", 2, 5)
                .names("SPIDER", "CAVE_SPIDER").build());
        all.add(q("defeat_creepers", KILL, "⚔", "Defeat a creeper", "Defeat {n} creepers", 2, 4).names("CREEPER").build());
        all.add(q("defeat_monsters", KILL_MONSTER, "⚔", "Defeat a monster", "Defeat {n} monsters", 5, 10).build());

        // Animals
        all.add(q("breed_animals", BREED, "♥", "Breed an animal", "Breed {n} animals", 2, 5).build());
        all.add(q("breed_cows", BREED, "♥", "Breed a cow", "Breed {n} cows", 2, 3).names("COW", "MOOSHROOM").build());
        all.add(q("breed_sheep", BREED, "♥", "Breed a sheep", "Breed {n} sheep", 2, 3).names("SHEEP").build());
        all.add(q("breed_chickens", BREED, "♥", "Breed a chicken", "Breed {n} chickens", 2, 3).names("CHICKEN").build());
        all.add(q("breed_pigs", BREED, "♥", "Breed a pig", "Breed {n} pigs", 2, 3).names("PIG").build());
        all.add(q("shear_sheep", SHEAR, "✂", "Shear a sheep", "Shear {n} sheep", 2, 5).names("SHEEP").build());
        all.add(q("tame_friend", TAME, "♥", "Tame a new friend", "Tame {n} new friends", 1, 1).label("Tame a friend").build());

        // Cooking and crafting
        all.add(q("eat_snacks", EAT, "♨", "Eat a tasty snack", "Eat {n} tasty snacks", 3, 6).extra(EDIBLE).label("Eat snacks").build());
        all.add(q("cook_food", COOK, "♨", "Cook a meal", "Cook {n} meals", 4, 10).extra(EDIBLE).label("Cook meals").build());
        all.add(q("smelt_iron", COOK, "♨", "Smelt an iron ingot", "Smelt {n} iron ingots", 4, 10).names("IRON_INGOT").label("Smelt iron").build());
        all.add(q("smelt_glass", COOK, "♨", "Smelt a glass block", "Smelt {n} glass", 8, 16).names("GLASS").build());
        all.add(q("craft_things", CRAFT, "⚙", "Craft something", "Craft {n} things", 5, 12).label("Craft things").build());
        all.add(q("bake_bread", CRAFT, "⚙", "Bake a loaf of bread", "Bake {n} loaves of bread", 3, 6).names("BREAD").label("Bake bread").build());
        all.add(q("bake_cake", CRAFT, "⚙", "Bake a cake", "Bake {n} cakes", 1, 1).names("CAKE").label("Bake a cake").build());
        all.add(q("bake_cookies", CRAFT, "⚙", "Bake a cookie", "Bake {n} cookies", 8, 16).names("COOKIE").build());
        all.add(q("craft_torches", CRAFT, "⚙", "Craft a torch", "Craft {n} torches", 8, 16).names("TORCH").build());

        // Out and about
        all.add(q("trade", TRADE, "⚖", "Make a villager trade", "Make {n} villager trades", 2, 5).label("Villager trades").build());
        all.add(q("stroll", WALK, "☀", "Take a {n}-block stroll", "Take a {n}-block stroll", 150, 400).label("Take a stroll").build());
        all.add(q("nap", SLEEP, "☾", "Snuggle up in bed", "Snuggle up in bed {n} times", 1, 1).label("Snuggle in bed").build());

        return new QuestPool(all);
    }

    private static Builder q(String id, Trigger trigger, String icon, String one, String many, int min, int max) {
        return new Builder(id, trigger, icon, one, many, min, max);
    }

    private static final class Builder {
        private final String id, icon, one, many;
        private final Trigger trigger;
        private final int min, max;
        private final Set<String> names = new LinkedHashSet<>();
        private final List<String> suffixes = new ArrayList<>();
        private Predicate<String> extra;
        private String label;

        Builder(String id, Trigger trigger, String icon, String one, String many, int min, int max) {
            if (min < 1 || max < min) throw new IllegalArgumentException(id + ": bad goal range");
            this.id = id; this.trigger = trigger; this.icon = icon; this.one = one; this.many = many;
            this.min = min; this.max = max;
        }

        Builder names(String... n) { names.addAll(List.of(n)); return this; }

        Builder suffixes(String... s) { suffixes.addAll(List.of(s)); return this; }

        Builder extra(Predicate<String> p) { extra = p; return this; }

        /** Short name for the sidebar, e.g. "Chop logs". Worked out from the text unless given. */
        Builder label(String l) { label = l; return this; }

        QuestTemplate build() {
            String shortName = label != null ? label : many.replace("{n} ", "").trim();
            return new QuestTemplate(id, trigger, icon, one, many, min, max, Set.copyOf(names), List.copyOf(suffixes), extra, shortName);
        }
    }
}
