package gg.resona.dungeon.logic;

import gg.resona.dungeon.content.ModifierDef;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

/**
 * Weekly modifier rotation. Deterministic per season: every server with the same content and salt shows the same
 * modifiers. Forced ids come first (admin override); the rest are drawn by weight without repeats, skipping any
 * modifier that excludes (or is excluded by) one already chosen.
 */
public final class ModifierPicker {

    private ModifierPicker() {
    }

    public static List<String> pick(Map<String, ModifierDef> defs, int season, long salt, int count, List<String> forced) {
        List<String> out = new ArrayList<>();
        for (String id : forced) {
            if (out.size() >= count) break;
            if (defs.containsKey(id) && !out.contains(id) && compatible(defs, out, id)) out.add(id);
        }
        List<ModifierDef> pool = new ArrayList<>(defs.values());
        pool.sort(Comparator.comparing(ModifierDef::id));
        SplittableRandom rng = new SplittableRandom(salt * 0x9E3779B97F4A7C15L + season * 0xBF58476D1CE4E5B9L);
        while (out.size() < count) {
            List<ModifierDef> options = new ArrayList<>();
            int total = 0;
            for (ModifierDef d : pool) {
                if (d.weight() <= 0 || out.contains(d.id()) || !compatible(defs, out, d.id())) continue;
                options.add(d);
                total += d.weight();
            }
            if (options.isEmpty()) break;
            int r = rng.nextInt(total);
            for (ModifierDef d : options) {
                r -= d.weight();
                if (r < 0) {
                    out.add(d.id());
                    break;
                }
            }
        }
        return out;
    }

    private static boolean compatible(Map<String, ModifierDef> defs, List<String> chosen, String id) {
        ModifierDef d = defs.get(id);
        for (String c : chosen) {
            ModifierDef o = defs.get(c);
            if (d.excludes().contains(c) || o != null && o.excludes().contains(id)) return false;
        }
        return true;
    }
}
