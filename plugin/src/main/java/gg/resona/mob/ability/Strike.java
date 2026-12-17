package gg.resona.mob.ability;

import gg.resona.combat.Combatant;
import gg.resona.combat.DamageRequest;
import gg.resona.combat.DamageResult;
import gg.resona.combat.DamageType;
import gg.resona.combat.Element;
import gg.resona.mob.model.AbilityDef;
import gg.resona.mob.model.EffectSpec;
import gg.resona.mob.runtime.ActiveMob;
import gg.resona.mob.runtime.MobRuntime;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.concurrent.ThreadLocalRandom;

/**
 * One damaging hit a mob deals outside vanilla melee: ability hits, projectiles, zones, auras.
 *
 * @param knockback horizontal push away from the impact origin (0 = none)
 */
public record Strike(ActiveMob source, DamageType type, Element element, double coefficient, String skill,
                     EffectSpec effect, double knockback, boolean aoe) {

    public static Strike of(ActiveMob m, AbilityDef a, boolean aoe) {
        return new Strike(m, DamageType.SKILL, a.element(), a.coefficient(), a.skillId(m.def.id()), a.effect(),
                a.knockback(), aoe);
    }

    /** The mob's basic ranged/caster attack. */
    public static Strike basic(ActiveMob m) {
        return new Strike(m, DamageType.PROJECTILE, m.def.attackElement(), 1.0, null, null, 0, false);
    }

    public Strike scaled(double factor) {
        return new Strike(source, type, element, coefficient * factor, skill, effect, knockback, aoe);
    }

    /**
     * Applies the strike to a player. Returns the damage result or null if the player has no combatant (no
     * character loaded) or the source is gone.
     */
    public DamageResult apply(MobRuntime rt, Player p, Location origin) {
        if (source.removed || !source.entity.isValid()) return null;
        // Zones, orbs and auras do not ask the brain: creative/spectator players are never hit.
        org.bukkit.GameMode gm = p.getGameMode();
        if (p.isDead() || (gm != org.bukkit.GameMode.SURVIVAL && gm != org.bukkit.GameMode.ADVENTURE)) return null;
        Combatant target = rt.combat.resolve(p);
        if (target == null || target.health() <= 0) return null;
        DamageRequest.Builder b = DamageRequest.builder(source, target).type(type)
                .element(element == null ? Element.PHYSICAL : element).coefficient(coefficient).aoe(aoe);
        if (skill != null) b.skill(skill);
        DamageResult r = rt.combat.deal(b.build());
        if (r == null || !r.applied()) return r;
        if (effect != null && ThreadLocalRandom.current().nextDouble() < effect.chance()) {
            rt.combat.applyEffect(p, effect.id(), source, effect.ticks(), Math.max(1, effect.stacks()), 0, skill);
        }
        if (knockback > 0 && origin != null) {
            Vector d = p.getLocation().toVector().subtract(origin.toVector()).setY(0);
            if (d.lengthSquared() < 1e-4) d = p.getLocation().getDirection().multiply(-1).setY(0);
            if (d.lengthSquared() > 1e-4) {
                d.normalize().multiply(knockback).setY(Math.min(0.55, 0.25 + knockback * 0.2));
                p.setVelocity(p.getVelocity().add(d));
            }
        }
        return r;
    }
}
