package gg.resona.clazz.content;

import gg.resona.clazz.model.ClassDef;
import gg.resona.clazz.model.SpecDef;
import gg.resona.clazz.model.WeaponFamily;
import gg.resona.clazz.skill.Fx;
import gg.resona.combat.Element;
import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentManager;
import gg.resona.core.content.ContentParser;
import gg.resona.item.model.ArmorType;
import gg.resona.item.model.WeaponType;
import gg.resona.stat.Stat;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Parses {@code content/classes/*.yml}. Format: {@code docs/modules/clazz.md}. */
public final class ClassParser implements ContentParser<ClassDef> {

    private final FxParser fx;

    public ClassParser(FxParser fx) {
        this.fx = fx;
    }

    @Override
    public ClassDef parse(String id, ConfigurationSection s, ContentContext ctx) {
        String name = ctx.requireString(s, "name");
        String epithet = ctx.requireString(s, "epithet");
        List<String> description = ctx.strings(s, "description");
        if (description.isEmpty()) ctx.error(s, "description", "required description missing");
        String role = ctx.requireString(s, "role");
        int difficulty = ctx.requireInt(s, "difficulty", 1, 3);
        String color = SkillParser.lower(s.getString("color", "primary"));
        if (!FxParser.isPaletteColor(color)) {
            ctx.error(s, "color", "unknown palette color '" + color + "'");
            color = "primary";
        }
        Stat main = ctx.enumValue(s, "main_stat", Stat.class, Stat.STRENGTH);
        Stat secondary = ctx.enumValue(s, "secondary_stat", Stat.class, Stat.VITALITY);
        if (main.category() != Stat.Category.PRIMARY) ctx.error(s, "main_stat", "main stat must be a primary stat");
        if (secondary.category() != Stat.Category.PRIMARY) ctx.error(s, "secondary_stat", "secondary stat must be a primary stat");
        if (main == secondary) ctx.error(s, "secondary_stat", "secondary stat equals main stat");

        Map<Stat, Double> growth = new EnumMap<>(Stat.class);
        ConfigurationSection g = ctx.section(s, "growth");
        if (g != null) {
            for (String key : g.getKeys(false)) {
                Stat stat;
                try {
                    stat = Stat.valueOf(key.trim().toUpperCase(java.util.Locale.ROOT));
                } catch (IllegalArgumentException e) {
                    ctx.error(g, key, "unknown stat '" + key + "'");
                    continue;
                }
                double v = FxParser.nonNegative(ctx, g, key, 0, 20);
                if (v > 0) growth.put(stat, v);
            }
        }

        ArmorType armor = ctx.enumValue(s, "armor", ArmorType.class, ArmorType.HEAVY);
        if (!armor.classes().contains(id)) {
            ctx.error(s, "armor", "armor type " + armor.id() + " is not wearable by class " + id);
        }

        Map<WeaponType, WeaponFamily> weapons = new LinkedHashMap<>();
        ConfigurationSection ws = ctx.section(s, "weapons");
        if (ws == null) {
            ctx.error(s, "weapons", "at least one weapon family required");
        } else {
            for (String key : ws.getKeys(false)) {
                ConfigurationSection w = ws.getConfigurationSection(key);
                if (w == null) {
                    ctx.error(ws, key, "expected a section");
                    continue;
                }
                WeaponType type;
                try {
                    type = WeaponType.valueOf(key.trim().toUpperCase(java.util.Locale.ROOT));
                } catch (IllegalArgumentException e) {
                    ctx.error(ws, key, "unknown weapon type '" + key + "'");
                    continue;
                }
                if (!type.classId().equals(id)) {
                    ctx.error(ws, key, "weapon type " + type.id() + " belongs to class " + type.classId());
                    continue;
                }
                weapons.put(type, family(ctx, w, type));
            }
            if (weapons.isEmpty()) ctx.error(s, "weapons", "at least one weapon family required");
        }

        List<ClassDef.KitEntry> kit = kit(ctx, s);
        List<String> skills = ids(ctx, s, "skills");
        List<String> starting = ids(ctx, s, "starting_skills");
        for (String sk : starting) {
            if (!skills.contains(sk)) ctx.error(s, "starting_skills", "starting skill '" + sk + "' is not in skills");
        }
        if (starting.size() > gg.resona.clazz.engine.Loadout.SLOTS) {
            ctx.error(s, "starting_skills", "more starting skills than skill slots");
        }

        Map<String, SpecDef> specs = new LinkedHashMap<>();
        ConfigurationSection sp = ctx.section(s, "specs");
        if (sp != null) {
            for (String key : sp.getKeys(false)) {
                ConfigurationSection c = sp.getConfigurationSection(key);
                if (c == null || !ContentManager.ID_PATTERN.matcher(key).matches()) {
                    ctx.error(sp, key, "expected a spec section with a lower_snake_case id");
                    continue;
                }
                List<String> sd = ctx.strings(c, "description");
                if (sd.isEmpty()) ctx.error(c, "description", "required description missing");
                specs.put(key, new SpecDef(key, ctx.requireString(c, "name"), ctx.requireString(c, "role"), sd,
                        c.getString("icon", "spec/" + key), ids(ctx, c, "skills"), ids(ctx, c, "passives")));
            }
        }

        return new ClassDef(id, name, epithet, description, role, difficulty, color, main, secondary,
                Collections.unmodifiableMap(growth), armor, Collections.unmodifiableMap(weapons), List.copyOf(kit),
                skills, starting, Collections.unmodifiableMap(specs));
    }

    private WeaponFamily family(ContentContext ctx, ConfigurationSection w, WeaponType type) {
        String kitItem = SkillParser.lower(ctx.requireString(w, "kit_item"));
        WeaponFamily.BasicAttack basic = ctx.enumValue(w, "basic", WeaponFamily.BasicAttack.class,
                WeaponFamily.BasicAttack.MELEE);
        WeaponFamily.Bolt bolt = null;
        ConfigurationSection b = ctx.section(w, "bolt");
        if (basic == WeaponFamily.BasicAttack.BOLT) {
            if (b == null) {
                ctx.error(w, "bolt", "basic: bolt needs a bolt section");
            } else {
                List<Fx.Sound> sounds = new ArrayList<>();
                for (ConfigurationSection snd : ctx.sectionList(b, "sounds")) {
                    Fx.Sound parsed = fx.sound(ctx, snd);
                    if (parsed != null) sounds.add(parsed);
                }
                double coefficient = ctx.number(b, "coefficient", 0.6);
                if (!(coefficient > 0) || coefficient > 5) ctx.error(b, "coefficient", "coefficient outside (0, 5]");
                double cooldown = ctx.number(b, "cooldown", 0.8);
                if (!(cooldown >= 0.2) || cooldown > 5) ctx.error(b, "cooldown", "cooldown outside [0.2, 5]");
                double speed = ctx.number(b, "speed", 1.6);
                if (!(speed > 0) || speed > 6) ctx.error(b, "speed", "speed outside (0, 6]");
                double range = ctx.number(b, "range", 20);
                if (!(range > 0) || range > 48) ctx.error(b, "range", "range outside (0, 48]");
                bolt = new WeaponFamily.Bolt(Math.clamp(coefficient, 0.01, 5), ctx.enumValue(b, "element", Element.class,
                        Element.PHYSICAL), Math.clamp(cooldown, 0.2, 5), Math.clamp(speed, 0.1, 6), Math.clamp(range, 1, 48),
                        FxParser.nonNegative(ctx, b, "hit_radius", 0.45, 2), fx.particle(ctx, ctx.section(b, "trail")),
                        List.copyOf(sounds), fx.hit(ctx, ctx.section(b, "hit")));
            }
        } else if (b != null) {
            ctx.warn(w, "bolt", "bolt section ignored for basic: " + basic.name().toLowerCase(java.util.Locale.ROOT));
        }
        boolean quickCast = ctx.bool(w, "quick_cast", basic != WeaponFamily.BasicAttack.BOW);
        if (quickCast && basic == WeaponFamily.BasicAttack.BOW) {
            ctx.error(w, "quick_cast", "bows use right-click to draw; quick cast is not possible");
            quickCast = false;
        }
        return new WeaponFamily(type, kitItem, basic, bolt, quickCast, ctx.requireString(w, "summary"));
    }

    private static List<ClassDef.KitEntry> kit(ContentContext ctx, ConfigurationSection s) {
        List<ClassDef.KitEntry> out = new ArrayList<>();
        if (!s.contains("kit")) return out;
        if (!s.isList("kit")) {
            ctx.error(s, "kit", "expected a list of item ids or {item, amount}");
            return out;
        }
        List<?> raw = s.getList("kit");
        for (int i = 0; i < raw.size(); i++) {
            Object o = raw.get(i);
            String item = null;
            int amount = 1;
            if (o instanceof String str) {
                item = str;
            } else if (o instanceof Map<?, ?> m) {
                Object it = m.get("item");
                Object am = m.get("amount");
                item = it == null ? null : it.toString();
                if (am instanceof Number n) amount = n.intValue();
                else if (am != null) ctx.error(s, "kit[" + i + "].amount", "expected integer");
            }
            if (item == null || item.isBlank()) {
                ctx.error(s, "kit[" + i + "]", "expected an item id or {item, amount}");
                continue;
            }
            if (amount < 1 || amount > 64) {
                ctx.error(s, "kit[" + i + "].amount", "amount outside [1, 64]");
                amount = Math.clamp(amount, 1, 64);
            }
            out.add(new ClassDef.KitEntry(SkillParser.lower(item), amount));
        }
        return out;
    }

    private static List<String> ids(ContentContext ctx, ConfigurationSection s, String key) {
        Set<String> out = new LinkedHashSet<>();
        for (String raw : ctx.strings(s, key)) {
            String v = SkillParser.lower(raw);
            if (!ContentManager.ID_PATTERN.matcher(v).matches()) {
                ctx.error(s, key, "invalid id '" + raw + "'");
            } else if (!out.add(v)) {
                ctx.error(s, key, "duplicate id '" + v + "'");
            }
        }
        return List.copyOf(out);
    }
}
