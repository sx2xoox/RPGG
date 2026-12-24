package gg.resona.clazz.model;

import gg.resona.clazz.skill.Fx;
import gg.resona.combat.Element;
import gg.resona.item.model.WeaponType;

import java.util.List;

/**
 * A weapon family a class may wield and how its basic attack works.
 *
 * @param kitItem    weapon definition granted when a character starts with this family
 * @param basic      MELEE and BOW are handled by vanilla + combat; BOLT is a left-click magic projectile;
 *                   SWING is a left-click server-side swing (line or cone) with tip/close zones and a combo
 * @param bolt       bolt parameters (BOLT only)
 * @param quickCast  right-click may cast skill slot 1 (families without their own right-click use)
 * @param summary    short line describing the play style (character creation)
 * @param swing      MELEE only: seconds per fully charged swing at 0% attack speed (sets the vanilla attack
 *                   speed while the weapon is held), 0 = vanilla default
 * @param swingAttack swing parameters (SWING only)
 */
public record WeaponFamily(WeaponType type, String kitItem, BasicAttack basic, Bolt bolt, boolean quickCast,
                           String summary, double swing, Swing swingAttack) {

    public WeaponFamily(WeaponType type, String kitItem, BasicAttack basic, Bolt bolt, boolean quickCast,
                        String summary, double swing) {
        this(type, kitItem, basic, bolt, quickCast, summary, swing, null);
    }

    public enum BasicAttack { MELEE, BOW, BOLT, SWING }

    /**
     * Left-click projectile.
     *
     * @param cooldown seconds at 0% attack speed (divided by 1 + attack speed)
     * @param speed    blocks per tick
     * @param range    blocks
     * @param pierce   extra enemies passed through after the first (-1 = unlimited)
     * @param returns  flies back to the caster from the end of its range (or a wall), hitting again
     * @param display  item display carried by the bolt, or null
     * @param flight   drawing of the bolt in the air, null = by class
     */
    public record Bolt(double coefficient, Element element, double cooldown, double speed, double range,
                       double hitRadius, Fx.Particle trail, List<Fx.Sound> sounds, Fx.Hit hit, int pierce,
                       boolean returns, Fx.Display display, String flight) {

        public Bolt(double coefficient, Element element, double cooldown, double speed, double range,
                    double hitRadius, Fx.Particle trail, List<Fx.Sound> sounds, Fx.Hit hit, int pierce,
                    boolean returns, Fx.Display display) {
            this(coefficient, element, cooldown, speed, range, hitRadius, trail, sounds, hit, pierce, returns, display, null);
        }

        public Bolt(double coefficient, Element element, double cooldown, double speed, double range,
                    double hitRadius, Fx.Particle trail, List<Fx.Sound> sounds, Fx.Hit hit) {
            this(coefficient, element, cooldown, speed, range, hitRadius, trail, sounds, hit, 0, false, null);
        }
    }

    /**
     * Server-side swing basic attack (whips, sickles, war fans). Hits are resolved instantly along a line
     * from the caster's eyes (first {@code maxTargets} bodies) or in a horizontal cone, with line of sight.
     *
     * @param secondaryFactor damage multiplier for every target after the nearest one
     * @param cooldown        seconds at 0% attack speed (divided by 1 + attack speed)
     * @param tip             far zone with its own coefficient and crit bonus, or null
     * @param close           near zone with a damage factor, or null
     * @param combo           every n-th consecutive swing within the window, or null
     */
    public record Swing(Shape shape, double reach, double width, double angle, int maxTargets, double secondaryFactor,
                        double coefficient, double cooldown, Tip tip, Close close, Combo combo, Fx.Particle trail,
                        Fx.Hit hit, Fx.Hit tipHit, List<Fx.Sound> sounds, List<Fx.Sound> tipSounds,
                        List<Fx.Sound> comboSounds, List<Strike> strikes) {

        public Swing(Shape shape, double reach, double width, double angle, int maxTargets, double secondaryFactor,
                     double coefficient, double cooldown, Tip tip, Close close, Combo combo, Fx.Particle trail,
                     Fx.Hit hit, Fx.Hit tipHit, List<Fx.Sound> sounds, List<Fx.Sound> tipSounds,
                     List<Fx.Sound> comboSounds) {
            this(shape, reach, width, angle, maxTargets, secondaryFactor, coefficient, cooldown, tip, close, combo,
                    trail, hit, tipHit, sounds, tipSounds, comboSounds, List.of());
        }

        /**
         * One step of a drawn combo; steps follow each other whether or not they land, and start over after
         * {@link #STRIKE_WINDOW_SECONDS} without a swing. Replaces the trail, the sounds and the coefficient.
         *
         * @param factor    multiplier on the swing's coefficient
         * @param books     the drawn slash (several when the step is more than one cut)
         * @param sounds    played on every swing (air)
         * @param hitSounds played once when at least one enemy is hit
         * @param actions   run on every enemy hit (primary target)
         */
        public record Strike(double factor, List<Fx.Book> books, List<Fx.Sound> sounds, List<Fx.Sound> hitSounds,
                             List<gg.resona.clazz.skill.SkillAction> actions) {
        }

        public static final double STRIKE_WINDOW_SECONDS = 2.5;

        /** Mean strike factor over the combo (1 without strikes). */
        public double meanStrikeFactor() {
            return strikes.stream().mapToDouble(Strike::factor).average().orElse(1);
        }

        public enum Shape { LINE, CONE }

        /** Beyond {@code from} blocks: coefficient replaced, crit chance + {@code critBonus}. */
        public record Tip(double from, double coefficient, double critBonus) {
        }

        /** Within {@code within} blocks: coefficient × {@code factor}. */
        public record Close(double within, double factor) {
        }

        /**
         * Every {@code every}-th swing landed within {@code window} seconds of the previous one: the hit uses
         * {@code coefficient} (NaN = the normal one), then {@code actions} run on each target hit and
         * {@code bolt} (if any) is fired along the aim.
         */
        public record Combo(int every, double window, double coefficient, List<gg.resona.clazz.skill.SkillAction> actions,
                            Bolt bolt) {
        }

        public boolean isTip(double distance) {
            return tip != null && distance >= tip.from();
        }

        /** Coefficient of a hit at {@code distance} blocks (horizontal) before combo and secondary factors. */
        public double coefficientAt(double distance) {
            if (isTip(distance)) return tip.coefficient();
            if (close != null && distance <= close.within()) return coefficient * close.factor();
            return coefficient;
        }

        /** Crit chance bonus of a hit at {@code distance}. */
        public double critBonusAt(double distance) {
            return isTip(distance) ? tip.critBonus() : 0;
        }
    }
}
