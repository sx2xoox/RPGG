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

    /**
     * Heal = the caster's max health × percent. Health is the one number that grows as slowly as what has to be filled:
     * weapon damage and the main stat grow with monster health and would outrun it many times over.
     */
    record Heal(Selector selector, Scaled percent, Fx.Hit hit) implements SkillAction {
    }

    /** Absorb shield (combat {@code shield} effect) sized like {@link Heal}. Duration in seconds. */
    record Shield(Selector selector, Scaled percent, Scaled duration, Fx.Hit hit) implements SkillAction {
    }

    /**
     * Applies a combat status effect. Duration in seconds (0 = effect default); chance 0..1. With
     * {@code stacksFrom} the stack count is the current stacks of that effect on the caster (or on each
     * target) instead of {@code stacks}, and nothing is applied while that count is 0.
     */
    record Status(Selector selector, String effect, Scaled duration, int stacks, Scaled chance, Fx.Hit hit, StackSource stacksFrom)
            implements SkillAction {
        public Status(Selector selector, String effect, Scaled duration, int stacks, Scaled chance, Fx.Hit hit) {
            this(selector, effect, duration, stacks, chance, hit, null);
        }
    }

    /** {@code stacks_from: {status, of}}: stacks of {@code effect} on the caster or on the target. */
    record StackSource(String effect, boolean ofCaster) {
    }

    /** Removes harmful, cleansable effects: all of them, or the {@code max} that would last longest (0 = all). */
    record Cleanse(Selector selector, Fx.Hit hit, int max) implements SkillAction {
    }

    /**
     * Knockback away from (or pull toward) the action origin, or the caster when {@code fromCaster}.
     * {@code players = false} skips player targets. Players are displaced at a reduced strength (PvP).
     */
    record Knockback(Selector selector, double strength, double vertical, boolean pull, boolean fromCaster,
                     boolean players) implements SkillAction {

        public Knockback(Selector selector, double strength, double vertical, boolean pull) {
            this(selector, strength, vertical, pull, false, true);
        }
    }

    /** Removes {@code stacks} stacks of an effect (0 = the whole effect) from the selected entities. */
    record RemoveStatus(Selector selector, String effect, int stacks) implements SkillAction {
    }

    /**
     * Runs {@code action} only when {@code condition} holds. Status conditions on the target are checked per
     * selected entity, so an area action affects only the entities that pass.
     */
    record When(Condition condition, SkillAction action) implements SkillAction {
    }

    /** Runs {@code action} with power × (1 + perStack × min(stacks of {@code effect}, max)). */
    record ScaleByStacks(String effect, boolean ofCaster, double perStack, int max, SkillAction action) implements SkillAction {
    }

    /**
     * Guard stance on the caster for {@code duration} seconds: damage taken (except DoT, environment, true)
     * × (1 − reduction). The first {@code maxCounters} attackers within {@code counterRange} trigger
     * {@code counter} next tick, from the caster toward the attacker.
     */
    record Guard(Scaled duration, double reduction, double counterRange, int maxCounters, List<SkillAction> counter)
            implements SkillAction {
    }

    /** Condition of a {@link When}. */
    sealed interface Condition {
        /** The target (per entity) or the caster has the effect with at least {@code minStacks} stacks. */
        record HasStatus(String effect, boolean ofCaster, int minStacks) implements Condition {
        }

        /** The previously completed skill of the caster is the same as / different from this one. */
        record PreviousSkill(boolean same) implements Condition {
        }

        /** The caster stands in the back half of the target (checked per entity). */
        record Behind() implements Condition {
        }

        /** The caster stands within {@code radius} blocks (horizontal) of the action origin. */
        record CasterWithin(double radius) implements Condition {
        }
    }

    /** Forces monsters to target the caster for a duration (seconds). Players are unaffected. */
    record Taunt(Selector selector, Scaled duration) implements SkillAction {
    }

    /**
     * Restores mana: flat + percent of max. {@code selector} null = the caster; otherwise the selected
     * players (allies by default).
     */
    record RestoreMana(Scaled flat, Scaled percent, Selector selector) implements SkillAction {

        public RestoreMana(Scaled flat, Scaled percent) {
            this(flat, percent, null);
        }
    }

    /**
     * Persistent area. PULSE runs {@code actions} every {@code interval} ticks; ENTER runs them when an
     * enemy steps inside (after {@code armTicks}), up to {@code maxTriggers} times. Nested actions use the
     * zone centre as origin and default their areas to the zone radius.
     *
     * @param limit maximum simultaneous zones of this skill per caster (oldest removed), 0 = unlimited
     * @param answer share of every other heal of the caster that the zone repeats on the allies inside, null = none
     */
    record Zone(double radius, Scaled duration, int interval, boolean follow, Trigger trigger, int armTicks,
                int maxTriggers, Selector.Anchor at, int limit, List<SkillAction> actions, Fx.Particle ring,
                Fx.Display display, Scaled answer) implements SkillAction {
        public enum Trigger { PULSE, ENTER }

        public Zone withActions(List<SkillAction> a) {
            return new Zone(radius, duration, interval, follow, trigger, armTicks, maxTriggers, at, limit, a, ring, display, answer);
        }
    }

    /**
     * Runs actions after a delay, drawing a warning ring of {@code telegraphRadius} meanwhile. With {@code passOn} the
     * delay hangs on the primary target: when the target is gone by then, or falls to the actions, the delay moves on to
     * the nearest enemy within that many blocks (a few times at most).
     */
    record Delay(int ticks, double telegraphRadius, Fx.Particle telegraph, List<SkillAction> actions, double passOn) implements SkillAction {

        public Delay(int ticks, double telegraphRadius, Fx.Particle telegraph, List<SkillAction> actions) {
            this(ticks, telegraphRadius, telegraph, actions, 0);
        }

        public Delay withActions(List<SkillAction> a) {
            return new Delay(ticks, telegraphRadius, telegraph, a, passOn);
        }
    }

    /**
     * Jumps from the primary target (or the nearest enemy to the origin) to the nearest unaffected enemy
     * within {@code range}, running {@code actions} on each with power multiplied by {@code falloff} per jump.
     * {@code jumps} counts the first target. With {@code allies} it passes from ally to ally instead, starting at an
     * allied primary target or the caster; with nobody else in range the first one receives it once more.
     */
    record Chain(Scaled jumps, double range, double falloff, int jumpDelay, List<SkillAction> actions,
                 Fx.Particle link, boolean allies) implements SkillAction {

        public Chain(Scaled jumps, double range, double falloff, int jumpDelay, List<SkillAction> actions, Fx.Particle link) {
            this(jumps, range, falloff, jumpDelay, actions, link, false);
        }

        public Chain withActions(List<SkillAction> a) {
            return new Chain(jumps, range, falloff, jumpDelay, a, link, allies);
        }
    }

    /** Takes {@code seconds} off the running cooldowns of the caster's other skills. */
    record Hasten(Scaled seconds) implements SkillAction {
    }

    /**
     * Remembers the damage the caster deals to the primary target for {@code ticks}, then deals {@code share} of the sum
     * to it at once and runs {@code actions} on it. The echo ignores armour, cannot crit and is not remembered itself.
     */
    record Rewind(int ticks, Scaled share, Element element, List<SkillAction> actions) implements SkillAction {
    }

    /** The caster hops about {@code distance} blocks backwards off the ground, still facing the enemy. */
    record Hop(double distance, double lift) implements SkillAction {
    }

    /**
     * The caster slips to the next enemy within {@code range} (the one struck longest ago first) and {@code actions} run
     * with it as primary. The look direction never turns: the caster arrives {@code reach} blocks before the enemy as seen
     * along the look, so each new target appears in front. Alone with one enemy in reach the caster stays put.
     */
    record Dart(double range, double reach, List<SkillAction> actions) implements SkillAction {
    }

    /** Pure visual. */
    record Particles(Fx.Particle spec) implements SkillAction {
    }

    /**
     * Animated display model (ultimates): {@code count} displays (in a ring of {@code radius} when more than
     * one) appear at the anchor with the display's scale, then grow to {@code endScale}, rise by
     * {@code rise} blocks and turn {@code spin} degrees over {@code ticks}, shrink away and are removed.
     * {@code side} moves the anchor that many blocks to the caster's right (negative: left).
     */
    record Show(Fx.Display display, Fx.At at, int ticks, float endScale, double rise, float spin, int count,
                double radius, double side) implements SkillAction {
    }

    /** Drawn frame-by-frame effect; {@code arm} also swings the caster's arm. */
    record Drawn(Fx.Book book, boolean arm) implements SkillAction {
    }

    /**
     * Shards of rock (or ice) burst out of the ground ahead of the caster, row after row outward over the cone, stand
     * for a moment and sink back. Pure visual, no block changes.
     *
     * @param art   {@code rock} or {@code ice}
     * @param color tone of the shards
     * @param count shards in all, spread over {@code lanes} lines from the caster outward (angle 360: all around)
     * @param size  height of the outermost shards in blocks (about)
     * @param ticks how long each stands
     * @param step  ticks between rows
     */
    record Rubble(String art, String color, double radius, double angle, int count, int lanes, double size, int ticks,
                  int step, int delay, Fx.At at) implements SkillAction {
    }

    /**
     * The same drawing {@code count} times at random places of a disc, spread over {@code over} ticks: falling arrows,
     * lightning, drifting poison.
     */
    record Rain(Fx.Book book, double radius, int count, int over) implements SkillAction {
    }

    /** Pure audio. */
    record Sound(Fx.Sound spec) implements SkillAction {
    }
}
