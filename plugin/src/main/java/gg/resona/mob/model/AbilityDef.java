package gg.resona.mob.model;

import gg.resona.combat.Element;

/**
 * One data-driven mob skill. All durations are in ticks. Parameters that a type does not use keep their defaults;
 * the parser rejects values outside sane ranges. See {@code docs/modules/mob.md} for the per-type parameter table.
 *
 * @param id            unique within the mob (used for skill attribution: {@code mob:<mob>.<id>})
 * @param cooldown      ticks between uses
 * @param initialCooldown ticks after aggro before the first use
 * @param cast          telegraph/cast time; the mob is rooted while casting unless {@code mobile}
 * @param weight        relative pick weight among ready abilities of the same priority
 * @param priority      higher priorities are considered first
 * @param hpBelow       usable only when health fraction ≤ this (1 = always)
 * @param hpAbove       usable only when health fraction ≥ this (0 = always)
 * @param minRange      minimum distance to the target
 * @param maxRange      maximum distance to the target
 * @param chance        roll per evaluation (0..1)
 * @param minPlayers    players within {@code radius} (or 8) required
 * @param once          at most once per life (resets on leash reset)
 * @param coefficient   damage coefficient applied to the mob's weapon roll
 * @param element       damage element
 * @param effect        status effect applied to every player hit, or null
 * @param radius        AoE radius / summon spread / zone radius
 * @param width         line half-width for charge and beam
 * @param length        beam length / charge max distance
 * @param count         projectiles, summons, adds
 * @param spread        volley fan angle in degrees
 * @param knockback     horizontal knockback applied to players hit
 * @param speed         projectile speed (blocks/tick) or charge speed
 * @param projectile    projectile visuals for volleys
 * @param model         item model for ORB projectiles (resona:&lt;model&gt;), or null
 * @param summon        mob id to summon / adds for shield phase, or null (copies of the caster)
 * @param maxSummons    alive cap of this ability's summons
 * @param duration      zone lifetime, beam channel, enrage/shield timeout
 * @param interval      zone/beam damage interval
 * @param heal          heal fraction of max health
 * @param damageBonus   enrage damage multiplier bonus
 * @param speedBonus    enrage movement bonus
 * @param mobile        caster keeps moving while casting
 * @param inner         aoe_pulse: safe inner radius (a ring - players closer than this are not hit), 0 = full disc
 * @param sweep         beam: degrees per second the channelled beam(s) turn about the caster (0 = fixed aim)
 * @param script        signature: the attack of the boss's own rule, else null
 * @param share         aoe_pulse / leap_slam: the hit is split evenly between every player caught (stack to soak)
 */
public record AbilityDef(
        String id, AbilityType type,
        int cooldown, int initialCooldown, int cast, double weight, int priority,
        double hpBelow, double hpAbove, double minRange, double maxRange, double chance, int minPlayers, boolean once,
        double coefficient, Element element, EffectSpec effect,
        double radius, double width, double length, int count, double spread, double knockback, double speed,
        ProjectileKind projectile, String model, String summon, int maxSummons,
        int duration, int interval, double heal, double damageBonus, double speedBonus, boolean mobile,
        double inner, double sweep, boolean share, String script) {

    /** Beams fired at once, evenly spaced around the caster (spokes); 1 = a single aimed beam. */
    public int beams() {
        return type == AbilityType.BEAM ? Math.max(1, count) : 1;
    }

    /** Radial beams (spokes or sweeping) start at the caster's feet and stay level, so they read on the ground. */
    public boolean radialBeam() {
        return type == AbilityType.BEAM && (beams() > 1 || sweep != 0);
    }

    /** Ground zones placed per cast: the target plus other players in range (1 = target only). */
    public int zoneTargets() {
        return type == AbilityType.GROUND_ZONE ? Math.max(1, count) : 1;
    }

    /** Combat skill id used for damage attribution and logs. */
    public String skillId(String mobId) {
        return "mob:" + mobId + "." + id;
    }
}
