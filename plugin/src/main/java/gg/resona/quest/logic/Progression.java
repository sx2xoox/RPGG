package gg.resona.quest.logic;

import gg.resona.quest.data.ActiveQuest;
import gg.resona.quest.model.Objective;
import gg.resona.quest.model.QuestDef;
import gg.resona.quest.model.Stage;

/** Stage and objective bookkeeping of an accepted quest. Pure. */
public final class Progression {

    private Progression() {
    }

    public static Stage stage(QuestDef d, ActiveQuest a) {
        return d.stage(a.stage);
    }

    public static boolean done(Stage st, ActiveQuest a, int index) {
        return a.get(index) >= st.objectives().get(index).count();
    }

    /** True when the objective can take progress now (ordered stages: every earlier objective is done). */
    public static boolean open(Stage st, ActiveQuest a, int index) {
        if (done(st, a, index)) return false;
        if (!st.ordered()) return true;
        for (int i = 0; i < index; i++) if (!done(st, a, i)) return false;
        return true;
    }

    public static boolean stageDone(Stage st, ActiveQuest a) {
        for (int i = 0; i < st.objectives().size(); i++) if (!done(st, a, i)) return false;
        return true;
    }

    /** First unfinished objective of the stage, -1 when all are done. */
    public static int current(Stage st, ActiveQuest a) {
        for (int i = 0; i < st.objectives().size(); i++) if (!done(st, a, i)) return i;
        return -1;
    }

    /** Adds progress to an open objective; returns what was added after clamping (0 = nothing changed). */
    public static int add(Stage st, ActiveQuest a, int index, int amount) {
        if (amount <= 0 || !open(st, a, index)) return 0;
        Objective o = st.objectives().get(index);
        int before = a.get(index);
        int after = (int) Math.min(o.count(), (long) before + amount);
        a.set(index, after);
        return after - before;
    }

    /**
     * Sets an inventory-counted objective to what the player holds (may go down when items leave the inventory).
     * Ordered stages keep a later objective at 0 until the earlier ones are done. Returns true when it changed.
     */
    public static boolean setHeld(Stage st, ActiveQuest a, int index, int held) {
        Objective o = st.objectives().get(index);
        int value = Math.clamp(held, 0, o.count());
        if (st.ordered()) {
            for (int i = 0; i < index; i++) {
                if (!done(st, a, i)) {
                    value = 0;
                    break;
                }
            }
        }
        if (a.get(index) == value) return false;
        a.set(index, value);
        return true;
    }

    public static boolean lastStage(QuestDef d, ActiveQuest a) {
        return a.stage >= d.stages().size() - 1;
    }

    /** Every stage is complete: the quest waits for its turn-in. */
    public static boolean ready(QuestDef d, ActiveQuest a) {
        return lastStage(d, a) && stageDone(stage(d, a), a);
    }

    /**
     * Moves to the next stage when the current one is done and is not the last. Returns true when the stage changed
     * (counters of the new stage start at 0).
     */
    public static boolean advance(QuestDef d, ActiveQuest a) {
        if (lastStage(d, a) || !stageDone(stage(d, a), a)) return false;
        a.stage++;
        a.resetProgress(stage(d, a).objectives().size());
        return true;
    }

    /** Journal step numbers: the current stage and the total, counting only stages the player will actually play. */
    public record Step(int current, int total) {
    }

    /**
     * Step numbers for the journal, leaving out conditional stages the player's choices ruled out
     * ({@code skipped} by stage index). A quest resting on a ruled-out final branch counts as its last step.
     */
    public static Step visibleStep(QuestDef d, ActiveQuest a, java.util.function.IntPredicate skipped) {
        int total = 0;
        int current = 0;
        for (int i = 0; i < d.stages().size(); i++) {
            if (skipped.test(i)) continue;
            total++;
            if (i <= a.stage) current = total;
        }
        return new Step(Math.max(1, current), Math.max(1, total));
    }

    /** Overall progress 0..1 (finished stages count whole, the current one by its counters). */
    public static double fraction(QuestDef d, ActiveQuest a) {
        return fraction(d, a, i -> false);
    }

    /** As {@link #fraction(QuestDef, ActiveQuest)}, leaving ruled-out conditional stages out of both sides. */
    public static double fraction(QuestDef d, ActiveQuest a, java.util.function.IntPredicate skipped) {
        int total = 0;
        int finished = 0;
        for (int i = 0; i < d.stages().size(); i++) {
            if (skipped.test(i)) continue;
            total++;
            if (i < a.stage) finished++;
        }
        if (total == 0) return 1;
        double cur = 0;
        if (!skipped.test(Math.clamp(a.stage, 0, d.stages().size() - 1))) {
            Stage st = stage(d, a);
            int n = st.objectives().size();
            for (int i = 0; i < n; i++) cur += Math.min(1.0, a.get(i) / (double) st.objectives().get(i).count());
            cur = n == 0 ? 1 : cur / n;
        }
        return Math.clamp((finished + cur) / total, 0, 1);
    }
}
