package gg.resona.clazz.engine;

import gg.resona.clazz.skill.SkillDef;
import gg.resona.combat.Combatant;
import org.bukkit.Location;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

/**
 * Where and for whom a list of actions runs. Immutable apart from being re-anchored with the
 * {@code with*} copies used by deliveries, zones and chains.
 *
 * @param caster    casting player (may have gone offline for delayed actions; check {@link #valid()})
 * @param combatant caster combatant captured at cast time
 * @param origin    impact point (projectile hit, zone centre, landing spot)
 * @param direction aim direction (normalized, may be vertical)
 * @param primary   entity the delivery hit or locked on, or null
 * @param power     multiplier on damage/heal/shield (chain falloff)
 */
public record SkillContext(Player caster, Combatant combatant, SkillDef skill, int rank, Location origin, Vector direction,
                           LivingEntity primary, double power) {

    public SkillContext withOrigin(Location o) {
        return new SkillContext(caster, combatant, skill, rank, o.clone(), direction, primary, power);
    }

    public SkillContext withPrimary(LivingEntity p) {
        return new SkillContext(caster, combatant, skill, rank, origin, direction, p, power);
    }

    public SkillContext withDirection(Vector d) {
        return new SkillContext(caster, combatant, skill, rank, origin, d.clone(), primary, power);
    }

    public SkillContext withPower(double p) {
        return new SkillContext(caster, combatant, skill, rank, origin, direction, primary, p);
    }

    /** The caster is still online, alive and in the same world as the origin. */
    public boolean valid() {
        return caster.isOnline() && !caster.isDead() && caster.getWorld().equals(origin.getWorld());
    }
}
