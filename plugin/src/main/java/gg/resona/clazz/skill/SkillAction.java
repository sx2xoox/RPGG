package gg.resona.clazz.skill;

import gg.resona.combat.Element;

import java.util.List;

/**
 * One reusable mechanic of a skill. Actions run in an execution context (caster, rank, origin point,
 * aim direction, primary target). Composite actions (zone, delay, chain) run nested actions later or
 * repeatedly. Every skill is a list of these, so new skills need no code.
 */
public sealed interface SkillAction {

    /**
     * Weapon-damage hit. {@code dot} uses the damage-over-time pipeline (no dodge, no crit). {@code basic}
     * marks a basic attack (projectile damage type, no skill attribution); content skills never set it.
     */
    record Damage(Selector selector, Scaled coefficient, Element element, boolean dot, Boolean canCrit,
                  boolean ignoreArmor, boolean basic, Fx.Hit hit) implements SkillAction {
    }

    /** Heal = avg weapon damage × coefficient × main-stat multiplier + target max health × percent. */
    record Heal(Selector selector, Scaled coefficient, Scaled percent, Fx.Hit hit) implements SkillAction {
    }

    /** Absorb shield (combat {@code shield} effect) sized like {@link Heal}. Duration in seconds. */
    record Shield(Selector selector, Scaled coefficient, Scaled percent, Scaled duration, Fx.Hit hit) implements SkillAction {
    }

    /** Applies a combat status effect. Duration in seconds (0 = effect default); chance 0..1. */
    record Status(Selector selector, String effect, Scaled duration, int stacks, Scaled chance, Fx.Hit hit) implements SkillAction {
    }

    /** Removes harmful, cleansable effects. */
    record Cleanse(Selector selector, Fx.Hit hit) implements SkillAction {
    }

    /** Knockback away from (or pull toward) the action origin. */
    record Knockback(Selector selector, double strength, double vertical, boolean pull) implements SkillAction {
    }

    /** Forces monsters to target the caster for a duration (seconds). Players are unaffected. */
    record Taunt(Selector selector, Scaled duration) implements SkillAction {
    }

    /** Restores the caster's mana: flat + percent of max. */
    record RestoreMana(Scaled flat, Scaled percent) implements SkillAction {
    }

    /**
     * Persistent area. PULSE runs {@code actions} every {@code interval} ticks; ENTER runs them when an
     * enemy steps inside (after {@code armTicks}), up to {@code maxTriggers} times. Nested actions use the
     * zone centre as origin and default their areas to the zone radius.
     *
     * @param limit maximum simultaneous zones of this skill per caster (oldest removed), 0 = unlimited
     */
    record Zone(double radius, Scaled duration, int interval, boolean follow, Trigger trigger, int armTicks,
                int maxTriggers, Selector.Anchor at, int limit, List<SkillAction> actions, Fx.Particle ring,
                Fx.Display display) implements SkillAction {
        public enum Trigger { PULSE, ENTER }
    }

    /** Runs actions after a delay, drawing a warning ring of {@code telegraphRadius} meanwhile. */
    record Delay(int ticks, double telegraphRadius, Fx.Particle telegraph, List<SkillAction> actions) implements SkillAction {
    }

    /**
     * Jumps from the primary target (or the nearest enemy to the origin) to the nearest unaffected enemy
     * within {@code range}, running {@code actions} on each with power multiplied by {@code falloff} per jump.
     * {@code jumps} counts the first target.
     */
    record Chain(Scaled jumps, double range, double falloff, int jumpDelay, List<SkillAction> actions,
                 Fx.Particle link) implements SkillAction {
    }

    /** Pure visual. */
    record Particles(Fx.Particle spec) implements SkillAction {
    }

    /** Pure audio. */
    record Sound(Fx.Sound spec) implements SkillAction {
    }
}
