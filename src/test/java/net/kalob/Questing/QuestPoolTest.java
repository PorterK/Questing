package net.kalob.Questing;

import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class QuestPoolTest {

    private final QuestPool pool = QuestPool.standard();

    @Test
    void thereArePlentyOfQuestsAndEveryTriggerIsUsed() {
        assertTrue(pool.templates().size() >= 30);
        Set<Trigger> used = new HashSet<>();
        for (QuestTemplate t : pool.templates()) used.add(t.trigger());
        for (Trigger t : Trigger.values()) assertTrue(used.contains(t), "no quest uses " + t);
    }

    @Test
    void textsReadNicely() {
        for (QuestTemplate t : pool.templates()) {
            assertTrue(t.min() >= 1 && t.max() >= t.min(), t.id());
            assertFalse(t.describe(t.max()).contains("{n}"), t.id());
            assertTrue(t.describe(1).length() <= 26, t.id() + " too long for the sidebar: " + t.describe(1));
            assertTrue(t.describe(t.max()).length() <= 26, t.id() + " too long for the sidebar: " + t.describe(t.max()));
        }
        for (QuestTemplate t : pool.templates()) {
            assertTrue(t.label().length() <= 15, t.id() + " sidebar name too long: " + t.label());
            assertFalse(t.label().contains("{n}"), t.id());
        }
        assertEquals("Chop logs", pool.get("chop_logs").label());
        assertEquals("Go fishing", pool.get("fishing").label());
        assertEquals("Chop 12 logs", pool.get("chop_logs").describe(12));
        assertEquals("Chop a log", pool.get("chop_logs").describe(1));
        assertEquals("Take a 150-block stroll", pool.get("stroll").describe(150));
    }

    @Test
    void matching() {
        QuestTemplate logs = pool.get("chop_logs");
        assertTrue(logs.matches("OAK_LOG"));
        assertTrue(logs.matches("CHERRY_LOG"));
        assertTrue(logs.matches("CRIMSON_STEM"));
        assertFalse(logs.matches("OAK_PLANKS"));
        assertFalse(logs.matches("MUSHROOM_STEM"));
        assertTrue(pool.get("pick_flowers").matches("PINK_TULIP"));
        assertFalse(pool.get("pick_flowers").matches("SHORT_GRASS"));
        assertTrue(pool.get("fishing").matches("ANYTHING"));
        assertTrue(pool.get("fishing").matches(""));
        assertFalse(pool.get("mine_iron").matches(""));
    }

    @RepeatedTest(50)
    void threeDifferentQuestsOfDifferentKinds() {
        PlayerQuests p = new PlayerQuests(UUID.randomUUID(), "T");
        p.fill(pool, new Random());
        Set<String> ids = new HashSet<>();
        Set<Trigger> families = new HashSet<>();
        for (int i = 0; i < PlayerQuests.SLOTS; i++) {
            Quest q = p.slot(i);
            assertNotNull(q);
            assertTrue(q.goal() >= q.template().min() || q.template().max() >= 100);
            ids.add(q.template().id());
            families.add(q.template().trigger().family());
        }
        assertEquals(3, ids.size());
        assertEquals(3, families.size());
    }

    @RepeatedTest(20)
    void refreshGivesAllNewQuests() {
        PlayerQuests p = new PlayerQuests(UUID.randomUUID(), "T");
        Random random = new Random();
        p.fill(pool, random);
        Set<String> before = new HashSet<>();
        for (int i = 0; i < 3; i++) before.add(p.slot(i).template().id());
        p.refreshAll(pool, random);
        for (int i = 0; i < 3; i++) assertFalse(before.contains(p.slot(i).template().id()));
    }

    @Test
    void finishingAndReplacing() {
        PlayerQuests p = new PlayerQuests(UUID.randomUUID(), "T");
        p.setSlot(0, new Quest(pool.get("fishing"), 3, 0));
        p.setSlot(1, new Quest(pool.get("mine_coal"), 4, 0));
        p.setSlot(2, new Quest(pool.get("defeat_monsters"), 5, 0));
        assertEquals(List.of(0), p.apply(Trigger.FISH, "COD", 2).advanced());
        assertTrue(p.apply(Trigger.FISH, "COD", 5).finished().contains(0));
        assertEquals(3, p.slot(0).progress(), "progress is capped at the goal");
        assertTrue(p.apply(Trigger.FISH, "COD", 1).advanced().isEmpty(), "a finished quest doesn't count again");
        assertTrue(p.apply(Trigger.BREAK, "DEEPSLATE_COAL_ORE", 1).advanced().contains(1));
        assertTrue(p.apply(Trigger.KILL, "ZOMBIE", 1).advanced().isEmpty(), "KILL isn't KILL_MONSTER");
        assertTrue(p.apply(Trigger.KILL_MONSTER, "ZOMBIE", 1).advanced().contains(2));
        p.replace(0, pool, new Random(4));
        assertNotEquals("fishing", p.slot(0).template().id());
        assertEquals(0, p.slot(0).progress());
    }

    @Test
    void longGoalsAreRound() {
        Random random = new Random(1);
        for (int i = 0; i < 200; i++) {
            assertEquals(0, QuestPool.goal(pool.get("stroll"), random) % 10);
        }
    }
}
