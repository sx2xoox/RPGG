package gg.resona.tutorial.data;

import gg.resona.tutorial.model.StepId;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Character data {@code tutorial.state} (Gson). Fields are only ever added; unknown enum names read as null and are
 * normalised by {@link #normalize()}.
 */
public final class TutorialData {

    public int version = 1;
    /** Created while the tutorial module was running: gets the offer dialog automatically. */
    public boolean eligible;
    public Status status;
    /** Current step while {@link Status#ACTIVE}. */
    public StepId step;
    /** Partial counts of the current step's objectives (cleared on every step change). */
    public Map<String, Integer> progress = new HashMap<>();
    /** Completed objective ids. */
    public Set<String> done = new HashSet<>();
    /** Claimed {@link gg.resona.tutorial.model.RewardKey} ids. Never cleared, not even by an admin reset. */
    public Set<String> rewards = new HashSet<>();
    /** Contextual tips already shown. */
    public Set<String> tips = new HashSet<>();
    /** Uid of the accessory handed out for the growth step. */
    public String equipUid;
    /** How often the offer dialog was shown. */
    public int offers;
    public long startedAt;
    public long finishedAt;
    public long stepStartedAt;

    public Status status() {
        return status == null ? Status.NONE : status;
    }

    public int count(String objective) {
        if (done.contains(objective)) return Integer.MAX_VALUE;
        Integer n = progress.get(objective);
        return n == null ? 0 : n;
    }

    /** Repairs nulls left by hand-edited or older JSON. */
    public TutorialData normalize() {
        if (progress == null) progress = new HashMap<>();
        if (done == null) done = new HashSet<>();
        if (rewards == null) rewards = new HashSet<>();
        if (tips == null) tips = new HashSet<>();
        if (status == null) status = Status.NONE;
        if (status != Status.ACTIVE) step = null;
        return this;
    }
}
