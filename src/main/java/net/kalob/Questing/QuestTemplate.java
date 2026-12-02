package net.kalob.Questing;

import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/**
 * One kind of quest, e.g. "Chop {n} logs". {@code names} and {@code suffixes} are
 * block, item or mob names (as in Material / EntityType) the quest counts; if both
 * are empty and there's no {@code extra} rule, anything of that trigger counts.
 */
record QuestTemplate(String id, Trigger trigger, String icon, String one, String many, int min, int max,
                     Set<String> names, List<String> suffixes, Predicate<String> extra, String label) {

    boolean countsAnything() {
        return names.isEmpty() && suffixes.isEmpty() && extra == null;
    }

    boolean matches(String key) {
        if (countsAnything()) return true;
        if (key == null || key.isEmpty()) return false;
        if (names.contains(key)) return true;
        for (String suffix : suffixes) {
            if (key.endsWith(suffix)) return true;
        }
        return extra != null && extra.test(key);
    }

    /** "Chop 12 logs" */
    String describe(int goal) {
        return (goal == 1 ? one : many).replace("{n}", Integer.toString(goal));
    }
}
