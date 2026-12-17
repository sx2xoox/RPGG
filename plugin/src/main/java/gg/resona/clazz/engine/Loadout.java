package gg.resona.clazz.engine;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Pure equipped-skill bar rules. A loadout is a fixed-size list of skill ids where {@code ""} marks an
 * empty slot. Only learned skills can be equipped and a skill occupies at most one slot.
 */
public final class Loadout {

    public static final int SLOTS = 5;

    private Loadout() {
    }

    /**
     * Normalizes stored data: pads/truncates to {@link #SLOTS}, empties slots holding skills that are not
     * learned (per {@code learned}) and removes duplicates (first occurrence wins).
     */
    public static List<String> sanitize(List<String> stored, Predicate<String> learned) {
        List<String> out = new ArrayList<>(SLOTS);
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < SLOTS; i++) {
            String id = stored != null && i < stored.size() ? stored.get(i) : null;
            if (id == null || id.isEmpty() || !learned.test(id) || !seen.add(id)) out.add("");
            else out.add(id);
        }
        return out;
    }

    /**
     * Puts {@code skill} into {@code slot}. If the skill is already equipped elsewhere the two slots swap,
     * so the bar never contains duplicates. Returns a new list; null when the request is invalid.
     */
    public static List<String> assign(List<String> loadout, int slot, String skill, Predicate<String> learned) {
        if (slot < 0 || slot >= SLOTS || skill == null || skill.isEmpty() || !learned.test(skill)) return null;
        List<String> out = sanitize(loadout, learned);
        int existing = out.indexOf(skill);
        if (existing == slot) return out;
        String displaced = out.get(slot);
        out.set(slot, skill);
        if (existing >= 0) out.set(existing, displaced);
        return out;
    }

    /** Empties a slot. Returns a new list. */
    public static List<String> clear(List<String> loadout, int slot, Predicate<String> learned) {
        List<String> out = sanitize(loadout, learned);
        if (slot >= 0 && slot < SLOTS) out.set(slot, "");
        return out;
    }

    /** First empty slot, or −1. */
    public static int firstEmpty(List<String> loadout) {
        for (int i = 0; i < Math.min(SLOTS, loadout.size()); i++) if (loadout.get(i) == null || loadout.get(i).isEmpty()) return i;
        return loadout.size() < SLOTS ? loadout.size() : -1;
    }
}
