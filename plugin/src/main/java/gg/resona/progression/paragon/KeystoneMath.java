package gg.resona.progression.paragon;

import gg.resona.combat.DamageType;
import gg.resona.combat.Element;
import gg.resona.stat.Stat;

import java.util.function.ToDoubleFunction;

/** Damage multipliers of the keystones. Pure; the listener supplies the combat state. */
public final class KeystoneMath {

    private KeystoneMath() {
    }

    public static boolean direct(DamageType t) {
        return t == DamageType.MELEE || t == DamageType.PROJECTILE || t == DamageType.SKILL;
    }

    public static double firstStrike(double targetHealthFraction, double threshold, double bonus, double penalty) {
        return targetHealthFraction >= threshold ? 1 + bonus : 1 - penalty;
    }

    public static double bulwark(double armor, double armorPerPercent, double cap) {
        if (armorPerPercent <= 0 || armor <= 0) return 1;
        return 1 + Math.min(cap, armor / armorPerPercent * 0.01);
    }

    public static double lingering(DamageType type, double bonus, double penalty) {
        if (type == DamageType.DOT) return 1 + bonus;
        return direct(type) ? 1 - penalty : 1;
    }

    /**
     * The element gear strengthens most (physical through armor penetration), or null when no element has a positive bonus or two share the
     * top value (no clear specialisation).
     */
    public static Element dominant(ToDoubleFunction<Stat> stats) {
        Element best = null;
        double top = 0;
        boolean tie = false;
        for (Element e : Element.values()) {
            double v = e.isMagic() ? stats.applyAsDouble(e.damageStat())
                    : stats.applyAsDouble(Stat.ARMOR_PENETRATION) * gg.resona.combat.engine.DamageFormula.PHYSICAL_PENETRATION_BONUS;
            if (v > top + 1e-9) {
                best = e;
                top = v;
                tie = false;
            } else if (best != null && Math.abs(v - top) <= 1e-9) {
                tie = true;
            }
        }
        return tie ? null : best;
    }

    public static double singleNote(Element hit, Element dominant, double bonus, double penalty) {
        if (dominant == null || hit == null) return 1;
        return hit == dominant ? 1 + bonus : 1 - penalty;
    }

    public static double huntFlow(int stacks, double per) {
        return 1 + Math.max(0, stacks) * per;
    }

    public static double emptyVessel(DamageType type, double manaFraction, double threshold, double bonus, double penalty) {
        if (type != DamageType.SKILL) return 1;
        return manaFraction <= threshold ? 1 + bonus : 1 - penalty;
    }
}
