package gg.resona.quest.model;

import java.util.List;
import java.util.Map;
import java.util.function.ToIntFunction;

/**
 * When a stage applies ({@code stages[].when}). A stage whose condition fails when the quest reaches it is skipped:
 * its objectives count as done, nothing is announced and nothing is consumed. Two stages in a row with opposite
 * conditions make a branch. docs/modules/diversity_activities.md §1.
 *
 * @param flags   dialogue flag → required value (exact match)
 * @param noFlags dialogue flags that must be unset (0)
 */
public record StageCondition(Map<String, Integer> flags, List<String> noFlags) {

    public StageCondition {
        flags = Map.copyOf(flags);
        noFlags = List.copyOf(noFlags);
    }

    public boolean isEmpty() {
        return flags.isEmpty() && noFlags.isEmpty();
    }

    /** True when every flag has its value and every no-flag is 0. */
    public boolean test(ToIntFunction<String> flag) {
        for (Map.Entry<String, Integer> e : flags.entrySet()) {
            if (flag.applyAsInt(e.getKey()) != e.getValue()) return false;
        }
        for (String k : noFlags) if (flag.applyAsInt(k) != 0) return false;
        return true;
    }
}
