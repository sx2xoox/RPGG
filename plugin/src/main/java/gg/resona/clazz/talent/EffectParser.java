package gg.resona.clazz.talent;

import gg.resona.combat.Element;
import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentManager;
import gg.resona.stat.Stat;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Parses talent effect lists (talent nodes, specialization passives, synergies). Format:
 * {@code docs/modules/clazz.md} § Talents. Cross references are checked by the content validator.
 */
public final class EffectParser {

    private EffectParser() {
    }

    public static List<TalentEffect> effects(ContentContext ctx, ConfigurationSection parent, String key) {
        List<TalentEffect> out = new ArrayList<>();
        if (!parent.contains(key)) return out;
        if (!parent.isList(key)) {
            ctx.error(parent, key, "expected a list of effects");
            return out;
        }
        for (ConfigurationSection e : ctx.sectionList(parent, key)) {
            TalentEffect parsed = effect(ctx, e);
            if (parsed != null) out.add(parsed);
        }
        return List.copyOf(out);
    }

    static TalentEffect effect(ContentContext ctx, ConfigurationSection e) {
        String type = lower(ctx.requireString(e, "type"));
        if (type == null) return null;
        return switch (type) {
            case "stat" -> {
                Stat stat = ctx.enumValue(e, "stat", Stat.class, null);
                if (stat == null) {
                    ctx.error(e, "stat", "stat required");
                    yield null;
                }
                double max = stat.format() == Stat.Format.PERCENT ? 1 : 500;
                yield new TalentEffect.StatBonus(stat, perRank(ctx, e, -max, max));
            }
            case "skill_power" -> new TalentEffect.SkillPower(filter(ctx, e), perRank(ctx, e, -0.9, 2));
            case "cooldown" -> new TalentEffect.SkillCooldown(filter(ctx, e), perRank(ctx, e, 0, TalentModifiers.COOLDOWN_CAP));
            case "cost" -> new TalentEffect.SkillCost(filter(ctx, e), perRank(ctx, e, 0, TalentModifiers.COST_CAP));
            case "damage" -> new TalentEffect.Damage(filter(ctx, e), condition(ctx, e), perRank(ctx, e, -0.9, 2));
            case "crit_damage" -> new TalentEffect.CritDamage(filter(ctx, e), condition(ctx, e), perRank(ctx, e, 0, 3));
            case "damage_taken" -> new TalentEffect.DamageTaken(condition(ctx, e), perRank(ctx, e, 0, TalentModifiers.TAKEN_CAP));
            case "attribute_power" -> new TalentEffect.AttributePower(perRank(ctx, e, 0, 1));
            case "attribute_burst" -> new TalentEffect.AttributeBurst(perRank(ctx, e, 0, 3));
            case "trigger" -> trigger(ctx, e);
            default -> {
                ctx.error(e, "type", "unknown talent effect '" + type + "' (stat, skill_power, cooldown, cost, damage, "
                        + "crit_damage, damage_taken, attribute_power, attribute_burst, trigger)");
                yield null;
            }
        };
    }

    private static TalentEffect trigger(ContentContext ctx, ConfigurationSection e) {
        TalentEffect.On on = ctx.enumValue(e, "event", TalentEffect.On.class, TalentEffect.On.HIT);
        // "on" would be read as the YAML 1.1 boolean true, so the key is "event"
        if (e.contains("on") || e.contains("true")) ctx.error(e, "event", "use event: (hit, crit, kill) for triggers");
        double chance = ctx.number(e, "chance", 1);
        double chancePerRank = ctx.number(e, "chance_per_rank", 0);
        if (!(chance > 0) || chance > 1) ctx.error(e, "chance", "chance outside (0, 1]");
        if (!(chancePerRank >= 0) || chancePerRank > 1) ctx.error(e, "chance_per_rank", "chance_per_rank outside [0, 1]");
        double icd = ctx.number(e, "cooldown", 0);
        if (!(icd >= 0) || icd > 600) ctx.error(e, "cooldown", "cooldown outside [0, 600] seconds");
        ConfigurationSection o = ctx.section(e, "outcome");
        if (o == null) {
            ctx.error(e, "outcome", "trigger needs an outcome");
            return null;
        }
        String kind = lower(ctx.requireString(o, "type"));
        TalentEffect.Outcome outcome = switch (kind == null ? "" : kind) {
            case "mana" -> new TalentEffect.Mana(perRank(ctx, o, 0, 1000));
            case "heal" -> new TalentEffect.Heal(perRank(ctx, o, 0, 1));
            case "refund" -> {
                Set<String> skills = ids(ctx, o, "skills");
                if (skills.isEmpty()) ctx.error(o, "skills", "refund needs skills");
                yield new TalentEffect.Refund(skills, perRank(ctx, o, 0, 60));
            }
            case "apply" -> {
                String effect = lower(ctx.requireString(o, "effect"));
                double seconds = ctx.number(o, "duration", 0);
                if (!(seconds >= 0) || seconds > 60) ctx.error(o, "duration", "duration outside [0, 60]");
                int stacks = ctx.integer(o, "stacks", 1);
                if (stacks < 1 || stacks > 10) ctx.error(o, "stacks", "stacks outside [1, 10]");
                yield effect == null ? null : new TalentEffect.Apply(effect, Math.clamp(seconds, 0, 60), Math.clamp(stacks, 1, 10),
                        ctx.bool(o, "self", false));
            }
            case "consume" -> {
                String effect = lower(ctx.requireString(o, "effect"));
                yield effect == null ? null : new TalentEffect.Consume(effect);
            }
            default -> {
                ctx.error(o, "type", "unknown outcome '" + kind + "' (mana, heal, refund, apply, consume)");
                yield null;
            }
        };
        if (outcome == null) return null;
        return new TalentEffect.Trigger(on, filter(ctx, e), condition(ctx, e), Math.clamp(chance, 0.001, 1),
                Math.clamp(chancePerRank, 0, 1), Math.clamp(icd, 0, 600), outcome);
    }

    private static double perRank(ContentContext ctx, ConfigurationSection s, double min, double max) {
        if (!s.contains("per_rank")) {
            ctx.error(s, "per_rank", "per_rank value required");
            return 0;
        }
        double v = ctx.number(s, "per_rank", 0);
        if (!(v >= min) || v > max || v == 0) {
            ctx.error(s, "per_rank", "per_rank " + v + " outside [" + min + ", " + max + "] or zero");
            return Math.clamp(v, min, max);
        }
        return v;
    }

    static HitFilter filter(ContentContext ctx, ConfigurationSection e) {
        Set<String> skills = ids(ctx, e, "skills");
        Set<String> tags = ids(ctx, e, "tags");
        Set<HitFilter.Kind> kinds = EnumSet.noneOf(HitFilter.Kind.class);
        for (String k : ctx.strings(e, "kinds")) {
            try {
                kinds.add(HitFilter.Kind.valueOf(k.trim().toUpperCase(Locale.ROOT)));
            } catch (IllegalArgumentException ex) {
                ctx.error(e, "kinds", "unknown hit kind '" + k + "' (basic, skill, dot)");
            }
        }
        Set<Element> elements = EnumSet.noneOf(Element.class);
        for (String k : ctx.strings(e, "elements")) {
            try {
                elements.add(Element.valueOf(k.trim().toUpperCase(Locale.ROOT)));
            } catch (IllegalArgumentException ex) {
                ctx.error(e, "elements", "unknown element '" + k + "'");
            }
        }
        Boolean area = e.contains("area") ? ctx.bool(e, "area", false) : null;
        if (skills.isEmpty() && tags.isEmpty() && kinds.isEmpty() && elements.isEmpty() && area == null) return HitFilter.ANY;
        return new HitFilter(Set.copyOf(skills), Set.copyOf(tags), Set.copyOf(kinds), Set.copyOf(elements), area);
    }

    static Condition condition(ContentContext ctx, ConfigurationSection e) {
        ConfigurationSection w = ctx.section(e, "when");
        if (w == null) return Condition.ALWAYS;
        Set<String> known = Set.of("target_status", "target_stacks", "target_missing", "target_health_below",
                "target_health_above", "target_elite", "marked_by", "mark_seconds", "min_distance", "max_distance",
                "self_status", "self_health_below", "self_health_above", "blades_within");
        for (String k : w.getKeys(false)) if (!known.contains(k)) ctx.error(w, k, "unknown condition '" + k + "'");
        String marked = lower(w.getString("marked_by"));
        double markSeconds = fraction(ctx, w, "mark_seconds", marked == null ? 0 : 6, 0, 60);
        if (marked != null && markSeconds <= 0) ctx.error(w, "mark_seconds", "marked_by needs a positive mark_seconds");
        Condition c = new Condition(lower(w.getString("target_status")), ctx.integer(w, "target_stacks", 0),
                lower(w.getString("target_missing")), fraction(ctx, w, "target_health_below", 0, 0, 1),
                fraction(ctx, w, "target_health_above", 0, 0, 1), ctx.bool(w, "target_elite", false), marked, markSeconds,
                fraction(ctx, w, "min_distance", 0, 0, 64), fraction(ctx, w, "max_distance", 0, 0, 64),
                lower(w.getString("self_status")), fraction(ctx, w, "self_health_below", 0, 0, 1),
                fraction(ctx, w, "self_health_above", 0, 0, 1), fraction(ctx, w, "blades_within", 0, 0, 16));
        if (c.bladesWithin() > 0 && c.minDistance() <= 0) ctx.error(w, "blades_within", "blades_within needs min_distance");
        if (c.targetStacks() < 0 || c.targetStacks() > 100) ctx.error(w, "target_stacks", "target_stacks outside [0, 100]");
        if (c.targetStacks() > 0 && c.targetStatus() == null) ctx.error(w, "target_stacks", "target_stacks needs target_status");
        return c;
    }

    private static double fraction(ContentContext ctx, ConfigurationSection s, String key, double def, double min, double max) {
        double v = ctx.number(s, key, def);
        if (!(v >= min) || v > max) {
            ctx.error(s, key, key + " " + v + " outside [" + min + ", " + max + "]");
            return def;
        }
        return v;
    }

    static Set<String> ids(ContentContext ctx, ConfigurationSection s, String key) {
        Set<String> out = new LinkedHashSet<>();
        for (String raw : ctx.strings(s, key)) {
            String v = lower(raw);
            if (!ContentManager.ID_PATTERN.matcher(v).matches()) ctx.error(s, key, "invalid id '" + raw + "'");
            else out.add(v);
        }
        return out;
    }

    static String lower(String s) {
        return s == null ? null : s.trim().toLowerCase(Locale.ROOT);
    }
}
