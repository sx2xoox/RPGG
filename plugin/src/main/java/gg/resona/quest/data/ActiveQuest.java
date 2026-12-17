package gg.resona.quest.data;

import java.util.ArrayList;
import java.util.List;

/** An accepted quest: its stage and one counter per objective of that stage. */
public final class ActiveQuest {
    public String quest = "";
    public int stage;
    public List<Integer> progress = new ArrayList<>();
    public long acceptedAt;
    /** Epoch millis the quest fails at, 0 = no time limit. */
    public long deadline;
    /** Bounties: the reset period they were offered in (see {@code ResetSchedule}); 0 for quests. */
    public long period;
    /** Level the quest was accepted at (bounty reward scaling). */
    public int level;

    public ActiveQuest() {
    }

    public ActiveQuest(String quest, int objectives, long now, int level) {
        this.quest = quest;
        this.acceptedAt = now;
        this.level = level;
        resetProgress(objectives);
    }

    public void resetProgress(int objectives) {
        progress = new ArrayList<>(objectives);
        for (int i = 0; i < objectives; i++) progress.add(0);
    }

    public int get(int index) {
        return index >= 0 && index < progress.size() && progress.get(index) != null ? progress.get(index) : 0;
    }

    public void set(int index, int value) {
        while (progress.size() <= index) progress.add(0);
        progress.set(index, Math.max(0, value));
    }
}
