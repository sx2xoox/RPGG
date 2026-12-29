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
import gg.resona.item.model.WeaponType;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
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
        double range = range(ctx, s, aim, 0);
        Delivery delivery = deliveryWithExtras(ctx, s, aim, null);
        List<SkillAction> onCast = actions(ctx, s, "on_cast", 0, 0);
        List<SkillAction> actions = actions(ctx, s, "actions", 0, 0);
        checkActions(ctx, s, delivery, actions);
        Set<String> tags = new LinkedHashSet<>();
        for (String t : ctx.strings(s, "tags")) tags.add(lower(t));
        SkillDef base = new SkillDef(id, classId, spec, name, description, icon, material, level, rankStep, cost, cooldown,
                castTime, castSlow, aim, range, delivery, onCast, actions, Set.copyOf(tags));
        Map<WeaponType, SkillDef> variants = variants(ctx, s, base);
        if (variants.isEmpty()) return base;
        return new SkillDef(id, classId, spec, name, description, icon, material, level, rankStep, cost, cooldown,
                castTime, castSlow, aim, range, delivery, onCast, actions, Set.copyOf(tags), Map.copyOf(variants));
    }

    private static double range(ContentContext ctx, ConfigurationSection s, SkillDef.Aim aim, double inherited) {
        double def = inherited > 0 ? inherited : aim == SkillDef.Aim.DIRECTION || aim == SkillDef.Aim.SELF ? 0 : 20;
        double range = FxParser.nonNegative(ctx, s, "range", def, 64);
        if ((aim == SkillDef.Aim.ENEMY || aim == SkillDef.Aim.ALLY || aim == SkillDef.Aim.GROUND) && range <= 0) {
            ctx.error(s, "range", "aim " + aim.name().toLowerCase(Locale.ROOT) + " needs a positive range");
        }
        return range;
    }

    /** Delivery of a skill or variant, with skill-level {@code detonate_actions} attached to projectiles. */
    private Delivery deliveryWithExtras(ContentContext ctx, ConfigurationSection s, SkillDef.Aim aim, Delivery inherited) {
        Delivery delivery = s.contains("delivery") || inherited == null ? delivery(ctx, ctx.section(s, "delivery"), aim) : inherited;
        if (s.contains("detonate_actions")) {
            List<SkillAction> det = actions(ctx, s, "detonate_actions", 0, 0);
            if (delivery instanceof Delivery.Projectile pr) delivery = pr.withDetonateActions(det);
            else ctx.error(s, "detonate_actions", "detonate_actions needs a projectile delivery");
        }
        if (delivery instanceof Delivery.Leap && aim != SkillDef.Aim.GROUND) {
            ctx.error(s, "aim", "leap delivery needs aim: ground");
        }
        if (delivery instanceof Delivery.Dash d && d.toTarget() && aim != SkillDef.Aim.ENEMY) {
            ctx.error(s, "delivery", "dash to_target needs aim: enemy");
        }
        if (delivery instanceof Delivery.Flank && aim != SkillDef.Aim.ENEMY) {
            ctx.error(s, "delivery", "flank needs aim: enemy");
        }
        return delivery;
    }

    private static void checkActions(ContentContext ctx, ConfigurationSection s, Delivery delivery, List<SkillAction> actions) {
        if (actions.isEmpty() && !(delivery instanceof Delivery.Dash d && !d.pathActions().isEmpty())
                && !(delivery instanceof Delivery.Blink b && !b.departActions().isEmpty())) {
            ctx.error(s, "actions", "skill has no actions");
        }
    }

    /**
     * {@code by_weapon.<family>}: overrides of name, description, aim, range, cost, cooldown, cast_time, delivery,
     * on_cast, actions (and detonate_actions). Unset keys inherit the base skill.
     */
    private Map<WeaponType, SkillDef> variants(ContentContext ctx, ConfigurationSection s, SkillDef base) {
        ConfigurationSection bw = ctx.section(s, "by_weapon");
        Map<WeaponType, SkillDef> out = new LinkedHashMap<>();
        if (bw == null) return out;
        for (String key : bw.getKeys(false)) {
            WeaponType type;
            try {
                type = WeaponType.valueOf(key.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ex) {
                ctx.error(bw, key, "unknown weapon type '" + key + "'");
                continue;
            }
            ConfigurationSection v = ctx.section(bw, key);
            if (v == null) {
                ctx.error(bw, key, "expected a section of overrides");
                continue;
            }
            String name = v.contains("name") ? ctx.requireString(v, "name") : base.name();
            List<String> description = v.contains("description") ? ctx.strings(v, "description") : base.description();
            SkillDef.Aim aim = v.contains("aim") ? ctx.enumValue(v, "aim", SkillDef.Aim.class, base.aim()) : base.aim();
            double range = v.contains("range") || aim != base.aim() ? range(ctx, v, aim, base.range()) : base.range();
            Scaled cost = v.contains("cost") ? scaled(ctx, v, "cost", 0, 0, 1000) : base.cost();
            Scaled cooldown = v.contains("cooldown") ? scaled(ctx, v, "cooldown", 0, 0, 600) : base.cooldown();
            Scaled castTime = v.contains("cast_time") ? scaled(ctx, v, "cast_time", 0, 0, 10) : base.castTime();
            Delivery delivery = deliveryWithExtras(ctx, v, aim, base.delivery());
            List<SkillAction> onCast = v.contains("on_cast") ? actions(ctx, v, "on_cast", 0, 0) : base.onCast();
            List<SkillAction> actions = v.contains("actions") ? actions(ctx, v, "actions", 0, 0) : base.actions();
            checkActions(ctx, v, delivery, actions);
            out.put(type, new SkillDef(base.id(), base.classId(), base.spec(), name, description, base.icon(),
                    base.material(), base.level(), base.rankStep(), cost, cooldown, castTime, base.castSlow(), aim, range,
                    delivery, onCast, actions, base.tags()));
        }
        return out;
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
                    fx.display(ctx, ctx.section(d, "display")),
                    ctx.bool(d, "return", false),
                    actions(ctx, d, "detonate_actions", 1, 0),
                    flight(ctx, d),
                    FxParser.nonNegative(ctx, d, "ramp", 0, 3));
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
                    fx.particle(ctx, ctx.section(d, "trail")),
                    ctx.bool(d, "to_target", false),
                    FxParser.nonNegative(ctx, d, "stop_short", 1.5, 6));
            case "leap" -> new Delivery.Leap(
                    FxParser.intIn(ctx, d, "ticks", 14, 6, 40),
                    fx.particle(ctx, ctx.section(d, "trail")));
            case "flank" -> new Delivery.Flank(new Delivery.Dash(
                    positive(ctx, d, "distance", 7, 20),
                    FxParser.intIn(ctx, d, "ticks", 5, 2, 30), true,
                    FxParser.nonNegative(ctx, d, "lift", 0.35, 1.5), 0, List.of(),
                    fx.particle(ctx, ctx.section(d, "trail"))),
                    actions(ctx, d, "retreat", 1, 0));
            case "blink" -> new Delivery.Blink(
                    positive(ctx, d, "distance", 8, 24),
                    actions(ctx, d, "depart", 1, 0),
                    FxParser.nonNegative(ctx, d, "recall", 0, 10));
            default -> {
                ctx.error(d, "type", "unknown delivery '" + type + "'");
                yield new Delivery.Instant();
            }
        };
    }

    /** {@code flight}: drawing of a projectile in the air. */
    private static String flight(ContentContext ctx, ConfigurationSection d) {
        String name = d.getString("flight");
        if (name == null || gg.resona.clazz.engine.Flipbook.flight(name)) return name;
        ctx.error(d, "flight", "'" + name + "' is not a drawing of something in flight");
        return null;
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

    /** Selector of a heal or shield, which is a share of the caster's max health and knows no weapon coefficient. */
    private Selector support(ContentContext ctx, ConfigurationSection a, double zoneRadius) {
        if (a.contains("coefficient")) ctx.warn(a, "coefficient", "ignored: heals and shields are a percent of the caster's max health");
        return selector(ctx, a, Selector.Who.ALLIES, zoneRadius);
    }

    private SkillAction action(ContentContext ctx, ConfigurationSection a, int depth, double zoneRadius) {
        SkillAction act = plainAction(ctx, a, depth, zoneRadius);
        if (act == null) return null;
        ConfigurationSection sbs = ctx.section(a, "scale_by_stacks");
        if (sbs != null) {
            if (!(act instanceof SkillAction.Damage || act instanceof SkillAction.Heal || act instanceof SkillAction.Shield)) {
                ctx.error(a, "scale_by_stacks", "only damage, heal and shield scale by stacks");
            } else {
                act = new SkillAction.ScaleByStacks(lower(ctx.requireString(sbs, "status")), ofCaster(ctx, sbs, true),
                        FxParser.nonNegative(ctx, sbs, "per_stack", 0.1, 5), FxParser.intIn(ctx, sbs, "max", 5, 1, 100), act);
            }
        }
        if (a.contains("when")) {
            SkillAction.Condition c = condition(ctx, a);
            if (c != null) act = new SkillAction.When(c, act);
        }
        return act;
    }

    /** {@code stacks_from: {status, of}} on a status action (default of: caster); exclusive with {@code stacks}. */
    private static SkillAction.StackSource stackSource(ContentContext ctx, ConfigurationSection a) {
        if (!a.contains("stacks_from")) return null;
        ConfigurationSection s = ctx.section(a, "stacks_from");
        if (s == null) return null;
        if (a.contains("stacks")) ctx.error(a, "stacks", "use either stacks or stacks_from");
        return new SkillAction.StackSource(lower(ctx.requireString(s, "status")), ofCaster(ctx, s, true));
    }

    /** {@code of: caster | target} (YAML key {@code on} would read as boolean true, so it is not used). */
    private static boolean ofCaster(ContentContext ctx, ConfigurationSection s, boolean def) {
        if (!s.contains("of")) return def;
        String of = lower(s.getString("of"));
        if ("caster".equals(of) || "self".equals(of)) return true;
        if ("target".equals(of) || "primary".equals(of)) return false;
        ctx.error(s, "of", "expected caster or target");
        return def;
    }

    private static SkillAction.Condition condition(ContentContext ctx, ConfigurationSection a) {
        ConfigurationSection w = ctx.section(a, "when");
        if (w == null) {
            ctx.error(a, "when", "expected {status, of, min_stacks}, {previous_skill}, {behind} or {caster_within}");
            return null;
        }
        if (w.contains("status")) {
            return new SkillAction.Condition.HasStatus(lower(w.getString("status")), ofCaster(ctx, w, false),
                    FxParser.intIn(ctx, w, "min_stacks", 1, 1, 100));
        }
        if (w.contains("previous_skill")) {
            String v = lower(w.getString("previous_skill"));
            if (!"same".equals(v) && !"different".equals(v)) {
                ctx.error(w, "previous_skill", "expected same or different");
                return null;
            }
            return new SkillAction.Condition.PreviousSkill("same".equals(v));
        }
        if (w.contains("behind")) return new SkillAction.Condition.Behind();
        if (w.contains("caster_within")) {
            return new SkillAction.Condition.CasterWithin(positive(ctx, w, "caster_within", 4, 64));
        }
        ctx.error(a, "when", "expected status, previous_skill, behind or caster_within");
        return null;
    }

    private SkillAction plainAction(ContentContext ctx, ConfigurationSection a, int depth, double zoneRadius) {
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
                    support(ctx, a, zoneRadius),
                    scaled(ctx, a, "percent", 0, 0, 1),
                    fx.hit(ctx, ctx.section(a, "hit")));
            case "shield" -> new SkillAction.Shield(
                    support(ctx, a, zoneRadius),
                    scaled(ctx, a, "percent", 0, 0, 1),
                    scaled(ctx, a, "duration", 8, 0.5, 120),
                    fx.hit(ctx, ctx.section(a, "hit")));
            case "status" -> new SkillAction.Status(
                    selector(ctx, a, null, zoneRadius),
                    lower(ctx.requireString(a, "effect")),
                    scaled(ctx, a, "duration", 0, 0, 120),
                    FxParser.intIn(ctx, a, "stacks", 1, 1, 100),
                    scaled(ctx, a, "chance", 1, 0, 1),
                    fx.hit(ctx, ctx.section(a, "hit")),
                    stackSource(ctx, a));
            case "cleanse" -> new SkillAction.Cleanse(selector(ctx, a, Selector.Who.ALLIES, zoneRadius), fx.hit(ctx, ctx.section(a, "hit")),
                    FxParser.intIn(ctx, a, "max", 0, 0, 20));
            case "knockback", "pull" -> new SkillAction.Knockback(
                    selector(ctx, a, Selector.Who.ENEMIES, zoneRadius),
                    FxParser.nonNegative(ctx, a, "strength", 1.0, 4),
                    FxParser.nonNegative(ctx, a, "vertical", 0.3, 2),
                    type.equals("pull") || ctx.bool(a, "pull", false),
                    displaceFromCaster(ctx, a, type.equals("pull") ? "toward" : "from"),
                    ctx.bool(a, "players", true));
            case "remove_status" -> new SkillAction.RemoveStatus(
                    selector(ctx, a, Selector.Who.ALL, zoneRadius),
                    lower(ctx.requireString(a, "effect")),
                    FxParser.intIn(ctx, a, "stacks", 0, 0, 100));
            case "guard" -> {
                List<SkillAction> counter = actions(ctx, a, "counter", depth + 1, 0);
                yield new SkillAction.Guard(scaled(ctx, a, "duration", 1.2, 0.2, 10),
                        FxParser.nonNegative(ctx, a, "reduction", 0.5, 1),
                        FxParser.nonNegative(ctx, a, "counter_range", 6, 32),
                        FxParser.intIn(ctx, a, "max_counters", counter.isEmpty() ? 0 : 1, 0, 10), counter);
            }
            case "taunt" -> new SkillAction.Taunt(selector(ctx, a, Selector.Who.ENEMIES, zoneRadius),
                    scaled(ctx, a, "duration", 4, 0.5, 30));
            case "mana" -> new SkillAction.RestoreMana(scaled(ctx, a, "flat", 0, 0, 10000), scaled(ctx, a, "percent", 0, 0, 1),
                    a.contains("target") || a.contains("area") ? selector(ctx, a, Selector.Who.ALLIES, zoneRadius) : null);
            case "zone" -> zone(ctx, a, depth);
            case "delay" -> {
                int ticks = FxParser.intIn(ctx, a, "ticks", 20, 1, 200);
                double tr = FxParser.nonNegative(ctx, a, "telegraph_radius", 0, 16);
                yield new SkillAction.Delay(ticks, tr, fx.particle(ctx, ctx.section(a, "telegraph")),
                        actions(ctx, a, "actions", depth + 1, zoneRadius), FxParser.nonNegative(ctx, a, "pass_on", 0, 16));
            }
            case "hasten" -> new SkillAction.Hasten(scaled(ctx, a, "seconds", 2, 0, 30));
            case "rewind" -> new SkillAction.Rewind(FxParser.intIn(ctx, a, "ticks", 40, 5, 200), scaled(ctx, a, "share", 0.25, 0, 1),
                    element(ctx, a), actions(ctx, a, "actions", depth + 1, 0));
            case "chain" -> {
                Scaled jumps = scaled(ctx, a, "jumps", 3, 1, 12);
                yield new SkillAction.Chain(jumps, positive(ctx, a, "range", 6, 16),
                        FxParser.nonNegative(ctx, a, "falloff", 0.85, 1), FxParser.intIn(ctx, a, "jump_delay", 3, 0, 20),
                        actions(ctx, a, "actions", depth + 1, zoneRadius), fx.particle(ctx, ctx.section(a, "link")),
                        ctx.enumValue(a, "who", Selector.Who.class, Selector.Who.ENEMIES) == Selector.Who.ALLIES);
            }
            case "hop" -> new SkillAction.Hop(positive(ctx, a, "distance", 3.5, 10), FxParser.nonNegative(ctx, a, "lift", 0.32, 1));
            case "dart" -> new SkillAction.Dart(positive(ctx, a, "range", 8, 16), positive(ctx, a, "reach", 2, 5),
                    actions(ctx, a, "actions", depth + 1, zoneRadius));
            case "particles" -> {
                Fx.Particle p = fx.particle(ctx, a);
                yield p == null ? null : new SkillAction.Particles(p);
            }
            case "show" -> {
                Fx.Display d = fx.display(ctx, ctx.section(a, "display"));
                if (d == null) {
                    ctx.error(a, "display", "show needs a display");
                    yield null;
                }
                yield new SkillAction.Show(d, ctx.enumValue(a, "at", Fx.At.class, Fx.At.ORIGIN),
                        FxParser.intIn(ctx, a, "ticks", 30, 6, 200),
                        (float) FxParser.nonNegative(ctx, a, "end_scale", d.scale(), 12),
                        ctx.number(a, "rise", 0), (float) ctx.number(a, "spin", 0),
                        FxParser.intIn(ctx, a, "count", 1, 1, 12),
                        FxParser.nonNegative(ctx, a, "radius", 0, 12), ctx.number(a, "side", 0));
            }
            case "drawn" -> {
                Fx.Book b = fx.book(ctx, a);
                yield b == null ? null : new SkillAction.Drawn(b, ctx.bool(a, "arm", false));
            }
            case "rubble" -> new SkillAction.Rubble("ice".equals(lower(a.getString("art", "rock"))) ? "ice" : "rock",
                    a.getString("color", "stone"), positive(ctx, a, "radius", 4, 16),
                    FxParser.nonNegative(ctx, a, "angle", 90, 360), FxParser.intIn(ctx, a, "count", 9, 1, 40),
                    FxParser.intIn(ctx, a, "lanes", 3, 1, 16), positive(ctx, a, "size", 1, 4), FxParser.intIn(ctx, a, "ticks", 16, 6, 100),
                    FxParser.intIn(ctx, a, "step", 2, 0, 10), FxParser.intIn(ctx, a, "delay", 0, 0, 60),
                    ctx.enumValue(a, "at", Fx.At.class, Fx.At.CASTER));
            case "rain" -> {
                Fx.Book b = fx.book(ctx, a);
                yield b == null ? null : new SkillAction.Rain(b, positive(ctx, a, "radius", 3, 16),
                        FxParser.intIn(ctx, a, "count", 3, 1, 12), FxParser.intIn(ctx, a, "over", 6, 0, 60));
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

    /** {@code from}/{@code toward}: origin (default) or caster. */
    private static boolean displaceFromCaster(ContentContext ctx, ConfigurationSection a, String key) {
        String other = key.equals("from") ? "toward" : "from";
        String k = a.contains(key) ? key : a.contains(other) ? other : null;
        if (k == null) return false;
        String v = lower(a.getString(k));
        if ("caster".equals(v)) return true;
        if ("origin".equals(v)) return false;
        ctx.error(a, k, "expected origin or caster");
        return false;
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
                fx.particle(ctx, ctx.section(a, "ring")), fx.display(ctx, ctx.section(a, "display")),
                a.contains("answer") ? scaled(ctx, a, "answer", 0.3, 0, 2) : null);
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
                // include_self: false skips the caster when an ally-aimed skill fell back to self
                return new Selector(Selector.Target.PRIMARY, who, Selector.Shape.CIRCLE, 0, 0, 0, 0, Selector.Anchor.ORIGIN,
                        1, ctx.bool(a, "include_self", true), false);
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
                double offset = ctx.number(s, "offset", 0);
                if (offset != 0 && shape != Selector.Shape.CIRCLE) {
                    ctx.warn(s, "offset", "offset only applies to circles");
                    offset = 0;
                } else if (Math.abs(offset) > 32) {
                    ctx.error(s, "offset", "offset outside [-32, 32]");
                    offset = Math.clamp(offset, -32, 32);
                }
                return new Selector(Selector.Target.AREA, who, shape, radius, angle, length, width, anchor, max, includeSelf, los,
                        offset);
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
