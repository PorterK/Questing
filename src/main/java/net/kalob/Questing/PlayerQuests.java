package net.kalob.Questing;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/** One player's three quests, how many they've finished in total, and whether the sidebar is showing. */
final class PlayerQuests {

    static final int SLOTS = 3;

    private final UUID id;
    private String name;
    private int completed;
    private boolean hud;
    private final Quest[] slots = new Quest[SLOTS];

    PlayerQuests(UUID id, String name) {
        this.id = id;
        this.name = name;
    }

    UUID id() { return id; }

    String name() { return name; }

    void setName(String name) { if (name != null && !name.isBlank()) this.name = name; }

    int completed() { return completed; }

    void setCompleted(int completed) { this.completed = Math.max(0, completed); }

    boolean hud() { return hud; }

    void setHud(boolean hud) { this.hud = hud; }

    Quest slot(int i) { return slots[i]; }

    void setSlot(int i, Quest quest) { slots[i] = quest; }

    /** Fills any empty slots with new quests. Returns whether anything changed. */
    boolean fill(QuestPool pool, Random random) {
        boolean changed = false;
        for (int i = 0; i < SLOTS; i++) {
            if (slots[i] == null) {
                slots[i] = rollFor(i, pool, random, Set.of());
                changed = true;
            }
        }
        return changed;
    }

    /** Swaps the quest in one slot for a new one (different from what was there). */
    void replace(int slot, QuestPool pool, Random random) {
        Set<String> avoid = new HashSet<>();
        if (slots[slot] != null) avoid.add(slots[slot].template().id());
        slots[slot] = null;
        slots[slot] = rollFor(slot, pool, random, avoid);
    }

    /** Throws away all three quests and rolls three fresh ones, avoiding the old ones where possible. */
    void refreshAll(QuestPool pool, Random random) {
        Set<String> old = new HashSet<>();
        for (int i = 0; i < SLOTS; i++) {
            if (slots[i] != null) old.add(slots[i].template().id());
            slots[i] = null;
        }
        for (int i = 0; i < SLOTS; i++) slots[i] = rollFor(i, pool, random, old);
    }

    private Quest rollFor(int slot, QuestPool pool, Random random, Set<String> alsoAvoid) {
        Set<String> ids = new HashSet<>(alsoAvoid);
        List<Trigger> triggers = new ArrayList<>();
        for (int i = 0; i < SLOTS; i++) {
            if (i != slot && slots[i] != null) {
                ids.add(slots[i].template().id());
                triggers.add(slots[i].template().trigger());
            }
        }
        return pool.roll(random, ids, triggers);
    }

    /** What happened when the player did something. */
    record Progress(List<Integer> advanced, List<Integer> finished) {
        boolean any() { return !advanced.isEmpty(); }
    }

    /** Adds progress to every quest that counts this action. Doesn't replace finished quests. */
    Progress apply(Trigger trigger, String key, int amount) {
        List<Integer> advanced = new ArrayList<>();
        List<Integer> finished = new ArrayList<>();
        if (amount <= 0) return new Progress(advanced, finished);
        for (int i = 0; i < SLOTS; i++) {
            Quest quest = slots[i];
            if (quest == null || quest.done()) continue;
            if (quest.template().trigger() != trigger || !quest.template().matches(key)) continue;
            advanced.add(i);
            if (quest.add(amount)) finished.add(i);
        }
        return new Progress(advanced, finished);
    }
}
