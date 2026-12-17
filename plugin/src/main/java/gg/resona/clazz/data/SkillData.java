package gg.resona.clazz.data;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** {@code clazz.skills} (character): learned ranks, equipped bar, points and saved cooldowns. */
public final class SkillData {
    /** skill id → rank (1..5). Absent = not learned. */
    public Map<String, Integer> ranks = new HashMap<>();
    /** Equipped bar, {@code ""} = empty slot. */
    public List<String> loadout = new ArrayList<>();
    /** Skills whose first rank was granted for free (starting skills). */
    public Set<String> free = new HashSet<>();
    /** Extra points granted by admins, events or quests. */
    public int bonusPoints;
    /** Resets used (first is free). */
    public int resets;
    /** Cooldowns remaining when the character was unloaded: skill id → milliseconds. */
    public Map<String, Long> cooldowns = new HashMap<>();
    /** Wall clock time of the cooldown snapshot (ms). */
    public long savedAt;

    /** Replaces null collections left by hand-edited or older JSON. */
    public SkillData normalize() {
        if (ranks == null) ranks = new HashMap<>();
        if (loadout == null) loadout = new ArrayList<>();
        if (free == null) free = new HashSet<>();
        if (cooldowns == null) cooldowns = new HashMap<>();
        ranks.values().removeIf(r -> r == null || r < 1);
        ranks.replaceAll((k, v) -> Math.min(v, gg.resona.clazz.skill.Scaled.MAX_RANK));
        if (bonusPoints < 0) bonusPoints = 0;
        if (resets < 0) resets = 0;
        return this;
    }

    public int rank(String skill) {
        Integer r = ranks.get(skill);
        return r == null ? 0 : r;
    }
}
