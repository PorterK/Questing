package net.kalob.Questing;

import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** /quests [on|off|swap <1-3>|refresh|leaderboard|help|reload] */
final class QuestCommand implements TabExecutor {

    private static final List<String> SUBCOMMANDS = List.of("on", "off", "swap", "refresh", "leaderboard", "help");

    private final QuestingPlugin plugin;

    QuestCommand(QuestingPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String sub = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "leaderboard", "top", "lb" -> leaderboard(sender);
            case "help", "?" -> help(sender);
            case "reload" -> {
                if (!sender.hasPermission("questing.admin")) {
                    plugin.tell(sender, "<red>Only admins can reload Questing.");
                    return true;
                }
                plugin.reload();
                for (PlayerQuests quests : plugin.data().all()) {
                    Player online = plugin.getServer().getPlayer(quests.id());
                    if (online != null) plugin.hud().refresh(online, quests);
                }
                plugin.tell(sender, "<green>Reloaded! " + plugin.rewards().size() + " possible rewards.");
            }
            default -> {
                if (!(sender instanceof Player player)) {
                    plugin.tell(sender, "<gray>Only players have quests. Try <white>/quests leaderboard</white>.");
                    return true;
                }
                if (!player.hasPermission("questing.use")) {
                    plugin.tell(player, "<red>You can't do quests here.");
                    return true;
                }
                PlayerQuests quests = plugin.questsOf(player);
                switch (sub) {
                    case "" , "list" -> list(player, quests);
                    case "on", "show" -> {
                        quests.setHud(true);
                        plugin.data().markDirty();
                        plugin.hud().show(player, quests);
                        plugin.tell(player, "<gray>Your quests are on screen. <white>/quests off</white> hides them.");
                    }
                    case "off", "hide" -> {
                        quests.setHud(false);
                        plugin.data().markDirty();
                        plugin.hud().hide(player);
                        plugin.tell(player, "<gray>Quests hidden. They still count while you play! <white>/quests on</white> brings them back.");
                    }
                    case "swap", "skip" -> swap(player, quests, args);
                    case "refresh", "new", "reroll" -> {
                        quests.refreshAll(plugin.pool(), plugin.random());
                        plugin.data().markDirty();
                        plugin.hud().refresh(player, quests);
                        QuestingPlugin.sound(player, "item.book.page_turn", 1f, 1.2f);
                        plugin.tell(player, "<color:" + Text.PINK + ">✿</color> <white>Fresh quests!</white>");
                        list(player, quests);
                    }
                    default -> help(player);
                }
            }
        }
        return true;
    }

    /** Swaps one quest for a new one: /quests swap 2 (or by clicking it in /quests). */
    private void swap(Player player, PlayerQuests quests, String[] args) {
        int slot = -1;
        if (args.length >= 2) {
            try {
                slot = Integer.parseInt(args[1]) - 1;
            } catch (NumberFormatException ignored) {
                // handled below
            }
        }
        if (slot < 0 || slot >= PlayerQuests.SLOTS) {
            plugin.tell(player, "<gray>Which one? <white>/quests swap 1</white>, <white>2</white> or <white>3</white>, or click a quest in <white>/quests</white>.");
            return;
        }
        Quest old = quests.slot(slot);
        quests.replace(slot, plugin.pool(), plugin.random());
        plugin.data().markDirty();
        plugin.hud().refresh(player, quests);
        QuestingPlugin.sound(player, "item.book.page_turn", 1f, 1.3f);
        Quest fresh = quests.slot(slot);
        String color = Text.SLOT_COLORS[slot % Text.SLOT_COLORS.length];
        plugin.tell(player, "<gray>Swapped" + (old == null ? "" : " <white>" + Text.esc(old.text()) + "</white>")
                + " for</gray> <color:" + color + ">" + fresh.template().icon() + "</color> <white>" + Text.esc(fresh.text()) + "</white>"
                + " <click:run_command:'/quests'><hover:show_text:'See all your quests'><dark_gray>[back to list]</dark_gray></hover></click>");
    }

    private void list(Player player, PlayerQuests quests) {
        StringBuilder out = new StringBuilder();
        out.append("<color:").append(Text.PINK).append("><bold>✿ Your Quests ✿</bold></color>");
        for (int i = 0; i < PlayerQuests.SLOTS; i++) {
            Quest quest = quests.slot(i);
            if (quest == null) continue;
            String color = Text.SLOT_COLORS[i % Text.SLOT_COLORS.length];
            String hover = "Click to swap this quest for a new one"
                    + (quest.progress() > 0 ? "<newline><red>You'll lose the " + quest.progress() + "/" + quest.goal() + " progress on it</red>" : "");
            out.append("\n <click:run_command:'/quests swap ").append(i + 1).append("'><hover:show_text:\"")
                    .append(hover).append("\"><dark_gray>").append(i + 1).append(".</dark_gray> <color:")
                    .append(color).append('>').append(quest.template().icon()).append("</color> <white>")
                    .append(Text.esc(quest.text())).append("</white> ")
                    .append(Text.bar(quest.progress(), quest.goal(), 8, color))
                    .append(" <gray>").append(quest.progress()).append('/').append(quest.goal()).append("</gray> <color:")
                    .append(Text.PEACH).append(">⟳</color></hover></click>");
        }
        out.append("\n <color:").append(Text.BUTTER).append(">★</color> <gray>")
                .append(quests.completed()).append(" finished so far</gray> <dark_gray>· click a quest to swap it</dark_gray>");
        String toggle = quests.hud()
                ? "<click:run_command:'/quests off'><hover:show_text:'Hide the sidebar'><color:" + Text.LAVENDER + ">[Hide from screen]</color></hover></click>"
                : "<click:run_command:'/quests on'><hover:show_text:'Show your quests on the side of the screen'><color:" + Text.MINT + ">[Show on screen]</color></hover></click>";
        out.append("\n ").append(toggle)
                .append(" <click:run_command:'/quests refresh'><hover:show_text:'Swap all three for new quests'><color:")
                .append(Text.PEACH).append(">[Swap all 3]</color></hover></click>")
                .append(" <click:run_command:'/quests leaderboard'><hover:show_text:'Who has done the most quests?'><color:")
                .append(Text.BUTTER).append(">[Leaderboard]</color></hover></click>");
        player.sendMessage(Text.mm(out.toString()));
    }

    private void leaderboard(CommandSender sender) {
        List<PlayerQuests> board = plugin.data().leaderboard();
        StringBuilder out = new StringBuilder();
        out.append("<color:").append(Text.PINK).append("><bold>✿ Quest Leaderboard ✿</bold></color>");
        if (board.isEmpty()) {
            out.append("\n <gray>Nobody has finished a quest yet. Be the first!</gray>");
        }
        String[] medals = {"#ffd76a", "#d9d9e6", "#e0a370"};
        int rank = 0;
        int lastScore = -1;
        int mine = -1;
        for (int i = 0; i < board.size(); i++) {
            PlayerQuests p = board.get(i);
            if (p.completed() != lastScore) {
                rank = i + 1;
                lastScore = p.completed();
            }
            if (sender instanceof Player player && player.getUniqueId().equals(p.id())) mine = rank;
            if (i >= 10) continue;
            String star = rank <= 3 ? "<color:" + medals[rank - 1] + ">★</color>" : "<dark_gray>☆</dark_gray>";
            out.append("\n ").append(star).append(" <gray>").append(rank).append(".</gray> <white>")
                    .append(Text.esc(p.name())).append("</white> <dark_gray>—</dark_gray> <color:").append(Text.BUTTER).append('>')
                    .append(p.completed()).append("</color> <gray>quest").append(p.completed() == 1 ? "" : "s").append("</gray>");
        }
        if (sender instanceof Player player) {
            PlayerQuests me = plugin.data().get(player.getUniqueId());
            int done = me == null ? 0 : me.completed();
            if (mine > 10) out.append("\n <gray>You're <white>#").append(mine).append("</white> with ").append(done).append(" quests.</gray>");
            else if (mine == -1) out.append("\n <gray>Finish a quest to get on the board!</gray>");
        }
        sender.sendMessage(Text.mm(out.toString()));
    }

    private void help(CommandSender sender) {
        String c = "<color:" + Text.PINK + ">";
        sender.sendMessage(Text.mm(c + "<bold>✿ Questing ✿</bold></color>"
                + "\n <gray>You always have three quests. Finish one for a random surprise item, and a new quest takes its place!</gray>"
                + "\n " + c + "/quests</color> <gray>— see your quests</gray>"
                + "\n " + c + "/quests on</color> <gray>— show them on the side of your screen</gray>"
                + "\n " + c + "/quests off</color> <gray>— hide them (they still count)</gray>"
                + "\n " + c + "/quests swap \\<1-3></color> <gray>— swap just one quest (or click it in /quests)</gray>"
                + "\n " + c + "/quests refresh</color> <gray>— swap all three for new quests</gray>"
                + "\n " + c + "/quests leaderboard</color> <gray>— who has finished the most</gray>"));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 2 && args[0].equalsIgnoreCase("swap")) return List.of("1", "2", "3");
        if (args.length != 1) return List.of();
        List<String> options = new ArrayList<>(SUBCOMMANDS);
        if (sender.hasPermission("questing.admin")) options.add("reload");
        String typed = args[0].toLowerCase(Locale.ROOT);
        return options.stream().filter(o -> o.startsWith(typed)).toList();
    }
}
