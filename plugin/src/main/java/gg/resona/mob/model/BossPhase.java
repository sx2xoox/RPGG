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
 */
public record BossPhase(double at, List<AbilityDef> abilities, String say, int transition,
                        double damageBonus, double speedBonus) {

    public BossPhase {
        abilities = List.copyOf(abilities);
        say = say == null ? "" : say;
    }
}
