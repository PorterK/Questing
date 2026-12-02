package net.kalob.Questing;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** Everyone's quests, saved in plugins/Questing/data.yml. */
final class QuestData {

    private final Map<UUID, PlayerQuests> players = new HashMap<>();
    private boolean dirty;

    PlayerQuests get(UUID id) { return players.get(id); }

    PlayerQuests getOrCreate(UUID id, String name) {
        PlayerQuests p = players.get(id);
        if (p == null) {
            p = new PlayerQuests(id, name);
            players.put(id, p);
            dirty = true;
        }
        return p;
    }

    Collection<PlayerQuests> all() { return players.values(); }

    void markDirty() { dirty = true; }

    boolean dirty() { return dirty; }

    void markClean() { dirty = false; }

    /** Players with at least one finished quest, most first (ties by name). */
    List<PlayerQuests> leaderboard() {
        List<PlayerQuests> list = new ArrayList<>();
        for (PlayerQuests p : players.values()) if (p.completed() > 0) list.add(p);
        list.sort(Comparator.comparingInt(PlayerQuests::completed).reversed()
                .thenComparing(p -> p.name() == null ? "" : p.name().toLowerCase(Locale.ROOT)));
        return list;
    }

    // ---- saving and loading ------------------------------------------------------------------

    String saveToString() {
        YamlConfiguration yml = new YamlConfiguration();
        for (PlayerQuests p : players.values()) {
            String base = "players." + p.id();
            yml.set(base + ".name", p.name());
            yml.set(base + ".completed", p.completed());
            yml.set(base + ".show-on-screen", p.hud());
            for (int i = 0; i < PlayerQuests.SLOTS; i++) {
                Quest q = p.slot(i);
                if (q == null) continue;
                String s = base + ".quests." + i;
                yml.set(s + ".id", q.template().id());
                yml.set(s + ".goal", q.goal());
                yml.set(s + ".progress", q.progress());
            }
        }
        return yml.saveToString();
    }

    /** Loads saved quests. Quests that no longer exist are left empty (and refilled later). Returns warnings. */
    List<String> loadFromString(String contents, QuestPool pool) throws InvalidConfigurationException {
        List<String> warnings = new ArrayList<>();
        YamlConfiguration yml = new YamlConfiguration();
        yml.loadFromString(contents);
        players.clear();
        ConfigurationSection section = yml.getConfigurationSection("players");
        if (section != null) {
            for (String key : section.getKeys(false)) {
                UUID id;
                try {
                    id = UUID.fromString(key);
                } catch (IllegalArgumentException e) {
                    warnings.add("Skipping player with a bad id: " + key);
                    continue;
                }
                ConfigurationSection ps = section.getConfigurationSection(key);
                if (ps == null) continue;
                PlayerQuests p = new PlayerQuests(id, ps.getString("name", key.substring(0, 8)));
                p.setCompleted(ps.getInt("completed", 0));
                p.setHud(ps.getBoolean("show-on-screen", false));
                for (int i = 0; i < PlayerQuests.SLOTS; i++) {
                    ConfigurationSection qs = ps.getConfigurationSection("quests." + i);
                    if (qs == null) continue;
                    QuestTemplate template = pool.get(qs.getString("id", ""));
                    if (template == null) {
                        warnings.add(p.name() + " had a quest that no longer exists (" + qs.getString("id") + "), giving them a new one");
                        continue;
                    }
                    p.setSlot(i, new Quest(template, qs.getInt("goal", template.min()), qs.getInt("progress", 0)));
                }
                players.put(id, p);
            }
        }
        dirty = false;
        return warnings;
    }

    List<String> load(File file, QuestPool pool) throws IOException, InvalidConfigurationException {
        if (!file.exists()) return List.of();
        return loadFromString(Files.readString(file.toPath(), StandardCharsets.UTF_8), pool);
    }

    static void write(File file, String contents) throws IOException {
        Path target = file.toPath();
        Files.createDirectories(target.getParent());
        Path temp = target.resolveSibling(file.getName() + ".tmp");
        Files.writeString(temp, contents, StandardCharsets.UTF_8);
        try {
            Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException atomicFailed) {
            Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
