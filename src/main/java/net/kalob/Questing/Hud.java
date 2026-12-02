package net.kalob.Questing;

import io.papermc.paper.scoreboard.numbers.NumberFormat;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Score;
import org.bukkit.scoreboard.Scoreboard;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** The little quest list on the side of the screen (/quests on, /quests off). */
final class Hud {

    static final String OBJECTIVE = "questing";
    static final String TITLE = "<color:" + Text.PINK + "><bold>✿ Quests</bold></color>";

    private final Map<UUID, Scoreboard> boards = new HashMap<>();

    boolean showing(Player player) {
        Scoreboard board = boards.get(player.getUniqueId());
        return board != null && player.getScoreboard() == board;
    }

    void show(Player player, PlayerQuests quests) {
        Scoreboard board = boards.computeIfAbsent(player.getUniqueId(), id -> create());
        render(board, quests);
        if (player.getScoreboard() != board) player.setScoreboard(board);
    }

    void hide(Player player) {
        Scoreboard board = boards.remove(player.getUniqueId());
        if (board != null && player.getScoreboard() == board) {
            player.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
        }
    }

    /** Redraws the sidebar if this player has it open. */
    void refresh(Player player, PlayerQuests quests) {
        Scoreboard board = boards.get(player.getUniqueId());
        if (board != null) render(board, quests);
    }

    void forget(UUID player) {
        boards.remove(player);
    }

    void hideAll() {
        for (Player player : Bukkit.getOnlinePlayers()) hide(player);
        boards.clear();
    }

    static Scoreboard create() {
        Scoreboard board = Bukkit.getScoreboardManager().getNewScoreboard();
        Objective objective = board.registerNewObjective(OBJECTIVE, Criteria.DUMMY, Text.mm(TITLE));
        objective.setDisplaySlot(DisplaySlot.SIDEBAR);
        objective.numberFormat(NumberFormat.blank());
        return board;
    }

    static void render(Scoreboard board, PlayerQuests quests) {
        Objective objective = board.getObjective(OBJECTIVE);
        if (objective == null) return;
        List<String> lines = lines(quests);
        for (String entry : board.getEntries()) {
            int index = entry.startsWith("line") ? parse(entry.substring(4)) : -1;
            if (index < 0 || index >= lines.size()) board.resetScores(entry);
        }
        for (int i = 0; i < lines.size(); i++) {
            Score score = objective.getScore("line" + i);
            score.setScore(lines.size() - i);
            score.customName(Text.mm(lines.get(i)));
        }
    }

    private static int parse(String s) {
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /** The sidebar lines (MiniMessage), top to bottom: one short line per quest, then the total. */
    static List<String> lines(PlayerQuests quests) {
        List<String> lines = new ArrayList<>();
        for (int i = 0; i < PlayerQuests.SLOTS; i++) {
            String color = Text.SLOT_COLORS[i % Text.SLOT_COLORS.length];
            Quest quest = quests.slot(i);
            if (quest == null) {
                lines.add("<gray>…</gray>");
                continue;
            }
            lines.add("<color:" + color + ">" + quest.template().icon() + "</color> <white>"
                    + Text.esc(quest.template().label()) + "</white> <color:" + color + ">"
                    + quest.progress() + "/" + quest.goal() + "</color>");
        }
        lines.add("<color:" + Text.BUTTER + ">★</color> <gray>" + quests.completed() + " done</gray>");
        return lines;
    }
}
