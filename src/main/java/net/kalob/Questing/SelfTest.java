package net.kalob.Questing;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;

/**
 * In-server test, run by CI on a real Paper server: {@code java -Dquesting.selftest=true -jar paper.jar}.
 * Checks every quest's items and mobs exist, rolls lots of rewards, plays through quests,
 * draws the sidebar, then writes {@code plugins/Questing/selftest-result.txt} and stops the server.
 */
final class SelfTest {

    static final String PROPERTY = "questing.selftest";

    private final QuestingPlugin plugin;
    private final List<String> failures = new ArrayList<>();
    private final List<String> notes = new ArrayList<>();

    SelfTest(QuestingPlugin plugin) {
        this.plugin = plugin;
    }

    void start() {
        Bukkit.getScheduler().runTaskLater(plugin, this::run, 60L);
    }

    private void run() {
        plugin.getLogger().info("Starting self-test");
        step("quest blocks, items and mobs all exist", this::checkNames);
        step("reward pool", this::checkRewardPool);
        step("special rewards", this::checkSpecialRewards);
        step("quests progress, finish and refill", this::checkQuests);
        step("sidebar draws", this::checkSidebar);
        step("data.yml round trip", this::checkPersistence);
        step("command registered", () -> expect(plugin.getCommand("quests") != null, "/quests isn't registered"));
        step("reload", () -> { for (int i = 0; i < 3; i++) plugin.reload(); });
        finish();
    }

    private void checkNames() {
        List<String> unknown = plugin.pool().unknownNames();
        expect(unknown.isEmpty(), "unknown names: " + unknown);
        notes.add(plugin.pool().templates().size() + " quest kinds");
    }

    private void checkRewardPool() {
        Rewards rewards = plugin.rewards();
        expect(rewards.size() > 800, "only " + rewards.size() + " rewards");
        for (String fun : List.of("DEBUG_STICK", "PIG_SPAWN_EGG", "SPAWNER", "STRUCTURE_BLOCK")) {
            Material m = Material.getMaterial(fun);
            if (m != null) expect(rewards.contains(m), fun + " should be a possible reward");
        }
        for (String never : List.of("AIR", "BARRIER", "BEDROCK", "COMMAND_BLOCK", "CHAIN_COMMAND_BLOCK",
                "REPEATING_COMMAND_BLOCK", "COMMAND_BLOCK_MINECART")) {
            Material m = Material.getMaterial(never);
            if (m != null) expect(!rewards.contains(m), never + " should never be a reward");
        }
        var shares = rewards.shares();
        double favoured = shares.getOrDefault(Rewards.Kind.FOOD, 0.0) + shares.getOrDefault(Rewards.Kind.TOOL, 0.0)
                + shares.getOrDefault(Rewards.Kind.RESOURCE, 0.0);
        expect(favoured > 30 && favoured < 70, "food/tools/resources share looks off: " + shares);
        int foodOrBetter = 0;
        Random dice = new Random(11);
        for (int i = 0; i < 20000; i++) {
            Material m = rewards.roll(dice).getType();
            if (Rewards.kind(m.name(), m.isEdible()) != Rewards.Kind.OTHER || m == Material.BOOK) foodOrBetter++;
        }
        expect(foodOrBetter > 20000 * 0.3, "favoured rewards only came up " + foodOrBetter + "/20000 times");
        notes.add("reward shares % " + shares + ", rolled favoured " + foodOrBetter + "/20000");
        expect(rewards.contains(Material.DIAMOND), "diamonds missing from rewards");
        expect(rewards.contains(Material.PINK_TULIP), "pink tulips missing from rewards");
        Random random = new Random(7);
        for (int i = 0; i < 3000; i++) {
            ItemStack item = rewards.roll(random);
            expect(item != null && !item.getType().isAir() && item.getAmount() >= 1, "bad reward " + item);
            if (item != null && item.getAmount() > Math.max(item.getMaxStackSize(), 1)) {
                failures.add("reward over a stack: " + item);
            }
            if (failures.size() > 5) break;
        }
        notes.add(rewards.size() + " rewards");
    }

    private void checkSpecialRewards() {
        Random random = new Random(3);
        ItemStack book = plugin.rewards().make(Material.ENCHANTED_BOOK, random);
        expect(book.getType() == Material.BOOK
                        || (book.getItemMeta() instanceof EnchantmentStorageMeta s && s.hasStoredEnchants()),
                "enchanted book reward has no enchantment");
        ItemStack potion = plugin.rewards().make(Material.POTION, random);
        expect(potion.getItemMeta() instanceof PotionMeta p && p.getBasePotionType() != null, "potion reward has no effect");
        ItemStack sword = plugin.rewards().make(Material.NETHERITE_SWORD, random);
        expect(sword.getAmount() == 1, "netherite sword should come alone");
        notes.add("book " + book.getType() + ", potion ok");
    }

    private void checkQuests() {
        QuestPool pool = plugin.pool();
        PlayerQuests quests = new PlayerQuests(new UUID(0, 99), "SelfTest");
        quests.fill(pool, new Random(1));
        for (int i = 0; i < PlayerQuests.SLOTS; i++) expect(quests.slot(i) != null, "slot " + i + " empty after fill");

        quests.setSlot(0, new Quest(pool.get("fishing"), 3, 0));
        quests.setSlot(1, new Quest(pool.get("chop_logs"), 10, 0));
        quests.setSlot(2, new Quest(pool.get("eat_snacks"), 3, 0));
        expect(quests.apply(Trigger.FISH, "COD", 2).finished().isEmpty(), "fishing finished too early");
        expect(quests.apply(Trigger.BREAK, "OAK_LOG", 3).advanced().contains(1), "oak log didn't count");
        expect(quests.apply(Trigger.BREAK, "STONE", 3).advanced().isEmpty(), "stone counted as a log");
        expect(quests.apply(Trigger.EAT, "BREAD", 1).advanced().contains(2), "bread isn't a snack?");
        expect(quests.apply(Trigger.EAT, "POTION", 1).advanced().isEmpty(), "a potion counted as a snack");
        PlayerQuests.Progress done = quests.apply(Trigger.FISH, "SALMON", 1);
        expect(done.finished().contains(0), "fishing quest didn't finish");
        quests.replace(0, pool, new Random(2));
        expect(quests.slot(0) != null && !quests.slot(0).template().id().equals("fishing"), "slot not refilled with something new");

        PlayerQuests.Progress cook = new PlayerQuests(new UUID(0, 98), "x").apply(Trigger.COOK, "COOKED_BEEF", 1);
        expect(cook.advanced().isEmpty(), "empty player shouldn't progress");
        expect(QuestPool.EDIBLE.test("COOKED_BEEF") && !QuestPool.EDIBLE.test("IRON_INGOT"), "food check broken");
    }

    private void checkSidebar() {
        PlayerQuests quests = new PlayerQuests(new UUID(0, 97), "SelfTest");
        quests.fill(plugin.pool(), new Random(5));
        Scoreboard board = Hud.create();
        Hud.render(board, quests);
        Objective objective = board.getObjective(Hud.OBJECTIVE);
        expect(objective != null && objective.getDisplaySlot() == DisplaySlot.SIDEBAR, "sidebar objective missing");
        expect(board.getEntries().size() == Hud.lines(quests).size(), "expected " + Hud.lines(quests).size()
                + " sidebar lines, got " + board.getEntries().size());
        quests.slot(0).add(1);
        Hud.render(board, quests);
        notes.add("sidebar " + board.getEntries().size() + " lines");
    }

    private void checkPersistence() throws Exception {
        QuestData data = new QuestData();
        PlayerQuests p = data.getOrCreate(new UUID(0, 5), "Kendra");
        p.fill(plugin.pool(), new Random(9));
        p.slot(1).add(2);
        p.setCompleted(12);
        p.setHud(true);
        QuestData copy = new QuestData();
        copy.loadFromString(data.saveToString(), plugin.pool());
        PlayerQuests q = copy.get(new UUID(0, 5));
        expect(q != null && q.completed() == 12 && q.hud() && "Kendra".equals(q.name()), "player didn't survive saving");
        if (q != null) {
            for (int i = 0; i < PlayerQuests.SLOTS; i++) {
                expect(q.slot(i) != null && q.slot(i).template() == p.slot(i).template()
                        && q.slot(i).progress() == p.slot(i).progress(), "quest " + i + " changed after saving");
            }
        }
    }

    // ---- plumbing ----------------------------------------------------------------------------

    private interface Check { void run() throws Exception; }

    private void step(String name, Check check) {
        int before = failures.size();
        try {
            check.run();
        } catch (Throwable t) {
            failures.add(name + ": threw " + t);
            plugin.getLogger().severe("Self-test step '" + name + "' threw: " + t);
            t.printStackTrace();
        }
        plugin.getLogger().info("Self-test: " + name + (failures.size() == before ? " ✔" : " ✘"));
    }

    private void expect(boolean ok, String message) {
        if (!ok) failures.add(message);
    }

    private void finish() {
        List<String> out = new ArrayList<>();
        out.add(failures.isEmpty() ? "PASS" : "FAIL");
        for (String f : failures) out.add("FAIL: " + f);
        for (String n : notes) out.add("note: " + n);
        try {
            Path file = plugin.getDataFolder().toPath().resolve("selftest-result.txt");
            Files.createDirectories(file.getParent());
            Files.write(file, out, StandardCharsets.UTF_8);
        } catch (IOException e) {
            plugin.getLogger().severe("Could not write self-test result: " + e);
        }
        for (String line : out) plugin.getLogger().info("Self-test " + line);
        Bukkit.shutdown();
    }
}
