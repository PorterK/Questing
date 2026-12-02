package net.kalob.Questing;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Questing: cozy, never-ending quests (like Dreamlight Duties). Everyone has three quests at
 * a time. Finish one and you get a random surprise item, and a new quest pops into its place.
 */
public final class QuestingPlugin extends JavaPlugin {

    private final QuestPool pool = QuestPool.standard();
    private final QuestData data = new QuestData();
    private final Rewards rewards = new Rewards();
    private final Hud hud = new Hud();
    private final Random random = new Random();
    private final Set<String> disabledWorlds = new HashSet<>();
    private Settings settings = Settings.defaults();

    /** Everything from config.yml. */
    record Settings(int maxAmount, int bonusXp, boolean hudByDefault, boolean progressMessages,
                    boolean countCreative, int announceEvery) {
        static Settings defaults() {
            return new Settings(6, 5, true, true, false, 25);
        }
    }

    @Override
    public void onEnable() {
        saveDefaultConfig();
        reload();
        try {
            for (String warning : data.load(dataFile(), pool)) getLogger().warning(warning);
        } catch (Exception e) {
            getLogger().severe("Could not read data.yml (" + e + "). Keeping a copy and starting fresh.");
            File broken = new File(getDataFolder(), "data.yml.broken-" + System.currentTimeMillis());
            if (!dataFile().renameTo(broken)) getLogger().severe("Could not back up data.yml either!");
        }

        getServer().getPluginManager().registerEvents(new QuestListener(this), this);
        PluginCommand command = getCommand("quests");
        if (command != null) {
            QuestCommand handler = new QuestCommand(this);
            command.setExecutor(handler);
            command.setTabCompleter(handler);
        }

        // Players already online (e.g. after /reload) get their quests and sidebar back.
        for (Player player : Bukkit.getOnlinePlayers()) {
            PlayerQuests quests = questsOf(player);
            if (quests.hud()) hud.show(player, quests);
        }

        Bukkit.getScheduler().runTaskTimer(this, () -> save(true), 20L * 60, 20L * 60);
        getLogger().info(pool.templates().size() + " kinds of quests, " + rewards.size() + " possible rewards " + rewards.shares() + "%");

        if (Boolean.getBoolean(SelfTest.PROPERTY)) {
            getLogger().warning("Self-test mode enabled: the server will shut down when the test finishes.");
            new SelfTest(this).start();
        }
    }

    @Override
    public void onDisable() {
        hud.hideAll();
        save(false);
    }

    public void reload() {
        reloadConfig();
        var c = getConfig();
        settings = new Settings(
                Math.max(1, Math.min(64, c.getInt("rewards.max-amount", 6))),
                Math.max(0, Math.min(1000, c.getInt("rewards.bonus-xp", 5))),
                c.getBoolean("show-on-screen-by-default", true),
                c.getBoolean("progress-messages", true),
                c.getBoolean("count-in-creative", false),
                Math.max(0, c.getInt("announce-every", 25)));
        java.util.Map<Rewards.Kind, Integer> weights = new java.util.EnumMap<>(Rewards.Kind.class);
        weights.put(Rewards.Kind.FOOD, Math.max(0, c.getInt("rewards.chances.food", 10)));
        weights.put(Rewards.Kind.TOOL, Math.max(0, c.getInt("rewards.chances.tools", 8)));
        weights.put(Rewards.Kind.RESOURCE, Math.max(0, c.getInt("rewards.chances.resources", 20)));
        weights.put(Rewards.Kind.OTHER, Math.max(0, c.getInt("rewards.chances.everything-else", 1)));
        rewards.rebuild(c.getStringList("rewards.excluded-items"), settings.maxAmount(), weights);
        disabledWorlds.clear();
        for (String world : c.getStringList("disabled-worlds")) disabledWorlds.add(world.toLowerCase(Locale.ROOT));
    }

    QuestPool pool() { return pool; }

    QuestData data() { return data; }

    Rewards rewards() { return rewards; }

    Hud hud() { return hud; }

    Random random() { return random; }

    Settings settings() { return settings; }

    boolean worldDisabled(World world) {
        return world != null && disabledWorlds.contains(world.getName().toLowerCase(Locale.ROOT));
    }

    /** This player's quests, created and filled if needed. */
    PlayerQuests questsOf(Player player) {
        boolean isNew = data.get(player.getUniqueId()) == null;
        PlayerQuests quests = data.getOrCreate(player.getUniqueId(), player.getName());
        if (isNew) quests.setHud(settings.hudByDefault());
        if (!player.getName().equals(quests.name())) {
            quests.setName(player.getName());
            data.markDirty();
        }
        if (quests.fill(pool, random)) data.markDirty();
        return quests;
    }

    // ---- progress and rewards ----------------------------------------------------------------

    /** Something happened that might move this player's quests along. */
    void progress(Player player, Trigger trigger, String key, int amount) {
        if (amount <= 0 || !player.hasPermission("questing.use")) return;
        GameMode mode = player.getGameMode();
        if (!settings.countCreative() && (mode == GameMode.CREATIVE || mode == GameMode.SPECTATOR)) return;
        if (worldDisabled(player.getWorld())) return;
        PlayerQuests quests = data.get(player.getUniqueId());
        if (quests == null) return;

        PlayerQuests.Progress result = quests.apply(trigger, key, amount);
        if (!result.any()) return;
        data.markDirty();

        for (int slot : result.advanced()) {
            if (result.finished().contains(slot)) continue;
            Quest quest = quests.slot(slot);
            // A stroll moves one block at a time, so only show its progress every 25 blocks.
            if (settings.progressMessages() && (trigger != Trigger.WALK || quest.progress() % 25 == 0)) {
                String color = Text.SLOT_COLORS[slot % Text.SLOT_COLORS.length];
                player.sendActionBar(Text.mm("<color:" + color + ">" + quest.template().icon() + "</color> <white>"
                        + Text.esc(quest.text()) + "</white>  " + Text.bar(quest.progress(), quest.goal(), 8, color)
                        + " <gray>" + quest.progress() + "/" + quest.goal()));
            }
        }
        for (int slot : result.finished()) complete(player, quests, slot);
        hud.refresh(player, quests);
    }

    /** Hands out the reward for a finished quest and puts a new quest in its place. */
    void complete(Player player, PlayerQuests quests, int slot) {
        Quest done = quests.slot(slot);
        quests.setCompleted(quests.completed() + 1);
        quests.replace(slot, pool, random);
        data.markDirty();

        ItemStack reward = rewards.roll(random);
        give(player, reward);
        if (settings.bonusXp() > 0) player.giveExp(settings.bonusXp());

        Component rewardName = Component.translatable(reward.getType().translationKey())
                .hoverEvent(reward.asHoverEvent());
        player.sendMessage(MiniMessage.miniMessage().deserialize(
                Text.PREFIX + "<color:" + Text.PINK + ">✿</color> <white>Quest complete!</white> <gray>"
                        + Text.esc(done.text()) + "</gray>\n"
                        + "<color:" + Text.BUTTER + ">  ★ You got " + reward.getAmount() + "× <reward>!</color> "
                        + "<dark_gray>(hover to see it)</dark_gray>",
                Placeholder.component("reward", rewardName)));
        player.sendActionBar(Text.mm("<color:" + Text.PINK + ">✿ Quest complete! ✿</color>"));

        Location at = player.getLocation();
        sound(player, "entity.player.levelup", 0.6f, 1.6f);
        sound(player, "block.note_block.chime", 0.9f, 1.4f);
        player.getWorld().spawnParticle(Particle.HEART, at.clone().add(0, 2.1, 0), 5, 0.4, 0.2, 0.4, 0);
        player.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, at.clone().add(0, 1, 0), 12, 0.5, 0.6, 0.5, 0);

        int every = settings.announceEvery();
        if (every > 0 && quests.completed() % every == 0) {
            Bukkit.broadcast(Text.mm(Text.PREFIX + "<color:" + Text.BUTTER + ">★</color> <white>" + Text.esc(player.getName())
                    + "</white> <gray>just finished their</gray> <color:" + Text.PINK + "><bold>"
                    + Text.ordinal(quests.completed()) + "</bold></color> <gray>quest!</gray>"));
        }
    }

    /** Puts an item in the player's inventory, or at their feet if it's full. */
    static void give(Player player, ItemStack item) {
        Map<Integer, ItemStack> leftover = player.getInventory().addItem(item);
        for (ItemStack rest : leftover.values()) {
            player.getWorld().dropItem(player.getLocation(), rest);
        }
    }

    static void sound(Player player, String key, float volume, float pitch) {
        player.playSound(Sound.sound(Key.key(key), Sound.Source.PLAYER, volume, pitch));
    }

    void tell(org.bukkit.command.CommandSender sender, String miniMessage) {
        sender.sendMessage(Text.mm(Text.PREFIX + miniMessage));
    }

    // ---- persistence -------------------------------------------------------------------------

    File dataFile() { return new File(getDataFolder(), "data.yml"); }

    void save(boolean async) {
        if (!data.dirty()) return;
        String contents = data.saveToString();
        data.markClean();
        File file = dataFile();
        Runnable write = () -> {
            try {
                QuestData.write(file, contents);
            } catch (IOException e) {
                getLogger().severe("Could not save data.yml: " + e);
                data.markDirty();
            }
        };
        if (async) Bukkit.getScheduler().runTaskAsynchronously(this, write);
        else write.run();
    }
}
