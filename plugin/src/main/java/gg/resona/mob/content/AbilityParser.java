package gg.resona.mob.content;

import gg.resona.combat.Element;
import gg.resona.core.content.ContentContext;
import gg.resona.mob.model.AbilityDef;
import gg.resona.mob.model.AbilityType;
import gg.resona.mob.model.ProjectileKind;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Parses {@code abilities: [...]} lists with per-type defaults. */
final class AbilityParser {
    private AbilityParser() {
    }

    /** Minimum telegraph for abilities that hit an area the player must leave (1 second per design rule). */
    static final int MIN_DODGE_CAST = 20;

    private record Defaults(double cooldown, double cast, double coefficient, double minRange, double maxRange,
                            double radius, double width, double length, int count, double speed, double duration,
                            double interval) {
    }

    private static Defaults defaults(AbilityType t) {
        return switch (t) {
            case CHARGE -> new Defaults(10, 0.9, 1.6, 4, 14, 0, 1.0, 14, 0, 1.1, 0, 0);
            case LEAP_SLAM -> new Defaults(12, 1.2, 1.8, 3, 16, 3.5, 0, 0, 0, 0, 0, 0);
            case PROJECTILE_VOLLEY -> new Defaults(8, 0.8, 0.8, 3, 24, 0, 0, 0, 3, 1.2, 0, 0);
            case AOE_PULSE -> new Defaults(12, 1.2, 1.4, 0, Fields.FAR, 5, 0, 0, 0, 0, 0, 0);
            case SUMMON -> new Defaults(20, 1.5, 0, 0, Fields.FAR, 3, 0, 0, 2, 0, 0, 0);
            case HEAL_ALLIES -> new Defaults(18, 1.5, 0, 0, Fields.FAR, 10, 0, 0, 0, 0, 0, 0);
            case ENRAGE -> new Defaults(1, 1.0, 0, 0, Fields.FAR, 0, 0, 0, 0, 0, 0, 0);
            case TELEPORT_BEHIND -> new Defaults(12, 0.6, 1.2, 6, 24, 0, 0, 0, 0, 0, 0, 0);
            case BEAM -> new Defaults(14, 1.4, 2.0, 0, 18, 0, 0.8, 18, 0, 0, 0, 0.25);
            case GROUND_ZONE -> new Defaults(14, 1.0, 0.35, 0, 20, 3, 0, 0, 0, 0, 8, 0.5);
            case SIGNATURE -> new Defaults(12, 0.4, 1.2, 0, Fields.FAR, 3, 1, 16, 1, 0, 8, 0);
            case SHIELD_PHASE -> new Defaults(60, 1.5, 0, 0, Fields.FAR, 4, 0, 0, 3, 0, 25, 0);
        };
    }

    private static final Set<AbilityType> DODGEABLE_AREA = Set.of(AbilityType.LEAP_SLAM, AbilityType.AOE_PULSE,
            AbilityType.BEAM, AbilityType.GROUND_ZONE);

    static List<AbilityDef> parseList(ContentContext ctx, ConfigurationSection s, String key, String idPrefix) {
        List<AbilityDef> out = new ArrayList<>();
        int i = 0;
        for (ConfigurationSection a : ctx.sectionList(s, key)) {
            AbilityDef d = parse(ctx, a, idPrefix + "a" + i);
            if (d != null) out.add(d);
            i++;
        }
        return out;
    }

    static AbilityDef parse(ContentContext ctx, ConfigurationSection a, String defaultId) {
        AbilityType type = ctx.enumValue(a, "type", AbilityType.class, null);
        if (type == null) {
            if (!a.contains("type")) ctx.error(a, "type", "required ability type missing");
            return null;
        }
        Defaults d = defaults(type);
        String id = Fields.lowerId(a.getString("id", defaultId));
        if (id == null || !id.matches("[a-z0-9_]+")) {
            ctx.error(a, "id", "ability id must be lower_snake_case");
            id = defaultId;
        }
        int cooldown = Fields.ticks(ctx, a, "cooldown", d.cooldown(), 0.5, 600);
        int initial = Fields.ticks(ctx, a, "initial_cooldown", Math.min(3, d.cooldown() / 2), 0, 600);
        int cast = Fields.ticks(ctx, a, "cast", d.cast(), 0, 10);
        if (DODGEABLE_AREA.contains(type) && cast < MIN_DODGE_CAST) {
            ctx.error(a, "cast", type.name().toLowerCase() + " needs at least 1.0s of telegraph so players can dodge");
            cast = MIN_DODGE_CAST;
        }
        double weight = Fields.num(ctx, a, "weight", 1, 0.01, 1000);
        int priority = (int) Fields.num(ctx, a, "priority", type == AbilityType.ENRAGE ? 100 : 0, -100, 100);
        double hpBelow = Fields.num(ctx, a, "hp_below", type == AbilityType.ENRAGE ? 0.3
                : type == AbilityType.SHIELD_PHASE ? 0.5 : 1.0, 0, 1);
        double hpAbove = Fields.num(ctx, a, "hp_above", 0, 0, 1);
        double[] range = Fields.doublePair(ctx, a, "range", new double[]{d.minRange(), d.maxRange()});
        double chance = Fields.num(ctx, a, "chance", 1, 0.01, 1);
        int minPlayers = (int) Fields.num(ctx, a, "min_players", type == AbilityType.AOE_PULSE ? 1 : 0, 0, 100);
        boolean once = ctx.bool(a, "once", type == AbilityType.ENRAGE || type == AbilityType.SHIELD_PHASE);
        double coefficient = Fields.num(ctx, a, "coefficient", d.coefficient(), 0, 50);
        Element element = Fields.element(ctx, a, "element", Element.PHYSICAL);
        var effect = Fields.effect(ctx, a, "effect");
        double radius = Fields.num(ctx, a, "radius", d.radius(), 0, 48);
        double width = Fields.num(ctx, a, "width", d.width(), 0, 8);
        double length = Fields.num(ctx, a, "length", d.length(), 0, 64);
        int count = (int) Fields.num(ctx, a, "count", d.count(), 0, 24);
        double spread = Fields.num(ctx, a, "spread", 20, 0, 180);
        double knockback = Fields.num(ctx, a, "knockback", type == AbilityType.LEAP_SLAM ? 0.8
                : type == AbilityType.AOE_PULSE ? 0.6 : type == AbilityType.CHARGE ? 0.7 : 0, 0, 4);
        ProjectileKind projectile = ctx.enumValue(a, "projectile", ProjectileKind.class, ProjectileKind.ARROW);
        double speed = Fields.num(ctx, a, "speed", projectile == ProjectileKind.ORB && !a.contains("speed") ? 0.6 : d.speed(), 0, 4);
        String model = Fields.lowerId(a.getString("model"));
        String summon = Fields.lowerId(a.getString("summon"));
        int maxSummons = (int) Fields.num(ctx, a, "max_summons", type == AbilityType.SHIELD_PHASE ? Math.max(1, count) : Math.min(24, Math.max(1, count * 2)), 1, 24);
        int duration = Fields.ticks(ctx, a, "duration", d.duration(), 0, 600);
        int interval = Math.max(1, Fields.ticks(ctx, a, "interval", d.interval() > 0 ? d.interval() : 0.5, 0.05, 30));
        double heal = Fields.num(ctx, a, "heal", type == AbilityType.HEAL_ALLIES ? 0.15 : 0, 0, 1);
        double damageBonus = Fields.num(ctx, a, "damage_bonus", type == AbilityType.ENRAGE ? 0.5 : 0, 0, 10);
        double speedBonus = Fields.num(ctx, a, "speed_bonus", type == AbilityType.ENRAGE ? 0.25 : 0, 0, 3);
        boolean mobile = ctx.bool(a, "mobile", false);
        double inner = Fields.num(ctx, a, "inner", 0, 0, 48);
        double sweep = Fields.num(ctx, a, "sweep", 0, -180, 180);
        boolean share = ctx.bool(a, "share", false);
        String script = type == AbilityType.SIGNATURE ? Fields.lowerId(a.getString("script")) : null;
        if (type == AbilityType.SIGNATURE && script == null) ctx.error(a, "script", "signature needs the script of the boss's rule");
        if (inner > 0 && type != AbilityType.AOE_PULSE) ctx.error(a, "inner", "inner (safe ring) is for aoe_pulse only");
        if (inner > 0 && inner >= radius - 1) ctx.error(a, "inner", "inner must leave at least 1 block of ring inside the radius");
        if (sweep != 0 && type != AbilityType.BEAM) ctx.error(a, "sweep", "sweep is for beam only");
        if (sweep != 0 && duration <= 0) ctx.error(a, "sweep", "a sweeping beam needs a channel duration");
        if (share && type != AbilityType.AOE_PULSE && type != AbilityType.LEAP_SLAM) {
            ctx.error(a, "share", "share (split damage) is for aoe_pulse and leap_slam only");
        }
        if (share && inner > 0) ctx.error(a, "share", "a shared hit cannot have a safe ring");
        if (type == AbilityType.BEAM && count > 12) ctx.error(a, "count", "at most 12 beams");
        if (type == AbilityType.GROUND_ZONE && count > 12) ctx.error(a, "count", "at most 12 zone targets");

        switch (type) {
            case PROJECTILE_VOLLEY -> {
                if (count < 1) ctx.error(a, "count", "volley needs at least 1 projectile");
                if (speed <= 0) ctx.error(a, "speed", "projectile speed must be positive");
            }
            case CHARGE -> {
                if (speed <= 0) ctx.error(a, "speed", "charge speed must be positive");
                if (length <= 0) ctx.error(a, "length", "charge length must be positive");
            }
            case SUMMON -> {
                if (count < 1) ctx.error(a, "count", "summon needs at least 1 minion");
            }
            case SHIELD_PHASE -> {
                if (count < 1) ctx.error(a, "count", "shield phase needs at least 1 add");
                if (duration <= 0) ctx.error(a, "duration", "shield phase needs a timeout");
            }
            case HEAL_ALLIES -> {
                if (heal <= 0) ctx.error(a, "heal", "heal fraction must be positive");
            }
            case GROUND_ZONE -> {
                if (duration <= 0) ctx.error(a, "duration", "zone needs a duration");
                if (radius <= 0) ctx.error(a, "radius", "zone needs a radius");
            }
            case LEAP_SLAM, AOE_PULSE -> {
                if (radius <= 0) ctx.error(a, "radius", "area ability needs a radius");
            }
            case BEAM -> {
                if (length <= 0) ctx.error(a, "length", "beam needs a length");
            }
            default -> {
            }
        }
        if (range[0] > range[1]) ctx.error(a, "range", "min greater than max");
        return new AbilityDef(id, type, cooldown, initial, cast, weight, priority, hpBelow, hpAbove, range[0], range[1],
                chance, minPlayers, once, coefficient, element, effect, radius, width, length, count, spread, knockback,
                speed, projectile, model, summon, maxSummons, duration, interval, heal, damageBonus, speedBonus, mobile,
                inner, sweep, share, script);
    }
}
