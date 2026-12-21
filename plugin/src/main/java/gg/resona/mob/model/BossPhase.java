package gg.resona.mob.model;

import java.util.List;

/**
 * A boss phase entered when the health fraction drops to {@code at} or below. Phases are cumulative: a
 * phase's abilities are added to those of every earlier phase (and the mob's base {@code abilities}).
 *
 * @param at          health fraction threshold (the first phase uses 1.0)
 * @param abilities   abilities added from this phase on
 * @param say         line broadcast to engaged players on entering (empty = none)
 * @param transition  invulnerable ticks on entering (roar animation window)
 * @param damageBonus additional dealt-damage fraction while in this phase
 * @param speedBonus  additional movement fraction while in this phase
 * @param frames      body frames from this phase on, one entry per body part (null entry = unchanged); later phases
 *                    merge over earlier ones ({@link BossSpec#framesThrough})
 * @param bob         body float amplitude from this phase on (blocks, a boss that starts to hover), or NaN: unchanged
 */
public record BossPhase(double at, List<AbilityDef> abilities, String say, int transition,
                        double damageBonus, double speedBonus, List<gg.resona.mob.body.BodySpec.Frames> frames,
                        double bob) {

    public BossPhase {
        abilities = List.copyOf(abilities);
        say = say == null ? "" : say;
        frames = frames == null ? List.of() : java.util.Collections.unmodifiableList(new java.util.ArrayList<>(frames));
    }

    public BossPhase(double at, List<AbilityDef> abilities, String say, int transition, double damageBonus,
                     double speedBonus, List<gg.resona.mob.body.BodySpec.Frames> frames) {
        this(at, abilities, say, transition, damageBonus, speedBonus, frames, Double.NaN);
    }

    public BossPhase(double at, List<AbilityDef> abilities, String say, int transition, double damageBonus,
                     double speedBonus) {
        this(at, abilities, say, transition, damageBonus, speedBonus, List.of());
    }
}
