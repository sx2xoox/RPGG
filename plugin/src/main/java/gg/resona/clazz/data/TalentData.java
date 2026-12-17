package gg.resona.clazz.data;

import java.util.HashMap;
import java.util.Map;

/** {@code clazz.talents} (character): talent ranks, bonus points and paid resets. */
public final class TalentData {
    /** talent id → rank (1..5). Absent = not learned. Ranks of the other specialization are removed on a change. */
    public Map<String, Integer> ranks = new HashMap<>();
    /** Extra talent points granted by admins, events or quests. */
    public int bonusPoints;
    /** Resets used (first is free). */
    public int resets;
    /** Specialization changes done (first choice is not a change). */
    public int specChanges;

    /** Replaces null collections left by hand-edited or older JSON. */
    public TalentData normalize() {
        if (ranks == null) ranks = new HashMap<>();
        ranks.values().removeIf(r -> r == null || r < 1);
        ranks.replaceAll((k, v) -> Math.min(v, gg.resona.clazz.talent.TalentNode.MAX_RANK));
        if (bonusPoints < 0) bonusPoints = 0;
        if (resets < 0) resets = 0;
        if (specChanges < 0) specChanges = 0;
        return this;
    }

    public int rank(String talent) {
        Integer r = ranks.get(talent);
        return r == null ? 0 : r;
    }
}
