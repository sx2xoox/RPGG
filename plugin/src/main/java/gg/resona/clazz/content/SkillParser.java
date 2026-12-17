package gg.resona.clazz.content;

import gg.resona.clazz.skill.Delivery;
import gg.resona.clazz.skill.Fx;
import gg.resona.clazz.skill.Scaled;
import gg.resona.clazz.skill.Selector;
import gg.resona.clazz.skill.SkillAction;
import gg.resona.clazz.skill.SkillDef;
import gg.resona.combat.Element;
import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentParser;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Parses {@code content/skills/*.yml}. Format: {@code docs/modules/clazz.md}. Structural problems are
 * recorded in the content context; cross references (class, status effects) are checked by
 * {@link ClassContentValidator}.
 */
public final class SkillParser implements ContentParser<SkillDef> {

    private static final int MAX_DEPTH = 4;
    private final FxParser fx;

    public SkillParser(FxParser fx) {
        this.fx = fx;
    }

    @Override
    public SkillDef parse(String id, ConfigurationSection s, ContentContext ctx) {
        String classId = lower(ctx.requireString(s, "class"));
        String spec = s.contains("spec") ? lower(s.getString("spec")) : null;
        String name = ctx.requireString(s, "name");
        List<String> description = ctx.strings(s, "description");
        if (description.isEmpty()) ctx.error(s, "description", "required description missing");
        String icon = s.getString("icon", "skill/" + id);
        String material = s.getString("material", "paper").toLowerCase(Locale.ROOT);
        int level = ctx.requireInt(s, "level", 1, 100);
        int rankStep = FxParser.intIn(ctx, s, "rank_step", 0, 0, 25);
        Scaled cost = scaled(ctx, s, "cost", 0, 0, 1000);
        Scaled cooldown = scaled(ctx, s, "cooldown", 0, 0, 600);
        Scaled castTime = scaled(ctx, s, "cast_time", 0, 0, 10);
        if (!cost.nonIncreasing()) ctx.warn(s, "cost", "mana cost should not increase with rank");
        if (!cooldown.nonIncreasing()) ctx.warn(s, "cooldown", "cooldown should not increase with rank");
        double castSlow = FxParser.nonNegative(ctx, s, "cast_slow", 0.5, 0.9);
        SkillDef.Aim aim = ctx.enumValue(s, "aim", SkillDef.Aim.class, SkillDef.Aim.DIRECTION);
        double range = FxParser.nonNegative(ctx, s, "range", aim == SkillDef.Aim.DIRECTION || aim == SkillDef.Aim.SELF ? 0 : 20, 64);
        if ((aim == SkillDef.Aim.ENEMY || aim == SkillDef.Aim.ALLY || aim == SkillDef.Aim.GROUND) && range <= 0) {
            ctx.error(s, "range", "aim " + aim.name().toLowerCase(Locale.ROOT) + " needs a positive range");
        }
        Delivery delivery = delivery(ctx, ctx.section(s, "delivery"), aim);
        if (delivery instanceof Delivery.Leap && aim != SkillDef.Aim.GROUND) {
            ctx.error(s, "aim", "leap delivery needs aim: ground");
        }
        List<SkillAction> onCast = actions(ctx, s, "on_cast", 0, 0);
        List<SkillAction> actions = actions(ctx, s, "actions", 0, 0);
        if (actions.isEmpty() && !(delivery instanceof Delivery.Dash d && !d.pathActions().isEmpty())
                && !(delivery instanceof Delivery.Blink b && !b.departActions().isEmpty())) {
            ctx.error(s, "actions", "skill has no actions");
        }
        Set<String> tags = new LinkedHashSet<>();
        for (String t : ctx.strings(s, "tags")) tags.add(lower(t));
        return new SkillDef(id, classId, spec, name, description, icon, material, level, rankStep, cost, cooldown,
                castTime, castSlow, aim, range, delivery, onCast, actions, Set.copyOf(tags));
    }

    // ------------------------------------------------------------------ scaled values

    /** Number, list of up to 5 numbers, or {base, per_rank}. */
    static Scaled scaled(ContentContext ctx, ConfigurationSection s, String key, double def, double min, double max) {
        if (!s.contains(key)) return Scaled.constant(def);
        Scaled out;
        Object raw = s.get(key);
        if (raw instanceof Number n) {
            out = Scaled.constant(n.doubleValue());
        } else if (s.isList(key)) {
            List<?> l = s.getList(key);
            if (l == null || l.isEmpty() || l.size() > Scaled.MAX_RANK) {
                ctx.error(s, key, "expected 1.." + Scaled.MAX_RANK + " values");
                return Scaled.constant(def);
            }
            double[] v = new double[l.size()];
            for (int i = 0; i < l.size(); i++) {
                if (!(l.get(i) instanceof Number n)) {
                    ctx.error(s, key, "list entry " + i + " is not a number");
                    return Scaled.constant(def);
                }
                v[i] = n.doubleValue();
            }
            out = Scaled.of(v);
        } else if (s.isConfigurationSection(key)) {
            ConfigurationSection c = s.getConfigurationSection(key);
            out = Scaled.linear(ctx.number(c, "base", def), ctx.number(c, "per_rank", 0));
        } else {
            ctx.error(s, key, "expected number, list or {base, per_rank}");
            return Scaled.constant(def);
        }
        for (int r = 1; r <= Scaled.MAX_RANK; r++) {
            double v = out.at(r);
            if (!(v >= min) || v > max) {
                ctx.error(s, key, "rank " + r + " value " + v + " outside [" + min + ", " + max + "]");
                return Scaled.constant(Math.clamp(def, min, max));
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ delivery

    private Delivery delivery(ContentContext ctx, ConfigurationSection d, SkillDef.Aim aim) {
        if (d == null) return new Delivery.Instant();
        String type = lower(d.getString("type", "instant"));
        return switch (type) {
            case "instant" -> new Delivery.Instant();
            case "projectile" -> new Delivery.Projectile(
                    positive(ctx, d, "speed", 1.5, 6),
                    FxParser.nonNegative(ctx, d, "gravity", 0, 0.2),
                    FxParser.intIn(ctx, d, "pierce", 0, -1, 32),
                    FxParser.nonNegative(ctx, d, "hit_radius", 0.5, 3),
                    positive(ctx, d, "max_distance", 24, 64),
                    FxParser.intIn(ctx, d, "count", 1, 1, 12),
                    FxParser.nonNegative(ctx, d, "spread", 0, 120),
                    FxParser.intIn(ctx, d, "volleys", 1, 1, 12),
                    FxParser.intIn(ctx, d, "volley_interval", 4, 1, 40),
                    ctx.bool(d, "detonate", false),
                    fx.particle(ctx, ctx.section(d, "trail")),
                    fx.display(ctx, ctx.section(d, "display")));
            case "channel" -> new Delivery.Channel(
                    scaled(ctx, d, "duration", 2, 0.25, 10),
                    FxParser.intIn(ctx, d, "interval", 10, 1, 40),
                    FxParser.nonNegative(ctx, d, "move_factor", 0.5, 1));
            case "dash" -> new Delivery.Dash(
                    positive(ctx, d, "distance", 6, 20),
                    FxParser.intIn(ctx, d, "ticks", 6, 2, 30),
                    ctx.bool(d, "backward", false),
                    FxParser.nonNegative(ctx, d, "lift", 0.1, 1.5),
                    FxParser.nonNegative(ctx, d, "hit_radius", 1.2, 4),
                    actions(ctx, d, "path", 1, 0),
                    fx.particle(ctx, ctx.section(d, "trail")));
            case "leap" -> new Delivery.Leap(
                    FxParser.intIn(ctx, d, "ticks", 14, 6, 40),
                    fx.particle(ctx, ctx.section(d, "trail")));
            case "blink" -> new Delivery.Blink(
                    positive(ctx, d, "distance", 8, 24),
                    actions(ctx, d, "depart", 1, 0));
            default -> {
                ctx.error(d, "type", "unknown delivery '" + type + "'");
                yield new Delivery.Instant();
            }
        };
    }

    // ------------------------------------------------------------------ actions

    /**
     * @param zoneRadius radius inherited by area selectors that do not set one (inside zones), 0 = none
     */
    List<SkillAction> actions(ContentContext ctx, ConfigurationSection parent, String key, int depth, double zoneRadius) {
        List<SkillAction> out = new ArrayList<>();
        if (!parent.contains(key)) return out;
        if (depth > MAX_DEPTH) {
            ctx.error(parent, key, "actions nested deeper than " + MAX_DEPTH);
            return out;
        }
        if (!parent.isList(key)) {
            ctx.error(parent, key, "expected a list of actions");
            return out;
        }
        for (ConfigurationSection a : ctx.sectionList(parent, key)) {
            SkillAction act = action(ctx, a, depth, zoneRadius);
            if (act != null) out.add(act);
        }
        return List.copyOf(out);
    }

    private SkillAction action(ContentContext ctx, ConfigurationSection a, int depth, double zoneRadius) {
        String type = lower(ctx.requireString(a, "type"));
        return switch (type) {
            case "damage" -> new SkillAction.Damage(
                    selector(ctx, a, Selector.Who.ENEMIES, zoneRadius),
                    scaled(ctx, a, "coefficient", 1, 0, 100),
                    element(ctx, a),
                    ctx.bool(a, "dot", false),
                    a.contains("can_crit") ? ctx.bool(a, "can_crit", true) : null,
                    ctx.bool(a, "ignore_armor", false),
                    false,
                    fx.hit(ctx, ctx.section(a, "hit")));
            case "heal" -> new SkillAction.Heal(
                    selector(ctx, a, Selector.Who.ALLIES, zoneRadius),
                    scaled(ctx, a, "coefficient", 0, 0, 100),
                    scaled(ctx, a, "percent", 0, 0, 1),
                    fx.hit(ctx, ctx.section(a, "hit")));
            case "shield" -> new SkillAction.Shield(
                    selector(ctx, a, Selector.Who.ALLIES, zoneRadius),
                    scaled(ctx, a, "coefficient", 0, 0, 100),
                    scaled(ctx, a, "percent", 0, 0, 1),
                    scaled(ctx, a, "duration", 8, 0.5, 120),
                    fx.hit(ctx, ctx.section(a, "hit")));
            case "status" -> new SkillAction.Status(
                    selector(ctx, a, null, zoneRadius),
                    lower(ctx.requireString(a, "effect")),
                    scaled(ctx, a, "duration", 0, 0, 120),
                    FxParser.intIn(ctx, a, "stacks", 1, 1, 100),
                    scaled(ctx, a, "chance", 1, 0, 1),
                    fx.hit(ctx, ctx.section(a, "hit")));
            case "cleanse" -> new SkillAction.Cleanse(selector(ctx, a, Selector.Who.ALLIES, zoneRadius), fx.hit(ctx, ctx.section(a, "hit")));
            case "knockback", "pull" -> new SkillAction.Knockback(
                    selector(ctx, a, Selector.Who.ENEMIES, zoneRadius),
                    FxParser.nonNegative(ctx, a, "strength", 1.0, 4),
                    FxParser.nonNegative(ctx, a, "vertical", 0.3, 2),
                    type.equals("pull") || ctx.bool(a, "pull", false));
            case "taunt" -> new SkillAction.Taunt(selector(ctx, a, Selector.Who.ENEMIES, zoneRadius),
                    scaled(ctx, a, "duration", 4, 0.5, 30));
            case "mana" -> new SkillAction.RestoreMana(scaled(ctx, a, "flat", 0, 0, 10000), scaled(ctx, a, "percent", 0, 0, 1));
            case "zone" -> zone(ctx, a, depth);
            case "delay" -> {
                int ticks = FxParser.intIn(ctx, a, "ticks", 20, 1, 200);
                double tr = FxParser.nonNegative(ctx, a, "telegraph_radius", 0, 16);
                yield new SkillAction.Delay(ticks, tr, fx.particle(ctx, ctx.section(a, "telegraph")),
                        actions(ctx, a, "actions", depth + 1, zoneRadius));
            }
            case "chain" -> {
                Scaled jumps = scaled(ctx, a, "jumps", 3, 1, 12);
                yield new SkillAction.Chain(jumps, positive(ctx, a, "range", 6, 16),
                        FxParser.nonNegative(ctx, a, "falloff", 0.85, 1), FxParser.intIn(ctx, a, "jump_delay", 3, 0, 20),
                        actions(ctx, a, "actions", depth + 1, zoneRadius), fx.particle(ctx, ctx.section(a, "link")));
            }
            case "particles" -> {
                Fx.Particle p = fx.particle(ctx, a);
                yield p == null ? null : new SkillAction.Particles(p);
            }
            case "sound" -> {
                Fx.Sound snd = fx.sound(ctx, a);
                yield snd == null ? null : new SkillAction.Sound(snd);
            }
            default -> {
                ctx.error(a, "type", "unknown action '" + type + "'");
                yield null;
            }
        };
    }

    private SkillAction zone(ContentContext ctx, ConfigurationSection a, int depth) {
        double radius = positive(ctx, a, "radius", 3, 16);
        Scaled duration = scaled(ctx, a, "duration", 4, 0.25, 60);
        int interval = FxParser.intIn(ctx, a, "interval", 20, 2, 200);
        boolean follow = ctx.bool(a, "follow", false);
        SkillAction.Zone.Trigger trigger = ctx.enumValue(a, "trigger", SkillAction.Zone.Trigger.class, SkillAction.Zone.Trigger.PULSE);
        int arm = FxParser.intIn(ctx, a, "arm_ticks", 0, 0, 200);
        int maxTriggers = FxParser.intIn(ctx, a, "max_triggers", 0, 0, 100);
        Selector.Anchor at = ctx.enumValue(a, "at", Selector.Anchor.class, Selector.Anchor.ORIGIN);
        int limit = FxParser.intIn(ctx, a, "limit", 0, 0, 10);
        List<SkillAction> nested = actions(ctx, a, "actions", depth + 1, radius);
        if (nested.isEmpty()) ctx.error(a, "actions", "zone has no actions");
        return new SkillAction.Zone(radius, duration, interval, follow, trigger, arm, maxTriggers, at, limit, nested,
                fx.particle(ctx, ctx.section(a, "ring")), fx.display(ctx, ctx.section(a, "display")));
    }

    private Selector selector(ContentContext ctx, ConfigurationSection a, Selector.Who defWho, double zoneRadius) {
        Selector.Who who = a.contains("who") ? ctx.enumValue(a, "who", Selector.Who.class, defWho) : defWho;
        ConfigurationSection area = ctx.section(a, "area");
        String target = lower(a.getString("target", area != null || zoneRadius > 0 ? "area" : "primary"));
        switch (target) {
            case "self" -> {
                return new Selector(Selector.Target.SELF, Selector.Who.ALLIES, Selector.Shape.CIRCLE, 0, 0, 0, 0,
                        Selector.Anchor.CASTER, 1, true, false);
            }
            case "primary" -> {
                return new Selector(Selector.Target.PRIMARY, who, Selector.Shape.CIRCLE, 0, 0, 0, 0, Selector.Anchor.ORIGIN,
                        1, true, false);
            }
            case "area" -> {
                ConfigurationSection s = area != null ? area : a;
                Selector.Shape shape = ctx.enumValue(s, "shape", Selector.Shape.class, Selector.Shape.CIRCLE);
                double defRadius = zoneRadius > 0 ? zoneRadius : 4;
                double radius = FxParser.nonNegative(ctx, s, "radius", defRadius, 32);
                double angle = FxParser.nonNegative(ctx, s, "angle", 90, 360);
                double length = FxParser.nonNegative(ctx, s, "length", 8, 48);
                double width = FxParser.nonNegative(ctx, s, "width", 1.5, 12);
                Selector.Anchor anchor = ctx.enumValue(s, "at", Selector.Anchor.class,
                        shape == Selector.Shape.CONE ? Selector.Anchor.CASTER : Selector.Anchor.ORIGIN);
                int max = FxParser.intIn(ctx, s, "max", Selector.DEFAULT_MAX, 1, 64);
                boolean includeSelf = ctx.bool(s, "include_self", true);
                boolean los = ctx.bool(s, "los", true);
                if (shape != Selector.Shape.LINE && radius <= 0) ctx.error(s, "radius", "area radius must be positive");
                return new Selector(Selector.Target.AREA, who, shape, radius, angle, length, width, anchor, max, includeSelf, los);
            }
            default -> {
                ctx.error(a, "target", "unknown target '" + target + "' (primary, self, area)");
                return Selector.primary(who);
            }
        }
    }

    private static Element element(ContentContext ctx, ConfigurationSection a) {
        return ctx.enumValue(a, "element", Element.class, Element.PHYSICAL);
    }

    private static double positive(ContentContext ctx, ConfigurationSection s, String key, double def, double max) {
        double v = ctx.number(s, key, def);
        if (!(v > 0) || v > max) {
            ctx.error(s, key, "value " + v + " outside (0, " + max + "]");
            return def;
        }
        return v;
    }

    static String lower(String s) {
        return s == null ? null : s.trim().toLowerCase(Locale.ROOT);
    }
}
