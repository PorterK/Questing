package net.kalob.Questing;

/** The kinds of things a player can do that move a quest forward. */
enum Trigger {
    FISH,
    HARVEST,
    BREAK,
    PLACE,
    KILL,
    KILL_MONSTER,
    BREED,
    SHEAR,
    EAT,
    CRAFT,
    COOK,
    TAME,
    TRADE,
    WALK,
    SLEEP;

    /** Triggers in the same family aren't handed out side by side, so the three quests feel different. */
    Trigger family() {
        return this == KILL_MONSTER ? KILL : this;
    }
}
