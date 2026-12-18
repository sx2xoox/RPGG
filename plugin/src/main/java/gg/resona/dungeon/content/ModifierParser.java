package gg.resona.dungeon.content;

import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentParser;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Parses {@code content/rift_modifiers/*.yml}. */
public final class ModifierParser implements ContentParser<ModifierDef> {

    @Override
    public ModifierDef parse(String id, ConfigurationSection s, ContentContext ctx) {
        String name = ctx.requireString(s, "name");
        String color = ctx.string(s, "color", "warning");
        String icon = ctx.string(s, "icon", "gui/rift/modifier/" + id);
        String fallback = ctx.string(s, "fallback", "paper").toLowerCase(Locale.ROOT);
        List<String> description = ctx.strings(s, "description");
        if (description.isEmpty()) ctx.error(s, "description", "at least one line required");
        int weight = ctx.integer(s, "weight", 10);
        if (weight < 0) ctx.error(s, "weight", "must be >= 0");
        List<String> excludes = ctx.strings(s, "excludes");
        List<ModifierEffect> effects = new ArrayList<>();
        List<ConfigurationSection> list = ctx.sectionList(s, "effects");
        if (list.isEmpty()) ctx.error(s, "effects", "at least one effect required");
        for (ConfigurationSection e : list) {
            ModifierEffect fx = effect(e, ctx);
            if (fx != null) effects.add(fx);
        }
        return new ModifierDef(id, name, color, icon, fallback, description, weight, excludes, effects);
    }

    private static ModifierEffect effect(ConfigurationSection e, ContentContext ctx) {
        String type = ctx.requireString(e, "type").toLowerCase(Locale.ROOT);
        return switch (type) {
            case "mob_health" -> new ModifierEffect.MobHealth(positive(e, "multiplier", ctx));
            case "mob_damage" -> new ModifierEffect.MobDamage(positive(e, "multiplier", ctx));
            case "mob_damage_taken" -> new ModifierEffect.MobDamageTaken(positive(e, "multiplier", ctx));
            case "mob_speed" -> {
                double b = ctx.number(e, "bonus", 0);
                if (b <= 0 || b > 2) ctx.error(e, "bonus", "must be in (0, 2]");
                yield new ModifierEffect.MobSpeed(b);
            }
            case "mob_affix" -> {
                double chance = ctx.number(e, "chance", 1);
                if (chance <= 0 || chance > 1) ctx.error(e, "chance", "must be in (0, 1]");
                yield new ModifierEffect.MobAffix(ctx.requireString(e, "affix"), chance);
            }
            case "player_healing" -> {
                double m = ctx.number(e, "multiplier", 1);
                if (m < 0.1 || m > 2) ctx.error(e, "multiplier", "must be in [0.1, 2]");
                yield new ModifierEffect.PlayerHealing(Math.clamp(m, 0.1, 2));
            }
            case "fire_zones" -> {
                int interval = ticks(e, "interval", 9, ctx);
                int telegraph = ticks(e, "telegraph", 1.5, ctx);
                int duration = ticks(e, "duration", 6, ctx);
                double radius = ctx.number(e, "radius", 2.5);
                double damage = ctx.number(e, "damage", 0.05);
                if (radius < 1 || radius > 6) ctx.error(e, "radius", "must be in [1, 6]");
                if (damage <= 0 || damage > 0.5) ctx.error(e, "damage", "fraction of max health per second, (0, 0.5]");
                if (telegraph >= interval) ctx.error(e, "telegraph", "must be shorter than the interval");
                yield new ModifierEffect.FireZones(interval, telegraph, duration, radius, damage);
            }
            default -> {
                ctx.error(e, "type", "unknown effect type '" + type + "'");
                yield null;
            }
        };
    }

    private static double positive(ConfigurationSection e, String key, ContentContext ctx) {
        double v = ctx.number(e, key, 1);
        if (v <= 0 || v > 10) ctx.error(e, key, "must be in (0, 10]");
        return Math.clamp(v, 0.01, 10);
    }

    private static int ticks(ConfigurationSection e, String key, double defSeconds, ContentContext ctx) {
        double sec = ctx.number(e, key, defSeconds);
        if (sec <= 0 || sec > 120) ctx.error(e, key, "seconds must be in (0, 120]");
        return (int) Math.max(1, Math.round(Math.clamp(sec, 0.05, 120) * 20));
    }
}
