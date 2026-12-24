package gg.resona.clazz.build;

import gg.resona.clazz.skill.Delivery;
import gg.resona.clazz.skill.Fx;
import gg.resona.clazz.skill.Scaled;
import gg.resona.clazz.skill.Selector;
import gg.resona.clazz.skill.SkillAction;
import gg.resona.clazz.skill.SkillDef;
import gg.resona.combat.Element;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.UnaryOperator;

/**
 * Applies an engraving to a skill definition (already resolved to its weapon variant) and returns a new
 * definition with the same id, name, icon and tags. Pure and deterministic, so results are cached by
 * {@code (definition, engraving)} for every caster (docs/modules/diversity_builds.md §1).
 */
public final class EngravingApplier {

    private EngravingApplier() {
    }

    /**
     * @param descLines description lines appended for the engraving (MiniMessage); null = none
     */
    public static SkillDef apply(SkillDef def, EngravingDef e, Function<EngravingDef, List<String>> descLines) {
        if (def == null || e == null) return def;
        Work w = new Work(def);
        for (EngravingChange c : e.changes()) {
            switch (c) {
                case EngravingChange.ElementSwap s -> element(w, s);
                case EngravingChange.Scale s -> scale(w, s);
                case EngravingChange.Form f -> form(w, f);
                case EngravingChange.Add a -> {
                    w.actions = concat(w.actions, a.impact());
                    w.onCast = concat(w.onCast, a.onCast());
                    if (!a.onPath().isEmpty() && w.delivery instanceof Delivery.Dash d) {
                        w.delivery = new Delivery.Dash(d.distance(), d.ticks(), d.backward(), d.lift(), d.hitRadius(),
                                concat(d.pathActions(), a.onPath()), d.trail(), d.toTarget(), d.stopShort());
                    }
                }
                case EngravingChange.Replace r -> w.actions = List.copyOf(r.impact());
            }
        }
        List<String> desc = new ArrayList<>(def.description());
        if (descLines != null) desc.addAll(descLines.apply(e));
        return new SkillDef(def.id(), def.classId(), def.spec(), def.name(), List.copyOf(desc), def.icon(), def.material(),
                def.level(), def.rankStep(), w.cost, w.cooldown, w.castTime, def.castSlow(), w.aim, w.range, w.delivery,
                w.onCast, w.actions, def.tags(), Map.of());
    }

    /** Mutable working copy. */
    private static final class Work {
        Scaled cost, cooldown, castTime;
        SkillDef.Aim aim;
        double range;
        Delivery delivery;
        List<SkillAction> onCast, actions;
        Element element;

        Work(SkillDef d) {
            cost = d.cost();
            cooldown = d.cooldown();
            castTime = d.castTime();
            aim = d.aim();
            range = d.range();
            delivery = d.delivery();
            onCast = d.onCast();
            actions = d.actions();
            element = mainElement(d.actions());
        }
    }

    // ------------------------------------------------------------------ element

    /** A skill turned over to another element as a whole; {@code lines} are appended to its description. */
    static SkillDef recolored(SkillDef def, EngravingChange.ElementSwap s, List<String> lines) {
        Work w = new Work(def);
        element(w, s);
        List<String> desc = new ArrayList<>(def.description());
        if (lines != null) desc.addAll(lines);
        return new SkillDef(def.id(), def.classId(), def.spec(), def.name(), List.copyOf(desc), def.icon(), def.material(),
                def.level(), def.rankStep(), w.cost, w.cooldown, w.castTime, def.castSlow(), w.aim, w.range, w.delivery,
                w.onCast, w.actions, def.tags(), Map.of());
    }

    /** Turns one action over to the swap's element; {@code basics} also touches basic-attack damage. */
    static UnaryOperator<SkillAction> elementLeaf(EngravingChange.ElementSwap s, boolean basics) {
        Element el = s.element();
        Map<String, String> st = s.statuses() == null ? Map.of() : s.statuses();
        return a -> switch (a) {
            case SkillAction.Damage d -> new SkillAction.Damage(d.selector(), d.coefficient(),
                    el != null && (basics || !d.basic()) ? el : d.element(), d.dot(), d.canCrit(), d.ignoreArmor(), d.basic(), ElementFx.hit(d.hit(), el, s.paint()));
            case SkillAction.Status x -> new SkillAction.Status(x.selector(), st.getOrDefault(x.effect(), x.effect()), x.duration(),
                    x.stacks(), x.chance(), ElementFx.hit(x.hit(), el, s.paint()), x.stacksFrom());
            case SkillAction.RemoveStatus r -> new SkillAction.RemoveStatus(r.selector(), st.getOrDefault(r.effect(), r.effect()), r.stacks());
            case SkillAction.When wh when wh.condition() instanceof SkillAction.Condition.HasStatus h ->
                    new SkillAction.When(new SkillAction.Condition.HasStatus(st.getOrDefault(h.effect(), h.effect()), h.ofCaster(),
                            h.minStacks()), wh.action());
            case SkillAction.ScaleByStacks sb -> new SkillAction.ScaleByStacks(st.getOrDefault(sb.effect(), sb.effect()), sb.ofCaster(),
                    sb.perStack(), sb.max(), sb.action());
            case SkillAction.Particles p -> new SkillAction.Particles(ElementFx.particle(p.spec(), el, s.paint()));
            case SkillAction.Rain r -> new SkillAction.Rain(ElementFx.book(r.book(), el, s.paint()), r.radius(), r.count(), r.over());
            case SkillAction.Rubble r when el != null && r.color() != null -> new SkillAction.Rubble(r.art(), s.paint().turn(r.color(), el), r.radius(),
                    r.angle(), r.count(), r.lanes(), r.size(), r.ticks(), r.step(), r.delay(), r.at());
            case SkillAction.Drawn d -> new SkillAction.Drawn(ElementFx.book(d.book(), el, s.paint()), d.arm());
            case SkillAction.Heal h -> new SkillAction.Heal(h.selector(), h.coefficient(), h.percent(), ElementFx.hit(h.hit(), el, s.paint()));
            case SkillAction.Zone z -> new SkillAction.Zone(z.radius(), z.duration(), z.interval(), z.follow(), z.trigger(), z.armTicks(),
                    z.maxTriggers(), z.at(), z.limit(), z.actions(), ElementFx.particle(z.ring(), el, s.paint()), z.display());
            case SkillAction.Chain c -> new SkillAction.Chain(c.jumps(), c.range(), c.falloff(), c.jumpDelay(), c.actions(),
                    ElementFx.particle(c.link(), el, s.paint()));
            case SkillAction.Delay d -> new SkillAction.Delay(d.ticks(), d.telegraphRadius(), ElementFx.particle(d.telegraph(), el, s.paint()), d.actions());
            default -> a;
        };
    }

    private static void element(Work w, EngravingChange.ElementSwap s) {
        Element el = s.element();
        UnaryOperator<SkillAction> leaf = elementLeaf(s, false);
        w.actions = mapAll(w.actions, leaf);
        w.onCast = mapAll(w.onCast, leaf);
        w.delivery = mapDelivery(w.delivery, leaf);
        if (el != null) {
            w.delivery = switch (w.delivery) {
                case Delivery.Projectile p -> new Delivery.Projectile(p.speed(), p.gravity(), p.pierce(), p.hitRadius(), p.maxDistance(),
                        p.count(), p.spread(), p.volleys(), p.volleyInterval(), p.detonate(), ElementFx.particle(p.trail(), el, s.paint()),
                        s.keepDisplay() ? p.display() : ElementFx.display(p.display(), el), p.returns(), p.detonateActions());
                case Delivery.Dash d -> new Delivery.Dash(d.distance(), d.ticks(), d.backward(), d.lift(), d.hitRadius(), d.pathActions(),
                        ElementFx.particle(d.trail(), el, s.paint()), d.toTarget(), d.stopShort());
                case Delivery.Leap l -> new Delivery.Leap(l.ticks(), ElementFx.particle(l.trail(), el, s.paint()));
                case Delivery.Flank k -> new Delivery.Flank(new Delivery.Dash(k.retreat().distance(), k.retreat().ticks(), true, k.retreat().lift(),
                        0, List.of(), ElementFx.particle(k.retreat().trail(), el, s.paint())), k.retreatActions());
                default -> w.delivery;
            };
            w.element = el;
        }
    }

    // ------------------------------------------------------------------ numbers

    private static void scale(Work w, EngravingChange.Scale s) {
        if (s.power() != 1) {
            UnaryOperator<SkillAction> p = power(s.power());
            w.actions = mapAll(w.actions, p);
            w.onCast = mapAll(w.onCast, p);
            w.delivery = mapDelivery(w.delivery, p);
        }
        if (s.cooldown() != 1) w.cooldown = times(w.cooldown, s.cooldown());
        if (s.cost() != 1) w.cost = times(w.cost, s.cost());
        if (s.castTime() != 1) w.castTime = times(w.castTime, s.castTime());
    }

    /**
     * A skill as another class casts it after resonance crossing: status effects it applies last {@code f} as long
     * with {@code f} of the stacks (at least one), and the lending class's own resource (tempo) is not gained at all.
     * Damage, heal and shield are scaled at cast time ({@code SkillOverlay.powerFactor}); without this, debuffs
     * such as shock and the tempo empower would come across at full strength and make them the only sensible borrow.
     */
    public static SkillDef borrowed(SkillDef def, double f) {
        if (def == null || f >= 1) return def;
        UnaryOperator<SkillAction> shorter = a -> {
            if (!(a instanceof SkillAction.Status st) || CrossRules.CLASS_RESOURCES.contains(st.effect())) return a;
            int stacks = st.stacks() <= 1 ? st.stacks() : Math.max(1, (int) Math.round(st.stacks() * f));
            return new SkillAction.Status(st.selector(), st.effect(), times(st.duration(), f), stacks, st.chance(), st.hit(), st.stacksFrom());
        };
        return new SkillDef(def.id(), def.classId(), def.spec(), def.name(), def.description(), def.icon(), def.material(), def.level(),
                def.rankStep(), def.cost(), def.cooldown(), def.castTime(), def.castSlow(), def.aim(), def.range(),
                mapDelivery(def.delivery(), shorter), withoutResources(mapAll(def.onCast(), shorter)),
                withoutResources(mapAll(def.actions(), shorter)), def.tags(), def.variants());
    }

    /** Drops gains and removals of class resources (also behind a condition), through zones, delays and chains. */
    static List<SkillAction> withoutResources(List<SkillAction> list) {
        List<SkillAction> out = new ArrayList<>(list.size());
        for (SkillAction a : list) {
            SkillAction inner = a instanceof SkillAction.When w ? w.action() : a;
            if (inner instanceof SkillAction.Status st && CrossRules.CLASS_RESOURCES.contains(st.effect())) continue;
            if (inner instanceof SkillAction.RemoveStatus r && CrossRules.CLASS_RESOURCES.contains(r.effect())) continue;
            out.add(switch (a) {
                case SkillAction.Zone z -> new SkillAction.Zone(z.radius(), z.duration(), z.interval(), z.follow(), z.trigger(),
                        z.armTicks(), z.maxTriggers(), z.at(), z.limit(), withoutResources(z.actions()), z.ring(), z.display());
                case SkillAction.Delay d -> new SkillAction.Delay(d.ticks(), d.telegraphRadius(), d.telegraph(), withoutResources(d.actions()));
                case SkillAction.Chain c -> new SkillAction.Chain(c.jumps(), c.range(), c.falloff(), c.jumpDelay(),
                        withoutResources(c.actions()), c.link());
                case SkillAction.Dart d -> new SkillAction.Dart(d.range(), d.reach(), withoutResources(d.actions()));
                default -> a;
            });
        }
        return List.copyOf(out);
    }

    /** Multiplies damage, heal and shield coefficients. */
    static UnaryOperator<SkillAction> power(double f) {
        return a -> switch (a) {
            case SkillAction.Damage d -> new SkillAction.Damage(d.selector(), times(d.coefficient(), f), d.element(), d.dot(),
                    d.canCrit(), d.ignoreArmor(), d.basic(), d.hit());
            case SkillAction.Heal h -> new SkillAction.Heal(h.selector(), times(h.coefficient(), f), times(h.percent(), f), h.hit());
            case SkillAction.Shield sh -> new SkillAction.Shield(sh.selector(), times(sh.coefficient(), f), times(sh.percent(), f),
                    sh.duration(), sh.hit());
            default -> a;
        };
    }

    public static Scaled times(Scaled s, double f) {
        if (s == null || f == 1) return s;
        double[] v = new double[Scaled.MAX_RANK];
        for (int i = 0; i < v.length; i++) v[i] = round(s.at(i + 1) * f);
        return Scaled.of(v);
    }

    private static double round(double v) {
        return Math.round(v * 10000.0) / 10000.0;
    }

    // ------------------------------------------------------------------ form

    private static void form(Work w, EngravingChange.Form f) {
        switch (f.type()) {
            case ZONE -> {
                List<SkillAction> once = new ArrayList<>();
                List<SkillAction> pulse = new ArrayList<>();
                for (SkillAction a : w.actions) {
                    if (a instanceof SkillAction.Sound || a instanceof SkillAction.Particles || a instanceof SkillAction.Show
                            || a instanceof SkillAction.Drawn || a instanceof SkillAction.Rubble || a instanceof SkillAction.Rain
                            || a instanceof SkillAction.Knockback || a instanceof SkillAction.Zone) once.add(a);
                    else if (repeatable(a)) pulse.add(a);
                }
                List<SkillAction> pulsed = mapAll(mapAll(pulse, power(f.power())), toArea(f.radius()));
                SkillAction zone = new SkillAction.Zone(f.radius(), Scaled.constant(f.duration()), Math.max(5, f.interval()), false,
                        SkillAction.Zone.Trigger.PULSE, 0, 0, Selector.Anchor.ORIGIN, Math.max(1, f.limit()), pulsed,
                        ElementFx.ring(w.element, f.radius()), null);
                once.add(zone);
                w.actions = List.copyOf(once);
                if (w.delivery instanceof Delivery.Projectile p && !p.detonate()) {
                    w.delivery = new Delivery.Projectile(p.speed(), p.gravity(), 0, p.hitRadius(), p.maxDistance(), p.count(), p.spread(),
                            p.volleys(), p.volleyInterval(), true, p.trail(), p.display(), p.returns(), p.detonateActions());
                }
            }
            case CHAIN -> {
                List<SkillAction> per = mapAll(w.actions.stream().filter(EngravingApplier::repeatable).toList(), toPrimary());
                SkillAction chain = new SkillAction.Chain(Scaled.constant(Math.max(2, f.jumps())), f.range() > 0 ? f.range() : 6,
                        f.falloff() > 0 ? f.falloff() : 0.8, 3, mapAll(per, power(f.power() > 0 ? f.power() : 1)), ElementFx.link(w.element));
                List<SkillAction> out = new ArrayList<>();
                for (SkillAction a : w.actions) if (!repeatable(a)) out.add(a);
                out.add(chain);
                w.actions = List.copyOf(out);
            }
            case ECHO -> {
                List<SkillAction> again = mapAll(w.actions.stream().filter(a -> repeatable(a) || a instanceof SkillAction.Particles).toList(),
                        power(f.power()));
                // an explicit radius spreads the echo from the struck target to everything around that spot
                if (f.radius() > 0) again = mapAll(again, toArea(f.radius()));
                double r = f.radius() > 0 ? f.radius() : 2.5;
                w.actions = concat(w.actions, List.of(new SkillAction.Delay(Math.max(5, f.delay()), r, ElementFx.telegraph(w.element, r), again)));
            }
            case PROJECTILE -> {
                Fx.Particle trail = new Fx.Particle(ElementFx.particleFor(w.element == null ? Element.PHYSICAL : w.element), null, 1f,
                        Fx.Shape.POINT, Fx.At.ORIGIN, 0, 0, 0, 0, 0, 1, 2, 0.05, 0, 0);
                double dist = f.distance() > 0 ? f.distance() : Math.max(12, w.range);
                w.delivery = new Delivery.Projectile(f.speed() > 0 ? f.speed() : 1.4, 0, f.pierce(), 0.6, dist, 1, 0, 1, 0, false, trail,
                        ElementFx.display(new Fx.Display("", "", 0.7f, 0, false), w.element == null ? Element.PHYSICAL : w.element));
                w.aim = SkillDef.Aim.DIRECTION;
                w.range = 0;
                if (f.power() > 0 && f.power() != 1) w.actions = mapAll(w.actions, power(f.power()));
            }
            case VOLLEY -> {
                if (w.delivery instanceof Delivery.Projectile p) {
                    w.delivery = new Delivery.Projectile(p.speed(), p.gravity(), p.pierce(), p.hitRadius(), p.maxDistance(),
                            p.count() + Math.max(1, f.count()), f.spread() > 0 ? f.spread() : Math.max(p.spread(), 24), p.volleys(),
                            p.volleyInterval(), p.detonate(), p.trail(), p.display(), p.returns(), p.detonateActions());
                    w.actions = mapAll(w.actions, power(f.power() > 0 ? f.power() : 1));
                }
            }
            case PIERCE -> {
                if (w.delivery instanceof Delivery.Projectile p) {
                    w.delivery = new Delivery.Projectile(p.speed(), p.gravity(), f.pierce(), p.hitRadius(), p.maxDistance(), p.count(),
                            p.spread(), p.volleys(), p.volleyInterval(), p.detonate(), p.trail(), p.display(), p.returns(), p.detonateActions());
                    if (f.power() > 0 && f.power() != 1) w.actions = mapAll(w.actions, power(f.power()));
                }
            }
            case NOVA -> {
                w.aim = SkillDef.Aim.SELF;
                w.range = 0;
                w.delivery = new Delivery.Instant();
                w.actions = mapAll(mapAll(w.actions, toCaster(f.radius())), power(f.power() > 0 ? f.power() : 1));
            }
        }
    }

    /** Actions worth repeating in a zone/chain/echo (no displacement, mana, nested zones or pure audio). */
    static boolean repeatable(SkillAction a) {
        return switch (a) {
            case SkillAction.Damage d -> true;
            case SkillAction.Status s -> true;
            case SkillAction.Heal h -> true;
            case SkillAction.Shield s -> true;
            case SkillAction.RemoveStatus r -> true;
            case SkillAction.Cleanse c -> true;
            case SkillAction.When w -> repeatable(w.action());
            case SkillAction.ScaleByStacks s -> repeatable(s.action());
            // delayed impacts (bells, slams) repeat as a whole, so their wind-up stays part of the echo
            case SkillAction.Delay d -> d.actions().stream().anyMatch(EngravingApplier::repeatable);
            default -> false;
        };
    }

    /** Primary-target selectors become a circle of {@code radius} at the zone centre. */
    private static UnaryOperator<SkillAction> toArea(double radius) {
        return a -> reselect(a, sel -> sel.target() == Selector.Target.PRIMARY || (sel.isArea() && sel.anchor() != Selector.Anchor.CASTER)
                ? new Selector(Selector.Target.AREA, sel.who(), Selector.Shape.CIRCLE, radius, 0, 0, 0, Selector.Anchor.ORIGIN,
                Selector.DEFAULT_MAX, sel.includeSelf(), false) : sel);
    }

    /** Area selectors (except caster-centred) become the chained entity. */
    private static UnaryOperator<SkillAction> toPrimary() {
        return a -> reselect(a, sel -> sel.isArea() && sel.anchor() != Selector.Anchor.CASTER ? Selector.primary(sel.who()) : sel);
    }

    /** Selectors around the impact/primary become a circle around the caster. */
    private static UnaryOperator<SkillAction> toCaster(double radius) {
        return a -> reselect(a, sel -> sel.target() == Selector.Target.SELF ? sel
                : new Selector(Selector.Target.AREA, sel.who(), Selector.Shape.CIRCLE, radius > 0 ? radius : Math.max(3, sel.reach()),
                0, 0, 0, Selector.Anchor.CASTER, sel.isArea() ? sel.max() : Selector.DEFAULT_MAX, sel.includeSelf(), false));
    }

    private static SkillAction reselect(SkillAction a, UnaryOperator<Selector> f) {
        return switch (a) {
            case SkillAction.Damage d -> d.selector() == null ? a : new SkillAction.Damage(f.apply(d.selector()), d.coefficient(), d.element(),
                    d.dot(), d.canCrit(), d.ignoreArmor(), d.basic(), d.hit());
            case SkillAction.Status s -> s.selector() == null ? a : new SkillAction.Status(f.apply(s.selector()), s.effect(), s.duration(),
                    s.stacks(), s.chance(), s.hit(), s.stacksFrom());
            case SkillAction.Heal h -> h.selector() == null ? a : new SkillAction.Heal(f.apply(h.selector()), h.coefficient(), h.percent(), h.hit());
            case SkillAction.Shield sh -> sh.selector() == null ? a : new SkillAction.Shield(f.apply(sh.selector()), sh.coefficient(),
                    sh.percent(), sh.duration(), sh.hit());
            case SkillAction.RemoveStatus r -> r.selector() == null ? a : new SkillAction.RemoveStatus(f.apply(r.selector()), r.effect(), r.stacks());
            case SkillAction.Cleanse c -> c.selector() == null ? a : new SkillAction.Cleanse(f.apply(c.selector()), c.hit());
            case SkillAction.Knockback k -> k.selector() == null ? a : new SkillAction.Knockback(f.apply(k.selector()), k.strength(),
                    k.vertical(), k.pull(), k.fromCaster(), k.players());
            case SkillAction.Taunt t -> t.selector() == null ? a : new SkillAction.Taunt(f.apply(t.selector()), t.duration());
            default -> a;
        };
    }

    // ------------------------------------------------------------------ traversal

    /** Applies {@code leaf} to every action, nested ones first (zones, delays, chains, conditions, guards). */
    public static List<SkillAction> mapAll(List<SkillAction> list, UnaryOperator<SkillAction> leaf) {
        if (list == null || list.isEmpty()) return list == null ? List.of() : list;
        List<SkillAction> out = new ArrayList<>(list.size());
        for (SkillAction a : list) out.add(map(a, leaf));
        return List.copyOf(out);
    }

    static SkillAction map(SkillAction a, UnaryOperator<SkillAction> leaf) {
        SkillAction inner = switch (a) {
            case SkillAction.Zone z -> new SkillAction.Zone(z.radius(), z.duration(), z.interval(), z.follow(), z.trigger(), z.armTicks(),
                    z.maxTriggers(), z.at(), z.limit(), mapAll(z.actions(), leaf), z.ring(), z.display());
            case SkillAction.Delay d -> new SkillAction.Delay(d.ticks(), d.telegraphRadius(), d.telegraph(), mapAll(d.actions(), leaf));
            case SkillAction.Chain c -> new SkillAction.Chain(c.jumps(), c.range(), c.falloff(), c.jumpDelay(), mapAll(c.actions(), leaf), c.link());
            case SkillAction.Dart d -> new SkillAction.Dart(d.range(), d.reach(), mapAll(d.actions(), leaf));
            case SkillAction.When w -> new SkillAction.When(w.condition(), map(w.action(), leaf));
            case SkillAction.ScaleByStacks s -> new SkillAction.ScaleByStacks(s.effect(), s.ofCaster(), s.perStack(), s.max(), map(s.action(), leaf));
            case SkillAction.Guard g -> new SkillAction.Guard(g.duration(), g.reduction(), g.counterRange(), g.maxCounters(), mapAll(g.counter(), leaf));
            default -> a;
        };
        return leaf.apply(inner);
    }

    static Delivery mapDelivery(Delivery d, UnaryOperator<SkillAction> leaf) {
        return switch (d) {
            case Delivery.Projectile p -> p.detonateActions().isEmpty() ? p : p.withDetonateActions(mapAll(p.detonateActions(), leaf));
            case Delivery.Dash x -> new Delivery.Dash(x.distance(), x.ticks(), x.backward(), x.lift(), x.hitRadius(), mapAll(x.pathActions(), leaf),
                    x.trail(), x.toTarget(), x.stopShort());
            case Delivery.Flank k -> new Delivery.Flank(k.retreat(), mapAll(k.retreatActions(), leaf));
            case Delivery.Blink b -> new Delivery.Blink(b.distance(), mapAll(b.departActions(), leaf));
            default -> d;
        };
    }

    private static List<SkillAction> concat(List<SkillAction> a, List<SkillAction> b) {
        if (b == null || b.isEmpty()) return a;
        List<SkillAction> out = new ArrayList<>(a);
        out.addAll(b);
        return List.copyOf(out);
    }

    /** The element of the first non-basic damage action (nested included), physical when none. */
    public static Element mainElement(List<SkillAction> actions) {
        Element[] found = {null};
        mapAll(actions, a -> {
            if (found[0] == null && a instanceof SkillAction.Damage d && !d.basic()) found[0] = d.element();
            return a;
        });
        return found[0] == null ? Element.PHYSICAL : found[0];
    }

    /** True when any damage action exists (nested and delivery actions included). */
    public static boolean hasDamage(SkillDef def) {
        boolean[] f = {false};
        UnaryOperator<SkillAction> probe = a -> {
            if (a instanceof SkillAction.Damage) f[0] = true;
            return a;
        };
        mapAll(def.actions(), probe);
        mapAll(def.onCast(), probe);
        mapDelivery(def.delivery(), probe);
        return f[0];
    }

    /** Status effect ids used anywhere in the skill. */
    public static java.util.Set<String> statuses(SkillDef def) {
        java.util.Set<String> out = new java.util.HashSet<>();
        UnaryOperator<SkillAction> probe = a -> {
            if (a instanceof SkillAction.Status s) out.add(s.effect());
            return a;
        };
        mapAll(def.actions(), probe);
        mapAll(def.onCast(), probe);
        mapDelivery(def.delivery(), probe);
        return out;
    }
}
