package net.kalob.Questing;

import org.junit.jupiter.api.Test;

import java.util.Random;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class HudTest {

    @Test
    void sidebarIsSmall() {
        PlayerQuests p = new PlayerQuests(UUID.randomUUID(), "T");
        p.fill(QuestPool.standard(), new Random(2));
        p.setCompleted(1);
        var lines = Hud.lines(p);
        assertEquals(4, lines.size());
        assertTrue(lines.getLast().contains("1 done"));
        for (int i = 0; i < 3; i++) {
            String plain = Text.plain(Text.mm(lines.get(i)));
            assertTrue(plain.length() <= 23, "sidebar line too wide: " + plain);
        }
        for (String line : lines) assertDoesNotThrow(() -> Text.mm(line));
    }

    @Test
    void progressBar() {
        String plain = Text.plain(Text.mm(Text.bar(4, 12, 8, Text.PINK)));
        assertEquals("■■■■■■■■", plain);
        assertTrue(Text.bar(0, 12, 8, Text.PINK).startsWith("<color:" + Text.PINK + "></color>"));
        assertTrue(Text.bar(1, 100, 8, Text.PINK).contains(">■</color>"), "any progress shows at least one segment");
        assertTrue(Text.bar(12, 12, 8, Text.PINK).contains("<dark_gray></dark_gray>"));
    }

    @Test
    void ordinals() {
        assertEquals("1st", Text.ordinal(1));
        assertEquals("12th", Text.ordinal(12));
        assertEquals("22nd", Text.ordinal(22));
        assertEquals("103rd", Text.ordinal(103));
        assertEquals("25th", Text.ordinal(25));
    }
}
