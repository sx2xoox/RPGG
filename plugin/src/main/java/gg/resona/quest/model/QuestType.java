package gg.resona.quest.model;

import java.util.Locale;

/** What kind of quest an entry is; decides the journal tab and how it repeats. */
public enum QuestType {
    MAIN(Tab.MAIN),
    TUTORIAL(Tab.MAIN),
    SIDE(Tab.SIDE),
    DAILY_BOUNTY(Tab.BOUNTY),
    WEEKLY_BOUNTY(Tab.BOUNTY);

    /** Journal tabs (spine 4, 13, 22, 31, 40). */
    public enum Tab {
        MAIN, SIDE, BOUNTY, COMPLETED, AVAILABLE;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private final Tab tab;

    QuestType(Tab tab) {
        this.tab = tab;
    }

    public Tab tab() {
        return tab;
    }

    public boolean bounty() {
        return this == DAILY_BOUNTY || this == WEEKLY_BOUNTY;
    }

    /** Main-story quest: marked as such everywhere it is shown outside the journal tab (tracker, NPC, compass). */
    public boolean mainStory() {
        return this == MAIN;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
