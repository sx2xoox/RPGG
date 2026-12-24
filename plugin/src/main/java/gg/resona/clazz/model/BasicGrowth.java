package gg.resona.clazz.model;

import gg.resona.clazz.skill.Fx;

import java.util.ArrayList;
import java.util.List;

/**
 * Growth of the basic attack after the specialization, in step with the spec skills ({@link SpecDef#SKILL_LEVELS}).
 * Pure; shared by the live engine and the damage simulator.
 */
public final class BasicGrowth {

    /** Every n-th landed basic attack sets off the finisher. */
    public static final int FINISHER_EVERY = 4;

    /**
     * @param step          1–3, 0 = no specialization yet
     * @param damage        bonus on every basic hit (0.1 = +10 %)
     * @param size          reach, drawing and bolt size multiplier
     * @param targets       more enemies per swing or pierced by a bolt
     * @param finisherPower multiplier on the finisher's coefficient
     */
    public record Tier(int step, int level, double damage, double size, int targets, double finisherPower) {
        /** The swing leaves a second, smaller cut behind. */
        public boolean echo() {
            return step >= 2;
        }
    }

    public static final Tier NONE = new Tier(0, 0, 0, 1, 0, 0);

    public static final List<Tier> TIERS = List.of(
            new Tier(1, SpecDef.SKILL_LEVELS.get(0), 0.10, 1.08, 0, 1.0),
            new Tier(2, SpecDef.SKILL_LEVELS.get(1), 0.20, 1.16, 1, 1.25),
            new Tier(3, SpecDef.SKILL_LEVELS.get(2), 0.35, 1.25, 2, 1.6));

    private BasicGrowth() {
    }

    public static Tier of(SpecDef spec, int level) {
        if (spec == null || spec.basic() == null) return NONE;
        Tier out = NONE;
        for (Tier t : TIERS) if (level >= t.level()) out = t;
        return out;
    }

    /** The next step at {@code level}, or null at the last one. */
    public static Tier next(int level) {
        for (Tier t : TIERS) if (level < t.level()) return t;
        return null;
    }

    /** The swing as it looks and reaches at {@code tier}: what is drawn stays what is hit. */
    public static WeaponFamily.Swing grow(WeaponFamily.Swing sw, Tier tier, BasicForm form) {
        if (tier.step() == 0) return sw;
        String color = form.color();
        List<WeaponFamily.Swing.Strike> strikes = new ArrayList<>();
        for (WeaponFamily.Swing.Strike s : sw.strikes()) {
            List<Fx.Book> books = new ArrayList<>();
            for (Fx.Book b : s.books()) books.add(scaled(b, form.art(), tier.size(), 0, color));
            // the after-cut keeps the weapon's own colour; a whip has one lash, not two
            if (tier.echo() && sw.shape() == WeaponFamily.Swing.Shape.CONE) {
                Fx.Book first = s.books().getFirst();
                books.add(scaled(first, form.art(), tier.size() * 0.8, 2, first.look().color()));
            }
            strikes.add(new WeaponFamily.Swing.Strike(s.factor(), List.copyOf(books), s.sounds(), s.hitSounds(), s.actions()));
        }
        int max = sw.shape() == WeaponFamily.Swing.Shape.CONE ? sw.maxTargets() + tier.targets() : sw.maxTargets();
        return new WeaponFamily.Swing(sw.shape(), sw.reach() * tier.size(), sw.width(), sw.angle(), max, sw.secondaryFactor(),
                sw.coefficient(), sw.cooldown(), sw.tip(), sw.close(), sw.combo(), sw.trail(), hit(sw.hit(), color),
                hit(sw.tipHit(), color), sw.sounds(), sw.tipSounds(), sw.comboSounds(), List.copyOf(strikes));
    }

    /** The bolt at {@code tier}: bigger, further, through more enemies. Its element keeps its colour. */
    public static WeaponFamily.Bolt grow(WeaponFamily.Bolt b, Tier tier, BasicForm form) {
        if (tier.step() == 0) return b;
        Fx.Display d = b.display() == null ? null : new Fx.Display(b.display().model(), b.display().material(),
                (float) (b.display().scale() * tier.size()), b.display().height(), b.display().spin());
        return new WeaponFamily.Bolt(b.coefficient(), b.element(), b.cooldown(), b.speed(), b.range() * tier.size(),
                b.hitRadius() * (1 + (tier.size() - 1) * 2), b.trail(), b.sounds(), b.hit(),
                b.pierce() < 0 ? b.pierce() : b.pierce() + tier.targets(), b.returns(), d, form.art().flight());
    }

    private static Fx.Hit hit(Fx.Hit h, String color) {
        return h == null || h.flash() == null ? h
                : new Fx.Hit(h.particle(), h.color(), h.count(), h.flash().with(h.flash().look().color(color)));
    }

    private static Fx.Book scaled(Fx.Book b, BasicForm.Art art, double size, int delay, String color) {
        return new Fx.Book(art.of(b.name()), b.frames(), b.hold(), (float) (b.scale() * size), b.y(), b.forward(), b.pitch(), b.roll(), b.turn(),
                b.aim(), b.delay() + delay, b.follow(), b.billboard(), b.at(), b.look().color(color));
    }
}
