package gg.resona.tutorial.model;

import java.util.Locale;

/**
 * Tutorial rewards. Each is granted once per character (ledger in the character data). A reward is due once the
 * tutorial has reached {@link #dueAt()} in canonical order (whether or not that step is in the plan), and every
 * reward is due when the tutorial is completed; a skipped tutorial grants the rewards configured {@code on-skip}.
 */
public enum RewardKey {
    /** Starter gold, on reaching the class step. */
    STARTER(StepId.CLASS),
    /** Experience up to level 2 (attribute points for the growth step), once training is over. */
    TRAINING(StepId.GROWTH),
    /** The accessory to equip in the growth step. */
    EQUIP(StepId.GROWTH),
    /** Completion bonus. */
    COMPLETE(null);

    private final StepId dueAt;

    RewardKey(StepId dueAt) {
        this.dueAt = dueAt;
    }

    /** First step at which the reward is due; null = only on completion. */
    public StepId dueAt() {
        return dueAt;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
