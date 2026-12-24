package gg.resona.clazz.model;

import gg.resona.clazz.skill.Fx;
import gg.resona.clazz.skill.SkillAction;
import gg.resona.combat.Element;

import java.util.List;

/**
 * What a specialization makes of the basic attack: its colour, and a finisher that follows every
 * {@link BasicGrowth#FINISHER_EVERY}-th basic attack that lands, whatever weapon is held. How strong it is depends on
 * the level ({@link BasicGrowth}).
 *
 * @param art         its own drawings of the attack
 * @param coefficient finisher damage at power 1
 * @param radius      blocks around the target the finisher reaches, 0 = the target alone
 * @param hit         drawn on every enemy the finisher hits
 * @param actions     drawings and side effects; origin = the target's feet, primary = the target
 */
public record BasicForm(String name, String description, String color, Art art, double coefficient, Element element, double radius,
                        Fx.Hit hit, List<SkillAction> actions) {

    /**
     * Drawings that replace the weapon's own; shape only, reach and colour stay. Null = the weapon's.
     *
     * @param sweep  every melee arc ({@code <sweep>_a}, mirrored {@code _b})
     * @param whip   the lash
     * @param flight bolts, arrows and the slipstream of thrown fans
     */
    public record Art(String sweep, String whip, String flight) {
        public static final Art NONE = new Art(null, null, null);

        private static final java.util.Set<String> SWEEPS = java.util.Set.of("slash", "nick", "gust", "slam", "cleave");

        /** The drawing this specialization shows where the weapon has {@code book}. */
        public String of(String book) {
            boolean back = book.endsWith("_b");
            String base = back || book.endsWith("_a") ? book.substring(0, book.length() - 2) : book;
            String mine = SWEEPS.contains(base) ? sweep : "lash".equals(base) ? whip : null;
            return mine == null ? book : mine + (back ? "_b" : "_a");
        }
    }
}
