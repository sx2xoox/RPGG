package gg.resona.clazz.engine;

import gg.resona.clazz.skill.Delivery;
import gg.resona.clazz.skill.Scaled;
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

    private static final DoubleFunction<String> PCT = v -> Formats.integer(v * 100) + "%";
    private static final DoubleFunction<String> SEC = v -> Formats.decimal(v) + "초";
    private static final DoubleFunction<String> NUM = Formats::decimal;

    private SkillDescriber() {
    }

    /** Cost / cooldown / cast-time line values. {@code rank} 0 previews rank 1. */
    public static List<Component> header(SkillDef s, int rank, boolean showNext, long cooldownMillis, long nextCooldownMillis) {
        int r = Math.max(1, rank);
        int n = Math.min(Scaled.MAX_RANK, r + 1);
        boolean next = showNext && rank >= 1 && rank < Scaled.MAX_RANK;
        List<Component> out = new ArrayList<>();
        double cost = s.cost().at(r);
        out.add(line("clazz.desc.cost", pair(cost, s.cost().at(n), NUM, next && cost != s.cost().at(n))));
        out.add(line("clazz.desc.cooldown", pair(cooldownMillis / 1000.0, nextCooldownMillis / 1000.0, SEC, next && cooldownMillis != nextCooldownMillis)));
        if (s.delivery() instanceof Delivery.Channel ch) {
            out.add(line("clazz.desc.channel", pair(ch.duration().at(r), ch.duration().at(n), SEC, next && changes(ch.duration(), r, n)),
                    Text.ph("interval", Formats.decimal(ch.interval() / 20.0))));
        } else if (s.castTime().at(r) > 0) {
            out.add(line("clazz.desc.cast_time", pair(s.castTime().at(r), s.castTime().at(n), SEC, next && changes(s.castTime(), r, n))));
        } else {
            out.add(Messages.item("clazz.desc.instant"));
        }
        if (s.range() > 0 && s.aim() != SkillDef.Aim.DIRECTION && s.aim() != SkillDef.Aim.SELF) {
            out.add(line("clazz.desc.range", Component.text(Formats.decimal(s.range()))));
        }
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
            }
            case Delivery.Dash d -> {
                add(out, seen, line(d.backward() ? "clazz.desc.dash_back" : "clazz.desc.dash", Component.text(Formats.decimal(d.distance()))));
                describe(d.pathActions(), r, n, next, out, seen, names, 0);
            }
            case Delivery.Leap l -> add(out, seen, Messages.item("clazz.desc.leap"));
            case Delivery.Blink b -> {
                add(out, seen, line("clazz.desc.blink", Component.text(Formats.decimal(b.distance()))));
                describe(b.departActions(), r, n, next, out, seen, names, 0);
            }
            default -> {
            }
        }
        describe(s.actions(), r, n, next, out, seen, names, 0);
        return out;
    }

    /** Lookup of status-effect display names (combat lang). */
    @FunctionalInterface
    public interface EffectNames {
        String name(String effectId);
    }

    private static void describe(List<SkillAction> actions, int r, int n, boolean next, List<Component> out, Set<String> seen,
                                 EffectNames names, int depth) {
        String indent = depth == 0 ? "" : "  ".repeat(depth);
        for (SkillAction a : actions) {
            Component c = switch (a) {
                case SkillAction.Damage d -> line(d.dot() ? "clazz.desc.damage_dot" : "clazz.desc.damage",
                        pair(d.coefficient().at(r), d.coefficient().at(n), PCT, next && changes(d.coefficient(), r, n)),
                        Text.ph("element", Messages.get("combat.element." + d.element().name().toLowerCase(Locale.ROOT))
                                .color(Text.color(d.element().name().toLowerCase(Locale.ROOT)))));
                case SkillAction.Heal h -> support("clazz.desc.heal", h.coefficient(), h.percent(), r, n, next);
                case SkillAction.Shield sh -> line("clazz.desc.shield_line", support("clazz.desc.shield", sh.coefficient(), sh.percent(), r, n, next),
                        Text.ph("duration", pair(sh.duration().at(r), sh.duration().at(n), SEC, next && changes(sh.duration(), r, n))));
                case SkillAction.Status st -> {
                    Component dur = st.duration().at(r) > 0
                            ? pair(st.duration().at(r), st.duration().at(n), SEC, next && changes(st.duration(), r, n))
                            : Messages.get("clazz.desc.default_duration");
                    String key = st.chance().at(r) < 1 ? "clazz.desc.status_chance" : "clazz.desc.status";
                    yield line(key, dur, Text.ph("effect", names.name(st.effect())),
                            Text.ph("chance", pair(st.chance().at(r), st.chance().at(n), PCT, next && changes(st.chance(), r, n))),
                            Text.ph("stacks", st.stacks() > 1 ? Messages.get("clazz.desc.stacks", Text.ph("n", st.stacks())) : Component.empty()));
                }
                case SkillAction.Cleanse cl -> Messages.item("clazz.desc.cleanse");
                case SkillAction.Knockback k -> Messages.item(k.pull() ? "clazz.desc.pull" : "clazz.desc.knockback");
                case SkillAction.Taunt t -> line("clazz.desc.taunt", pair(t.duration().at(r), t.duration().at(n), SEC, next && changes(t.duration(), r, n)));
                case SkillAction.RestoreMana m -> line("clazz.desc.mana",
                        Component.text(Formats.integer(m.flat().at(r)) + (m.percent().at(r) > 0 ? " + " + PCT.apply(m.percent().at(r)) : "")));
                case SkillAction.Zone z -> {
                    Component zl = line(z.trigger() == SkillAction.Zone.Trigger.ENTER ? "clazz.desc.trap" : "clazz.desc.zone",
                            pair(z.duration().at(r), z.duration().at(n), SEC, next && changes(z.duration(), r, n)),
                            Text.ph("radius", Formats.decimal(z.radius())),
                            Text.ph("interval", Formats.decimal(z.interval() / 20.0)));
                    add(out, seen, indent(indent, zl));
                    describe(z.actions(), r, n, next, out, seen, names, depth + 1);
                    yield null;
                }
                case SkillAction.Delay d -> {
                    add(out, seen, indent(indent, line("clazz.desc.delay", Component.text(Formats.decimal(d.ticks() / 20.0)))));
                    describe(d.actions(), r, n, next, out, seen, names, depth + 1);
                    yield null;
                }
                case SkillAction.Chain ch -> {
                    add(out, seen, indent(indent, line("clazz.desc.chain",
                            pair(ch.jumps().at(r), ch.jumps().at(n), NUM, next && changes(ch.jumps(), r, n)),
                            Text.ph("falloff", PCT.apply(ch.falloff())))));
                    describe(ch.actions(), r, n, next, out, seen, names, depth + 1);
                    yield null;
                }
                case SkillAction.Particles p -> null;
                case SkillAction.Sound so -> null;
            };
            if (c != null) add(out, seen, indent(indent, c));
        }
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
        if (!showNext) return Messages.get("clazz.desc.value", Text.ph("v", fmt.apply(now)));
        return Messages.get("clazz.desc.value_next", Text.ph("v", fmt.apply(now)), Text.ph("n", fmt.apply(next)));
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

    private static void add(List<Component> out, Set<String> seen, Component c) {
        if (c == null) return;
        String key = Text.plain(c);
        if (seen.add(key)) out.add(c);
    }
}
