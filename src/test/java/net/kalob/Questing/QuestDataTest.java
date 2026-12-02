package net.kalob.Questing;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class QuestDataTest {

    private final QuestPool pool = QuestPool.standard();

    @Test
    void roundTrip() throws Exception {
        QuestData data = new QuestData();
        UUID id = UUID.randomUUID();
        PlayerQuests p = data.getOrCreate(id, "Kendra");
        p.fill(pool, new Random(3));
        p.slot(2).add(1);
        p.setCompleted(7);
        p.setHud(true);

        QuestData copy = new QuestData();
        List<String> warnings = copy.loadFromString(data.saveToString(), pool);
        assertTrue(warnings.isEmpty(), warnings.toString());
        PlayerQuests q = copy.get(id);
        assertEquals("Kendra", q.name());
        assertEquals(7, q.completed());
        assertTrue(q.hud());
        for (int i = 0; i < 3; i++) {
            assertSame(p.slot(i).template(), q.slot(i).template());
            assertEquals(p.slot(i).goal(), q.slot(i).goal());
            assertEquals(p.slot(i).progress(), q.slot(i).progress());
        }
        assertFalse(copy.dirty());
    }

    @Test
    void questsThatNoLongerExistAreDropped() throws Exception {
        UUID id = UUID.randomUUID();
        String yml = "players:\n  " + id + ":\n    name: Kalob\n    completed: 2\n    quests:\n"
                + "      0: {id: gone_forever, goal: 3, progress: 1}\n"
                + "      1: {id: fishing, goal: 4, progress: 2}\n";
        QuestData data = new QuestData();
        List<String> warnings = data.loadFromString(yml, pool);
        assertEquals(1, warnings.size());
        PlayerQuests p = data.get(id);
        assertNull(p.slot(0));
        assertEquals(2, p.slot(1).progress());
        assertTrue(p.fill(pool, new Random()));
        assertNotNull(p.slot(0));
        assertNotNull(p.slot(2));
    }

    @Test
    void leaderboardOrder() {
        QuestData data = new QuestData();
        data.getOrCreate(UUID.randomUUID(), "Kalob").setCompleted(5);
        data.getOrCreate(UUID.randomUUID(), "Kendra").setCompleted(9);
        data.getOrCreate(UUID.randomUUID(), "Newbie").setCompleted(0);
        data.getOrCreate(UUID.randomUUID(), "Alex").setCompleted(5);
        List<String> names = data.leaderboard().stream().map(PlayerQuests::name).toList();
        assertEquals(List.of("Kendra", "Alex", "Kalob"), names);
    }
}
