package net.kalob.Questing;

/** A quest a player is working on: which kind, how many are needed, and how far along they are. */
final class Quest {

    private final QuestTemplate template;
    private final int goal;
    private int progress;

    Quest(QuestTemplate template, int goal, int progress) {
        this.template = template;
        this.goal = Math.max(1, goal);
        this.progress = Math.max(0, Math.min(this.goal, progress));
    }

    QuestTemplate template() { return template; }

    int goal() { return goal; }

    int progress() { return progress; }

    boolean done() { return progress >= goal; }

    /** Adds progress and says whether the quest is now finished. */
    boolean add(int amount) {
        progress = Math.min(goal, progress + Math.max(0, amount));
        return done();
    }

    String text() { return template.describe(goal); }
}
