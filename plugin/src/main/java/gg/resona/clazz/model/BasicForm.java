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
 * @param coefficient finisher damage at power 1
 * @param radius      blocks around the target the finisher reaches, 0 = the target alone
 * @param hit         drawn on every enemy the finisher hits
 * @param actions     drawings and side effects; origin = the target's feet, primary = the target
 */
public record BasicForm(String name, String description, String color, double coefficient, Element element, double radius,
                        Fx.Hit hit, List<SkillAction> actions) {
}
