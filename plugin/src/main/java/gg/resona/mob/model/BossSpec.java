package gg.resona.mob.model;

import net.kyori.adventure.bossbar.BossBar;

import java.util.List;

/**
 * Boss-only settings.
 *
 * @param arenaRadius    leash radius around the spawn point; leaving it resets the boss
 * @param resetSeconds   seconds without an engaged player in the arena before a full reset
 * @param enrageSeconds  seconds of combat before the hard enrage (0 = never)
 * @param enrageDamage   dealt damage bonus once enraged (1.5 = +150%)
 * @param lootShare      minimum contribution share for a personal loot roll
 * @param barColor       boss bar color
 * @param barOverlay     boss bar overlay (notches)
 * @param phases         ordered phases (first at 1.0)
 * @param intro          line broadcast to nearby players on spawn (empty = none)
 */
public record BossSpec(double arenaRadius, int resetSeconds, int enrageSeconds, double enrageDamage, double lootShare,
                       BossBar.Color barColor, BossBar.Overlay barOverlay, List<BossPhase> phases, String intro) {

    public BossSpec {
        phases = List.copyOf(phases);
        intro = intro == null ? "" : intro;
    }

    /**
     * Abilities active in phase {@code phase}: every phase's set up to and including it. Phases are cumulative, so a
     * later phase adds to the earlier ones (ability ids are unique across phases).
     */
    public List<AbilityDef> abilitiesThrough(int phase) {
        java.util.List<AbilityDef> out = new java.util.ArrayList<>();
        int last = Math.min(phase, phases.size() - 1);
        for (int i = 0; i <= last; i++) out.addAll(phases.get(i).abilities());
        return out;
    }

    /**
     * Body frame overrides in phase {@code phase}, index = body part: every phase's {@code frames} up to and including
     * it merged in order (a later phase's non-null fields win). Null entries keep the part's own frames; an empty list
     * means no phase changes the body.
     */
    public List<gg.resona.mob.body.BodySpec.Frames> framesThrough(int phase) {
        java.util.List<gg.resona.mob.body.BodySpec.Frames> out = new java.util.ArrayList<>();
        int last = Math.min(phase, phases.size() - 1);
        for (int i = 0; i <= last; i++) {
            List<gg.resona.mob.body.BodySpec.Frames> f = phases.get(i).frames();
            for (int k = 0; k < f.size(); k++) {
                while (out.size() <= k) out.add(null);
                if (f.get(k) == null) continue;
                out.set(k, out.get(k) == null ? f.get(k) : out.get(k).merge(f.get(k)));
            }
        }
        return out;
    }

    /** Body float amplitude in phase {@code phase}: the latest phase up to it that sets {@code bob}, else {@code base}. */
    public double bobThrough(int phase, double base) {
        double out = base;
        int last = Math.min(phase, phases.size() - 1);
        for (int i = 0; i <= last; i++) if (!Double.isNaN(phases.get(i).bob())) out = phases.get(i).bob();
        return out;
    }
}
