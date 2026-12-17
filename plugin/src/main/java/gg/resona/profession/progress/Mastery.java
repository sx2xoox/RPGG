package gg.resona.profession.progress;

import gg.resona.profession.model.PerkDef;
import gg.resona.profession.model.PerkEffect;
import gg.resona.profession.model.ProfessionDef;

import java.util.EnumMap;
import java.util.Map;

/** Sums the chosen perks of one profession into effect totals. */
public final class Mastery {

    private final EnumMap<PerkEffect, Double> totals = new EnumMap<>(PerkEffect.class);

    private Mastery() {
    }

    public static final Mastery NONE = new Mastery();

    /** Perks count only at milestones the profession still reaches (a level set below a milestone disables it). */
    public static Mastery of(ProfessionDef def, ProfessionData.Entry entry) {
        if (def == null || entry == null || entry.perks == null || entry.perks.isEmpty()) return NONE;
        Mastery m = new Mastery();
        for (Map.Entry<String, String> e : entry.perks.entrySet()) {
            int milestone;
            try {
                milestone = Integer.parseInt(e.getKey());
            } catch (NumberFormatException ex) {
                continue;
            }
            if (entry.level < milestone) continue;
            PerkDef p = def.perk(e.getValue()).orElse(null);
            if (p == null || p.milestone() != milestone || !p.effect().appliesTo(def.type())) continue;
            m.totals.merge(p.effect(), p.value(), Double::sum);
        }
        return m;
    }

    public double get(PerkEffect effect) {
        return totals.getOrDefault(effect, 0.0);
    }

    /** Clamped to [0, cap]. */
    public double get(PerkEffect effect, double cap) {
        return Math.max(0, Math.min(cap, get(effect)));
    }
}
