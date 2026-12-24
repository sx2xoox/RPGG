package gg.resona.clazz.engine;

import gg.resona.clazz.skill.Delivery;
import gg.resona.clazz.skill.Scaled;
import gg.resona.clazz.skill.Selector;
import gg.resona.clazz.skill.SkillAction;
import gg.resona.clazz.skill.SkillDef;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.DoubleFunction;

/**
 * Generates the numeric part of skill tooltips from the skill's actions, showing the current rank's
 * value and, when {@code next} is set, the next rank's value. Text lives in lang {@code clazz.desc.*}.
 */
public final class SkillDescriber {

    /** Whole percent; one decimal below 10% so small values that change with rank (4.8% → 5.2%) stay readable. */
    private static final DoubleFunction<String> PCT = v -> (Math.abs(v) < 0.1 ? Formats.decimal(v * 100) : Formats.integer(v * 100)) + "%";
    /** Durations from content: two decimals so 1.25 s does not read 1.2 s (one-decimal rounding is half-even). */
    private static final DoubleFunction<String> SEC = v -> Formats.decimal2(v) + "초";
    /** Cooldowns after the character's cooldown reduction: one decimal (88.5초, not 88.53초). */
    private static final DoubleFunction<String> SEC1 = v -> Formats.decimal(v) + "초";
    private static final DoubleFunction<String> NUM = Formats::decimal;

    private SkillDescriber() {
    }

    /** Cost / cooldown / cast-time line values. {@code rank} 0 previews rank 1. */
    public static List<Component> header(SkillDef s, int rank, boolean showNext, long cooldownMillis, long nextCooldownMillis) {
        return header(s, rank, showNext, cooldownMillis, nextCooldownMillis, 1);
    }

    /** As {@link #header(SkillDef, int, boolean, long, long)} with the character's mana cost factor (talents). */
    public static List<Component> header(SkillDef s, int rank, boolean showNext, long cooldownMillis, long nextCooldownMillis,
                                         double costFactor) {
        int r = Math.max(1, rank);
        int n = Math.min(Scaled.MAX_RANK, r + 1);
        boolean next = showNext && rank >= 1 && rank < Scaled.MAX_RANK;
        List<Component> out = new ArrayList<>();
        double f = Math.clamp(costFactor, 0, 1);
        double cost = s.cost().at(r) * f;
        double nextCost = s.cost().at(n) * f;
        out.add(line("clazz.desc.cost", pair(cost, nextCost, NUM, next && cost != nextCost)));
        out.add(line("clazz.desc.cooldown", pair(cooldownMillis / 1000.0, nextCooldownMillis / 1000.0, SEC1, next && cooldownMillis != nextCooldownMillis)));
        Component timing;
        if (s.delivery() instanceof Delivery.Channel ch) {
            timing = line("clazz.desc.channel", pair(ch.duration().at(r), ch.duration().at(n), SEC, next && changes(ch.duration(), r, n)),
                    Text.ph("interval", Formats.decimal(ch.interval() / 20.0)));
        } else if (s.castTime().at(r) > 0) {
            timing = line("clazz.desc.cast_time", pair(s.castTime().at(r), s.castTime().at(n), SEC, next && changes(s.castTime(), r, n)));
        } else {
            timing = Messages.item("clazz.desc.instant");
        }
        // range rides on the timing line ("즉시 시전 · 사거리 10칸"): one line fewer keeps the tallest tooltips on screen
        if (s.range() > 0 && s.aim() != SkillDef.Aim.DIRECTION && s.aim() != SkillDef.Aim.SELF) {
            timing = timing.append(line("clazz.desc.range_tail", Component.text(Formats.decimal(s.range()))));
        }
        out.add(timing);
        return out;
    }

    /** Effect lines: what the skill does at {@code rank}, with the next rank's numbers when {@code showNext}. */
    public static List<Component> effects(SkillDef s, int rank, boolean showNext, EffectNames names) {
        int r = Math.max(1, rank);
        int n = Math.min(Scaled.MAX_RANK, r + 1);
        boolean next = showNext && rank >= 1 && rank < Scaled.MAX_RANK;
        Set<String> seen = new LinkedHashSet<>();
        List<Component> out = new ArrayList<>();
        switch (s.delivery()) {
            case Delivery.Projectile p -> {
                if (p.count() * p.volleys() > 1) add(out, seen, line("clazz.desc.projectiles", Component.text(p.count() * p.volleys())));
                if (p.pierce() < 0) add(out, seen, Messages.item("clazz.desc.pierce_all"));
                else if (p.pierce() > 0) add(out, seen, line("clazz.desc.pierce", Component.text(p.pierce())));
                if (p.returns()) add(out, seen, Messages.item("clazz.desc.returns"));
                if (p.ramp() > 0) add(out, seen, line("clazz.desc.ramp", Component.text(PCT.apply(p.ramp()))));
            }
            case Delivery.Dash d -> {
                String key = d.toTarget() ? "clazz.desc.dash_target" : d.backward() ? "clazz.desc.dash_back" : "clazz.desc.dash";
                add(out, seen, line(key, Component.text(Formats.decimal(d.distance()))));
                describe(d.pathActions(), r, n, next, out, seen, names, 0);
            }
            case Delivery.Leap l -> add(out, seen, Messages.item("clazz.desc.leap"));
            case Delivery.Flank f -> {
                add(out, seen, Messages.item("clazz.desc.flank"));
                describe(s.onCast(), r, n, next, out, seen, names, 0);
                describe(s.actions(), r, n, next, out, seen, names, 0);
                add(out, seen, line("clazz.desc.flank_retreat", Component.text(Formats.decimal(f.retreat().distance()))));
                describe(f.retreatActions(), r, n, next, out, new LinkedHashSet<>(), names, 1);
                return out;
            }
            case Delivery.Blink b -> {
                add(out, seen, line("clazz.desc.blink", Component.text(Formats.decimal(b.distance()))));
                if (b.recall() > 0) add(out, seen, line("clazz.desc.recall", Component.text(Formats.decimal(b.recall()))));
                describe(b.departActions(), r, n, next, out, seen, names, 0);
            }
            default -> {
            }
        }
        describe(s.actions(), r, n, next, out, seen, names, 0);
        if (s.delivery() instanceof Delivery.Projectile p && !p.detonateActions().isEmpty()) {
            add(out, seen, Messages.item("clazz.desc.detonate"));
            describe(p.detonateActions(), r, n, next, out, seen, names, 1);
        }
        return out;
    }

    /** Lookup of status-effect display names (combat lang). */
    @FunctionalInterface
    public interface EffectNames {
        String name(String effectId);
    }

    /** Index of the next action that is more than a picture or a sound. */
    private static int next(List<SkillAction> actions, int i) {
        int j = i + 1;
        while (j < actions.size() && decor(actions.get(j))) j++;
        return j;
    }

    private static boolean decor(SkillAction a) {
        return a instanceof SkillAction.Drawn || a instanceof SkillAction.Sound || a instanceof SkillAction.Particles
                || a instanceof SkillAction.Show || a instanceof SkillAction.Rain || a instanceof SkillAction.Rubble;
    }

    /** Two rounds of the same damage, heals and effects added up, or null when they differ in kind. Offsets are dropped. */
    private static List<SkillAction> sum(List<SkillAction> a, List<SkillAction> b) {
        List<SkillAction> x = a.stream().filter(e -> !decor(e)).toList(), y = b.stream().filter(e -> !decor(e)).toList();
        if (x.size() != y.size()) return null;
        List<SkillAction> out = new ArrayList<>();
        for (int k = 0; k < x.size(); k++) {
            SkillAction other = y.get(k);
            switch (x.get(k)) {
                case SkillAction.Damage p when other instanceof SkillAction.Damage q && p.element() == q.element() && p.dot() == q.dot()
                        && p.ignoreArmor() == q.ignoreArmor() && p.basic() == q.basic() && p.selector().target() == q.selector().target() ->
                        out.add(new SkillAction.Damage(new Selector(p.selector().target(), p.selector().who(), Selector.Shape.CIRCLE, q.selector().radius(),
                                0, 0, 0, p.selector().anchor(), p.selector().max(), p.selector().includeSelf(), false),
                                plus(p.coefficient(), q.coefficient()), p.element(), p.dot(), p.canCrit(), p.ignoreArmor(), p.basic(), p.hit()));
                case SkillAction.Heal p when other instanceof SkillAction.Heal q ->
                        out.add(new SkillAction.Heal(p.selector(), plus(p.coefficient(), q.coefficient()), plus(p.percent(), q.percent()), p.hit()));
                case SkillAction.Status p when other instanceof SkillAction.Status q && p.effect().equals(q.effect())
                        && p.duration().equals(q.duration()) && p.chance().equals(q.chance()) -> out.add(p);
                default -> {
                    return null;
                }
            }
        }
        return out;
    }

    private static Scaled plus(Scaled a, Scaled b) {
        double[] v = new double[Scaled.MAX_RANK];
        for (int k = 0; k < v.length; k++) v[k] = a.at(k + 1) + b.at(k + 1);
        return Scaled.of(v);
    }

    private static void describe(List<SkillAction> actions, int r, int n, boolean next, List<Component> out, Set<String> seen,
                                 EffectNames names, int depth) {
        String indent = depth == 0 ? "" : "  ".repeat(depth);
        for (int i = 0; i < actions.size(); i++) {
            SkillAction a = actions.get(i);
            Component c = switch (a) {
                case SkillAction.Damage d -> {
                    damage(d, r, n, next, null, null, out, seen, indent);
                    yield null;
                }
                case SkillAction.Heal h -> support("clazz.desc.heal", h.coefficient(), h.percent(), r, n, next);
                case SkillAction.Shield sh -> line("clazz.desc.shield_line", support("clazz.desc.shield", sh.coefficient(), sh.percent(), r, n, next),
                        Text.ph("duration", pair(sh.duration().at(r), sh.duration().at(n), SEC, next && changes(sh.duration(), r, n))));
                case SkillAction.Status st -> {
                    Component dur = st.duration().at(r) > 0
                            ? pair(st.duration().at(r), st.duration().at(n), SEC, next && changes(st.duration(), r, n))
                            : Messages.get("clazz.desc.default_duration");
                    String key = st.chance().at(r) < 1 ? "clazz.desc.status_chance" : "clazz.desc.status";
                    Component stacks = st.stacksFrom() != null
                            ? Messages.get(st.stacksFrom().ofCaster() ? "clazz.desc.stacks_from" : "clazz.desc.stacks_from_target",
                                    Text.ph("effect", names.name(st.stacksFrom().effect())))
                            : st.stacks() > 1 ? Messages.get("clazz.desc.stacks", Text.ph("n", st.stacks())) : Component.empty();
                    yield line(key, dur, Text.ph("effect", names.name(st.effect())),
                            Text.ph("chance", pair(st.chance().at(r), st.chance().at(n), PCT, next && changes(st.chance(), r, n))),
                            Text.ph("stacks", stacks));
                }
                case SkillAction.Cleanse cl -> cl.max() > 0 ? line("clazz.desc.cleanse_some", Component.text(cl.max())) : Messages.item("clazz.desc.cleanse");
                case SkillAction.Knockback k -> Messages.item(k.pull() ? "clazz.desc.pull" : "clazz.desc.knockback");
                case SkillAction.Taunt t -> line("clazz.desc.taunt", pair(t.duration().at(r), t.duration().at(n), SEC, next && changes(t.duration(), r, n)));
                case SkillAction.RestoreMana m -> {
                    boolean flat = m.flat().at(r) > 0;
                    boolean pct = m.percent().at(r) > 0;
                    Component f = pair(m.flat().at(r), m.flat().at(n), v -> Formats.integer(v), next && changes(m.flat(), r, n));
                    Component p = pair(m.percent().at(r), m.percent().at(n), PCT, next && changes(m.percent(), r, n));
                    yield flat && pct ? line("clazz.desc.mana_both", f, Text.ph("percent", p))
                            : pct ? line("clazz.desc.mana_percent", p) : line("clazz.desc.mana", f);
                }
                case SkillAction.Zone z -> {
                    Component zl = line(z.trigger() == SkillAction.Zone.Trigger.ENTER ? "clazz.desc.trap" : "clazz.desc.zone",
                            pair(z.duration().at(r), z.duration().at(n), SEC, next && changes(z.duration(), r, n)),
                            Text.ph("radius", Formats.decimal(z.radius())),
                            Text.ph("interval", Formats.decimal(z.interval() / 20.0)));
                    add(out, seen, indent(indent, zl));
                    describe(z.actions(), r, n, next, out, new LinkedHashSet<>(), names, depth + 1);
                    if (z.answer() != null) add(out, new LinkedHashSet<>(), indent("  ".repeat(depth + 1), line("clazz.desc.answer",
                            pair(z.answer().at(r), z.answer().at(n), PCT, next && changes(z.answer(), r, n)))));
                    yield null;
                }
                case SkillAction.Delay d -> {
                    // each nested block dedupes on its own: identical hits in successive delays are separate hits.
                    // A run of delays with the same lines shares one block whose header lists every time
                    // ("0.2 · 0.4 · 0.6초 뒤 발동"), so a four-hit flurry does not repeat the same hit three times.
                    List<Component> body = new ArrayList<>();
                    describe(d.actions(), r, n, next, body, new LinkedHashSet<>(), names, depth + 1);
                    // a delay that only plays particles or sounds (a closing ring, an echo flash) says nothing to the player
                    if (body.isEmpty()) yield null;
                    List<String> times = new ArrayList<>(List.of(Formats.decimal2(d.ticks() / 20.0)));
                    List<SkillAction> sum = d.actions();
                    boolean total = false;
                    for (int j = next(actions, i); j < actions.size() && actions.get(j) instanceof SkillAction.Delay d2; j = next(actions, j)) {
                        List<Component> other = new ArrayList<>();
                        describe(d2.actions(), r, n, next, other, new LinkedHashSet<>(), names, depth + 1);
                        if (!plain(other).equals(plain(body)) || total) {
                            // the same hit growing or walking away from the caster: one block with everything added up
                            List<SkillAction> added = sum(sum, d2.actions());
                            if (added == null) break;
                            total = true;
                            sum = added;
                        } else {
                            List<SkillAction> added = sum(sum, d2.actions());
                            if (added != null) sum = added;
                        }
                        times.add(Formats.decimal2(d2.ticks() / 20.0));
                        i = j;
                    }
                    if (total) {
                        body.clear();
                        describe(sum, r, n, next, body, new LinkedHashSet<>(), names, depth + 1);
                    }
                    add(out, seen, indent(indent, line(total ? "clazz.desc.delay_total" : "clazz.desc.delay", Component.text(String.join(" · ", times)))));
                    out.addAll(body);
                    if (d.passOn() > 0) add(out, seen, indent(indent, line("clazz.desc.pass_on", Component.text(Formats.decimal(d.passOn())))));
                    yield null;
                }
                case SkillAction.Chain ch -> {
                    add(out, seen, indent(indent, line(ch.allies() ? "clazz.desc.chain_allies" : "clazz.desc.chain",
                            pair(ch.jumps().at(r), ch.jumps().at(n), NUM, next && changes(ch.jumps(), r, n)),
                            Text.ph("falloff", PCT.apply(ch.falloff())))));
                    describe(ch.actions(), r, n, next, out, new LinkedHashSet<>(), names, depth + 1);
                    yield null;
                }
                case SkillAction.Hasten h -> line("clazz.desc.hasten", pair(h.seconds().at(r), h.seconds().at(n), SEC, next && changes(h.seconds(), r, n)));
                case SkillAction.Rewind w -> {
                    add(out, seen, indent(indent, line("clazz.desc.rewind", pair(w.share().at(r), w.share().at(n), PCT, next && changes(w.share(), r, n)),
                            Text.ph("time", Formats.decimal(w.ticks() / 20.0)))));
                    describe(w.actions(), r, n, next, out, new LinkedHashSet<>(), names, depth + 1);
                    yield null;
                }
                case SkillAction.Hop h -> line("clazz.desc.hop", Component.text(Formats.decimal(h.distance())));
                case SkillAction.Dart d -> {
                    add(out, seen, indent(indent, line("clazz.desc.dart", Component.text(Formats.decimal(d.range())))));
                    describe(d.actions(), r, n, next, out, new LinkedHashSet<>(), names, depth + 1);
                    yield null;
                }
                case SkillAction.Particles p -> null;
                case SkillAction.Sound so -> null;
                case SkillAction.Show sh -> null;
                case SkillAction.Drawn dr -> null;
                case SkillAction.Rubble ru -> null;
                case SkillAction.Rain ra -> null;
                case SkillAction.RemoveStatus rs -> line("clazz.desc.remove_status", Component.text(names.name(rs.effect())));
                case SkillAction.When w -> {
                    Component cond = condition(w.condition(), names);
                    // a conditional damage line keeps the shared "N~M칸 앞에서" header of an offset hit instead of
                    // prefixing the condition to the header and to the hit line
                    if (w.action() instanceof SkillAction.Damage d) {
                        damage(d, r, n, next, cond, null, out, seen, indent);
                    } else if (w.action() instanceof SkillAction.ScaleByStacks sb && sb.action() instanceof SkillAction.Damage d) {
                        damage(d, r, n, next, cond, scaleSuffix(sb, names), out, seen, indent);
                    } else {
                        for (Component inner : single(w.action(), r, n, next, names)) {
                            add(out, seen, indent(indent, cond == null ? inner : Text.noItalic(cond.append(inner))));
                        }
                    }
                    yield null;
                }
                case SkillAction.ScaleByStacks sb -> {
                    Component suffix = scaleSuffix(sb, names);
                    if (sb.action() instanceof SkillAction.Damage d) {
                        damage(d, r, n, next, null, suffix, out, seen, indent);
                    } else {
                        for (Component inner : single(sb.action(), r, n, next, names)) add(out, seen, indent(indent, inner.append(suffix)));
                    }
                    yield null;
                }
                case SkillAction.Guard g -> {
                    add(out, seen, indent(indent, line("clazz.desc.guard",
                            pair(g.duration().at(r), g.duration().at(n), SEC, next && changes(g.duration(), r, n)),
                            Text.ph("reduction", PCT.apply(g.reduction())))));
                    if (!g.counter().isEmpty() && g.maxCounters() > 0) {
                        add(out, seen, indent(indent, line("clazz.desc.guard_counter", Component.text(g.maxCounters()),
                                Text.ph("range", Formats.decimal(g.counterRange())))));
                        describe(g.counter(), r, n, next, out, new LinkedHashSet<>(), names, depth + 1);
                    }
                    yield null;
                }
            };
            if (c != null) add(out, seen, indent(indent, c));
        }
    }

    /**
     * One damage line, optionally with a condition in front and a stack-scaling note after it. A hit centred
     * ahead of the caster (whip tip) gets its own "N~M칸 앞에서" header line (shared by the hits at that spot)
     * with the hit indented under it, because a suffix pushed the damage line past the tooltip width.
     */
    private static void damage(SkillAction.Damage d, int r, int n, boolean next, Component prefix, Component suffix,
                               List<Component> out, Set<String> seen, String indent) {
        Component dl = line(d.dot() ? "clazz.desc.damage_dot" : "clazz.desc.damage",
                pair(d.coefficient().at(r), d.coefficient().at(n), PCT, next && changes(d.coefficient(), r, n)),
                Text.ph("element", Messages.get("combat.element." + d.element().name().toLowerCase(Locale.ROOT))
                        .color(Text.color(d.element().name().toLowerCase(Locale.ROOT)))));
        if (prefix != null) dl = Text.noItalic(prefix.append(dl));
        if (suffix != null) dl = dl.append(suffix);
        if (d.selector() != null && d.selector().offset() > 0) {
            // the hit circle as a distance band (offset ± radius, to half a block), the way skill descriptions
            // name it ("채찍 끝(8~11칸)"); the bare centre ("9.5칸 앞에서") matched no description
            double from = Math.max(0, Math.round((d.selector().offset() - d.selector().radius()) * 2) / 2.0);
            double to = Math.round((d.selector().offset() + d.selector().radius()) * 2) / 2.0;
            add(out, seen, indent(indent, Messages.item("clazz.desc.offset", Text.ph("from", Formats.decimal(from)),
                    Text.ph("to", Formats.decimal(to)))));
            add(out, seen, indent(indent + "  ", dl));
        } else {
            add(out, seen, indent(indent, dl));
        }
    }

    private static Component scaleSuffix(SkillAction.ScaleByStacks sb, EffectNames names) {
        return Messages.get("clazz.desc.scale_by_stacks", Text.ph("effect", names.name(sb.effect())),
                Text.ph("per", PCT.apply(sb.perStack())), Text.ph("max", sb.max()));
    }

    /** Lines of one wrapped action (no dedupe against the outer list). */
    private static List<Component> single(SkillAction a, int r, int n, boolean next, EffectNames names) {
        List<Component> tmp = new ArrayList<>();
        describe(List.of(a), r, n, next, tmp, new LinkedHashSet<>(), names, 0);
        return tmp;
    }

    private static Component condition(SkillAction.Condition c, EffectNames names) {
        return switch (c) {
            case SkillAction.Condition.HasStatus hs -> Messages.get(hs.ofCaster() ? "clazz.desc.when.caster_status" : "clazz.desc.when.status",
                    Text.ph("effect", names.name(hs.effect())), Text.ph("n", hs.minStacks()));
            case SkillAction.Condition.PreviousSkill ps -> Messages.get(ps.same() ? "clazz.desc.when.same" : "clazz.desc.when.different");
            case SkillAction.Condition.Behind b -> Messages.get("clazz.desc.when.behind");
            case SkillAction.Condition.CasterWithin cw -> Messages.get("clazz.desc.when.caster_within");
        };
    }

    private static Component support(String key, Scaled coef, Scaled pct, int r, int n, boolean next) {
        boolean hasCoef = coef.at(r) > 0;
        boolean hasPct = pct.at(r) > 0;
        Component a = pair(coef.at(r), coef.at(n), PCT, next && changes(coef, r, n));
        Component b = pair(pct.at(r), pct.at(n), PCT, next && changes(pct, r, n));
        String variant = hasCoef && hasPct ? "both" : hasCoef ? "weapon" : "health";
        return Messages.item(key + "." + variant, Text.ph("weapon", a), Text.ph("health", b));
    }

    private static boolean changes(Scaled s, int r, int n) {
        return Math.abs(s.at(r) - s.at(n)) > 1e-9;
    }

    private static Component pair(double now, double next, DoubleFunction<String> fmt, boolean showNext) {
        String v = fmt.apply(now);
        String nx = showNext ? fmt.apply(next) : v;
        // no arrow when the next rank rounds to the same text ("5% → 5%")
        if (nx.equals(v)) return Messages.get("clazz.desc.value", Text.ph("v", v));
        return Messages.get("clazz.desc.value_next", Text.ph("v", v), Text.ph("n", nx));
    }

    private static Component line(String key, Component value, TagResolver... extra) {
        TagResolver[] all = new TagResolver[extra.length + 1];
        all[0] = Text.ph("value", value);
        System.arraycopy(extra, 0, all, 1, extra.length);
        return Messages.item(key, all);
    }

    private static Component indent(String indent, Component c) {
        if (indent.isEmpty()) return c;
        return Text.noItalic(Component.text(indent).append(Messages.get("clazz.desc.nested")).append(c));
    }

    private static List<String> plain(List<Component> lines) {
        List<String> out = new ArrayList<>(lines.size());
        for (Component c : lines) out.add(Text.plain(c));
        return out;
    }

    private static void add(List<Component> out, Set<String> seen, Component c) {
        if (c == null) return;
        String key = Text.plain(c);
        if (seen.add(key)) out.add(c);
    }
}
