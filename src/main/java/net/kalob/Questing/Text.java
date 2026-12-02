package net.kalob.Questing;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

import java.util.Locale;

/** Chat text helpers and the cozy colour palette. */
final class Text {

    static final String PINK = "#f4a7b9";
    static final String MINT = "#a8e6cf";
    static final String LAVENDER = "#c9b6e4";
    static final String BUTTER = "#fff1a8";
    static final String PEACH = "#ffd3b6";

    /** One colour per quest slot. */
    static final String[] SLOT_COLORS = {PINK, MINT, LAVENDER};

    static final String PREFIX = "<color:" + PINK + "><bold>Quests</bold></color> <dark_gray>»</dark_gray> ";
    private static final MiniMessage MM = MiniMessage.miniMessage();

    private Text() {}

    static Component mm(String miniMessage) {
        return MM.deserialize(miniMessage).decoration(TextDecoration.ITALIC, false);
    }

    static String esc(String text) {
        return MM.escapeTags(text == null ? "" : text);
    }

    static String plain(Component component) {
        return component == null ? "" : PlainTextComponentSerializer.plainText().serialize(component);
    }

    /** A little progress bar, e.g. ■■■■□□□□ in the slot's colour. */
    static String bar(int progress, int goal, int segments, String color) {
        int filled = goal <= 0 ? segments : (int) Math.floor((double) Math.min(progress, goal) * segments / goal);
        if (progress > 0 && filled == 0) filled = 1;
        StringBuilder out = new StringBuilder();
        out.append("<color:").append(color).append('>').append("■".repeat(filled)).append("</color>");
        out.append("<dark_gray>").append("■".repeat(segments - filled)).append("</dark_gray>");
        return out.toString();
    }

    /** "COOKED_SALMON" -> "Cooked Salmon" */
    static String itemName(String material) {
        StringBuilder out = new StringBuilder();
        for (String word : material.toLowerCase(Locale.ROOT).split("_")) {
            if (word.isEmpty()) continue;
            if (!out.isEmpty()) out.append(' ');
            out.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return out.toString();
    }

    /** 1 -> "1st", 22 -> "22nd", 13 -> "13th" */
    static String ordinal(int n) {
        int mod100 = n % 100;
        if (mod100 >= 11 && mod100 <= 13) return n + "th";
        return switch (n % 10) {
            case 1 -> n + "st";
            case 2 -> n + "nd";
            case 3 -> n + "rd";
            default -> n + "th";
        };
    }
}
