package gg.resona.profession.progress;

import gg.resona.profession.model.Profession;

import java.util.HashMap;
import java.util.Map;

/**
 * Per-character profession progress (DataKey {@code profession.data}, Gson). Keys are profession ids; perk keys are
 * milestones ("25") → chosen perk id.
 */
public final class ProfessionData {

    public Map<String, Entry> professions = new HashMap<>();

    public static final class Entry {
        public int level = 1;
        public long xp;
        public Map<String, String> perks = new HashMap<>();
    }

    /** The entry of {@code p}, created at level 1 when missing. */
    public Entry entry(Profession p) {
        if (professions == null) professions = new HashMap<>();
        Entry e = professions.computeIfAbsent(p.id(), k -> new Entry());
        if (e.perks == null) e.perks = new HashMap<>();
        if (e.level < 1) e.level = 1;
        if (e.level > XpCurve.MAX_LEVEL) e.level = XpCurve.MAX_LEVEL;
        if (e.xp < 0) e.xp = 0;
        return e;
    }

    public int level(Profession p) {
        Entry e = professions == null ? null : professions.get(p.id());
        return e == null ? 1 : Math.max(1, Math.min(XpCurve.MAX_LEVEL, e.level));
    }
}
