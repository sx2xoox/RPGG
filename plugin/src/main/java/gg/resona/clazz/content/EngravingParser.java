package gg.resona.clazz.content;

import gg.resona.clazz.build.EngravingChange;
import gg.resona.clazz.build.EngravingDef;
import gg.resona.clazz.skill.SkillAction;
import gg.resona.combat.Element;
import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentParser;
import gg.resona.item.model.WeaponType;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Parses {@code content/engravings/*.yml} (docs/modules/diversity_builds.md §1.2). Added actions use the skill
 * action syntax and are parsed by the skill parser, so every action type and its checks apply unchanged.
 */
public final class EngravingParser implements ContentParser<EngravingDef> {

    private final SkillParser skills;

    public EngravingParser(SkillParser skills) {
        this.skills = skills;
    }

    @Override
    public EngravingDef parse(String id, ConfigurationSection s, ContentContext ctx) {
        String skill = SkillParser.lower(ctx.requireString(s, "skill"));
        EngravingDef.Kind kind = ctx.enumValue(s, "kind", EngravingDef.Kind.class, EngravingDef.Kind.EXTRA);
        String name = ctx.requireString(s, "name");
        List<String> description = ctx.strings(s, "description");
        boolean hidden = ctx.bool(s, "hidden", false);
        if (description.isEmpty()) ctx.error(s, "description", "required description missing");
        int tier = hidden ? 1 : ctx.requireInt(s, "tier", 1, 4);
        ConfigurationSection c = ctx.section(s, "changes");
        if (c == null) {
            ctx.error(s, "changes", "required changes missing");
            return new EngravingDef(id, skill, kind, name, description, tier, List.of(), hidden);
        }
        List<EngravingChange> changes = changes(c, ctx);
        if (changes.isEmpty()) ctx.error(s, "changes", "engraving changes nothing");
        Map<WeaponType, EngravingDef> variants = new LinkedHashMap<>();
        ConfigurationSection bw = ctx.section(s, "by_weapon");
        if (bw != null) for (String key : bw.getKeys(false)) {
            ConfigurationSection v = ctx.section(bw, key);
            WeaponType type = WeaponType.byId(key);
            if (type == null || v == null) {
                ctx.error(bw, key, "expected a weapon type with name, description or changes");
                continue;
            }
            List<EngravingChange> own = v.contains("changes") ? changes(ctx.section(v, "changes"), ctx) : changes;
            variants.put(type, new EngravingDef(id, skill, kind, v.getString("name", name),
                    v.contains("description") ? ctx.strings(v, "description") : List.copyOf(description), tier, List.copyOf(own), hidden));
        }
        return new EngravingDef(id, skill, kind, name, List.copyOf(description), tier, List.copyOf(changes), hidden, Map.copyOf(variants));
    }

    private List<EngravingChange> changes(ConfigurationSection c, ContentContext ctx) {
        List<EngravingChange> changes = new ArrayList<>();
        // fixed order regardless of YAML key order: replace → element → form → add → scale
        if (c.contains("replace")) changes.add(new EngravingChange.Replace(skills.actions(ctx, c, "replace", 0, 0)));
        if (c.contains("element") || c.contains("statuses")) {
            Element el = null;
            if (c.contains("element")) {
                String raw = c.getString("element", "").toUpperCase(Locale.ROOT);
                try {
                    el = Element.valueOf(raw);
                } catch (IllegalArgumentException ex) {
                    ctx.error(c, "element", "unknown element " + raw);
                }
            }
            Map<String, String> statuses = new LinkedHashMap<>();
            ConfigurationSection st = c.getConfigurationSection("statuses");
            if (st != null) for (String k : st.getKeys(false)) statuses.put(SkillParser.lower(k), SkillParser.lower(st.getString(k, k)));
            changes.add(new EngravingChange.ElementSwap(el, Map.copyOf(statuses), ctx.bool(c, "keep_display", false)));
        }
        if (c.contains("form")) {
            ConfigurationSection f = ctx.section(c, "form");
            if (f != null) changes.add(form(f, ctx));
        }
        if (c.contains("add") || c.contains("add_on_cast") || c.contains("add_on_path")) {
            List<SkillAction> impact = skills.actions(ctx, c, "add", 0, 0);
            List<SkillAction> onCast = skills.actions(ctx, c, "add_on_cast", 0, 0);
            changes.add(new EngravingChange.Add(impact, onCast, skills.actions(ctx, c, "add_on_path", 1, 0)));
        }
        double power = num(ctx, c, "power", 1, 0.1, 3);
        double cooldown = num(ctx, c, "cooldown", 1, 0.2, 4);
        double cost = num(ctx, c, "cost", 1, 0, 4);
        double castTime = num(ctx, c, "cast_time", 1, 0, 4);
        if (power != 1 || cooldown != 1 || cost != 1 || castTime != 1)
            changes.add(new EngravingChange.Scale(power, cooldown, cost, castTime));
        return changes;
    }

    private static EngravingChange.Form form(ConfigurationSection f, ContentContext ctx) {
        EngravingChange.FormType type = ctx.enumValue(f, "type", EngravingChange.FormType.class, EngravingChange.FormType.ZONE);
        return new EngravingChange.Form(type,
                num(ctx, f, "radius", type == EngravingChange.FormType.ZONE ? 3 : 0, 0, 12),
                num(ctx, f, "duration", 4, 0.5, 20),
                (int) num(ctx, f, "interval", 20, 5, 100),
                num(ctx, f, "power", type == EngravingChange.FormType.ZONE ? 0.3 : 1, 0.05, 3),
                (int) num(ctx, f, "jumps", 3, 0, 8),
                num(ctx, f, "range", 6, 0, 16),
                num(ctx, f, "falloff", 0.8, 0.1, 1.5),
                (int) num(ctx, f, "delay", 20, 0, 100),
                num(ctx, f, "speed", 1.4, 0, 4),
                (int) num(ctx, f, "pierce", 0, -1, 20),
                num(ctx, f, "distance", 0, 0, 48),
                (int) num(ctx, f, "count", 2, 0, 12),
                num(ctx, f, "spread", 0, 0, 180),
                (int) num(ctx, f, "limit", 2, 1, 6));
    }

    private static double num(ContentContext ctx, ConfigurationSection s, String key, double def, double min, double max) {
        if (!s.contains(key)) return def;
        double v = s.getDouble(key, def);
        if (v < min || v > max) {
            ctx.error(s, key, key + " must be in " + min + ".." + max);
            return Math.clamp(v, min, max);
        }
        return v;
    }
}
