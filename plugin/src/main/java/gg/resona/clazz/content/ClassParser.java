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
                SpecDef.Archetype archetype = ctx.enumValue(c, "archetype", SpecDef.Archetype.class, null);
                if (archetype == null) {
                    ctx.error(c, "archetype", "archetype required (area, single, tank, support)");
                    archetype = SpecDef.Archetype.SINGLE;
                }
                String passiveName = null;
                List<String> passiveText = List.of();
                List<gg.resona.clazz.talent.TalentEffect> passive = List.of();
                ConfigurationSection ps = ctx.section(c, "passive");
                if (ps == null) {
                    ctx.error(c, "passive", "specialization passive required");
                } else {
                    passiveName = ctx.requireString(ps, "name");
                    passiveText = ctx.strings(ps, "description");
                    if (passiveText.isEmpty()) ctx.error(ps, "description", "required description missing");
                    passive = gg.resona.clazz.talent.EffectParser.effects(ctx, ps, "effects");
                    if (passive.isEmpty()) ctx.error(ps, "effects", "passive has no effects");
                }
                specs.put(key, new SpecDef(key, ctx.requireString(c, "name"), ctx.requireString(c, "role"), sd,
                        c.getString("icon", "gui/spec/" + key), archetype, ids(ctx, c, "skills"), passiveName, passiveText,
                        passive, basicForm(ctx, ctx.section(c, "basic"))));
            }
        }
        String ultimate = s.contains("ultimate") ? SkillParser.lower(s.getString("ultimate")) : null;
        if (ultimate != null && !ContentManager.ID_PATTERN.matcher(ultimate).matches()) {
            ctx.error(s, "ultimate", "invalid id '" + ultimate + "'");
            ultimate = null;
        }
        if (ultimate != null && skills.contains(ultimate)) ctx.error(s, "ultimate", "ultimate is listed under skills too");

        return new ClassDef(id, name, epithet, description, role, difficulty, color, main, secondary,
                Collections.unmodifiableMap(growth), armor, Collections.unmodifiableMap(weapons), List.copyOf(kit),
                skills, starting, Collections.unmodifiableMap(specs), ultimate);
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
                bolt = bolt(ctx, b);
            }
        } else if (b != null) {
            ctx.warn(w, "bolt", "bolt section ignored for basic: " + basic.name().toLowerCase(java.util.Locale.ROOT));
        }
        WeaponFamily.Swing swingAttack = null;
        if (basic == WeaponFamily.BasicAttack.SWING) {
            ConfigurationSection sw = ctx.section(w, "swing");
            if (sw == null) ctx.error(w, "swing", "basic: swing needs a swing section");
            else swingAttack = swing(ctx, sw);
        }
        boolean quickCast = ctx.bool(w, "quick_cast", basic != WeaponFamily.BasicAttack.BOW);
        if (quickCast && basic == WeaponFamily.BasicAttack.BOW) {
            ctx.error(w, "quick_cast", "bows use right-click to draw; quick cast is not possible");
            quickCast = false;
        }
        double swing = 0;
        if (w.contains("swing") && basic != WeaponFamily.BasicAttack.SWING) {
            swing = ctx.number(w, "swing", 0);
            if (basic != WeaponFamily.BasicAttack.MELEE) {
                ctx.warn(w, "swing", "swing only applies to melee families");
                swing = 0;
            } else if (!(swing >= 0.25) || swing > 3) {
                ctx.error(w, "swing", "swing outside [0.25, 3] seconds");
                swing = Math.clamp(swing, 0.25, 3);
            }
        }
        return new WeaponFamily(type, kitItem, basic, bolt, quickCast, ctx.requireString(w, "summary"), swing, swingAttack);
    }

    /** {@code basic:} section of a specialization: colour and finisher of its basic attack. */
    private gg.resona.clazz.model.BasicForm basicForm(ContentContext ctx, ConfigurationSection b) {
        if (b == null) return null;
        String color = SkillParser.lower(b.getString("color", "physical"));
        if (!gg.resona.clazz.engine.Tone.known(color)) {
            ctx.error(b, "color", "unknown colour '" + color + "'");
            color = "physical";
        }
        List<gg.resona.clazz.skill.SkillAction> actions = new SkillParser(fx).actions(ctx, b, "actions", 1, 0);
        if (actions.stream().anyMatch(a -> a instanceof gg.resona.clazz.skill.SkillAction.Damage)) {
            ctx.error(b, "actions", "finisher damage goes into coefficient, element and radius");
        }
        return new gg.resona.clazz.model.BasicForm(ctx.requireString(b, "name"), ctx.requireString(b, "description"), color, art(ctx, ctx.section(b, "art")),
                FxParser.nonNegative(ctx, b, "coefficient", 0, 5), ctx.enumValue(b, "element", Element.class, Element.PHYSICAL),
                FxParser.nonNegative(ctx, b, "radius", 0, 8), fx.hit(ctx, ctx.section(b, "hit")), actions);
    }

    private gg.resona.clazz.model.BasicForm.Art art(ContentContext ctx, ConfigurationSection a) {
        if (a == null) return gg.resona.clazz.model.BasicForm.Art.NONE;
        return new gg.resona.clazz.model.BasicForm.Art(drawing(ctx, a, "sweep", gg.resona.clazz.engine.Flipbook::sweep),
                drawing(ctx, a, "whip", gg.resona.clazz.engine.Flipbook::whip),
                drawing(ctx, a, "flight", gg.resona.clazz.engine.Flipbook::flight));
    }

    private static String drawing(ContentContext ctx, ConfigurationSection a, String key, java.util.function.Predicate<String> known) {
        String name = a.getString(key);
        if (name == null || known.test(name)) return name;
        ctx.error(a, key, "unknown " + key + " drawing '" + name + "'");
        return null;
    }

    private WeaponFamily.Bolt bolt(ContentContext ctx, ConfigurationSection b) {
        double coefficient = ctx.number(b, "coefficient", 0.6);
        if (!(coefficient > 0) || coefficient > 5) ctx.error(b, "coefficient", "coefficient outside (0, 5]");
        double cooldown = ctx.number(b, "cooldown", 0.8);
        if (!(cooldown >= 0.2) || cooldown > 5) ctx.error(b, "cooldown", "cooldown outside [0.2, 5]");
        double speed = ctx.number(b, "speed", 1.6);
        if (!(speed > 0) || speed > 6) ctx.error(b, "speed", "speed outside (0, 6]");
        double range = ctx.number(b, "range", 20);
        if (!(range > 0) || range > 48) ctx.error(b, "range", "range outside (0, 48]");
        return new WeaponFamily.Bolt(Math.clamp(coefficient, 0.01, 5), ctx.enumValue(b, "element", Element.class,
                Element.PHYSICAL), Math.clamp(cooldown, 0.2, 5), Math.clamp(speed, 0.1, 6), Math.clamp(range, 1, 48),
                FxParser.nonNegative(ctx, b, "hit_radius", 0.45, 2), fx.particle(ctx, ctx.section(b, "trail")),
                sounds(ctx, b, "sounds"), fx.hit(ctx, ctx.section(b, "hit")), FxParser.intIn(ctx, b, "pierce", 0, -1, 32),
                ctx.bool(b, "return", false), fx.display(ctx, ctx.section(b, "display")));
    }

    private List<Fx.Sound> sounds(ContentContext ctx, ConfigurationSection s, String key) {
        List<Fx.Sound> sounds = new ArrayList<>();
        for (ConfigurationSection snd : ctx.sectionList(s, key)) {
            Fx.Sound parsed = fx.sound(ctx, snd);
            if (parsed != null) sounds.add(parsed);
        }
        return List.copyOf(sounds);
    }

    /** {@code swing:} section of a SWING family. Format: docs/modules/clazz_new_classes.md §3. */
    private WeaponFamily.Swing swing(ContentContext ctx, ConfigurationSection sw) {
        WeaponFamily.Swing.Shape shape = ctx.enumValue(sw, "shape", WeaponFamily.Swing.Shape.class, WeaponFamily.Swing.Shape.CONE);
        double reach = ctx.number(sw, "reach", 3.5);
        if (!(reach >= 1) || reach > 10) {
            ctx.error(sw, "reach", "reach outside [1, 10]");
            reach = Math.clamp(reach, 1, 10);
        }
        double width = FxParser.nonNegative(ctx, sw, "width", 0.9, 4);
        double angle = FxParser.nonNegative(ctx, sw, "angle", 90, 180);
        int maxTargets = FxParser.intIn(ctx, sw, "max_targets", 1, 1, 8);
        double secondary = FxParser.nonNegative(ctx, sw, "secondary_factor", 1, 1);
        double coefficient = ctx.number(sw, "coefficient", 0.8);
        if (!(coefficient > 0) || coefficient > 5) {
            ctx.error(sw, "coefficient", "coefficient outside (0, 5]");
            coefficient = Math.clamp(coefficient, 0.01, 5);
        }
        double cooldown = ctx.number(sw, "cooldown", 0.5);
        if (!(cooldown >= 0.2) || cooldown > 5) {
            ctx.error(sw, "cooldown", "cooldown outside [0.2, 5]");
            cooldown = Math.clamp(cooldown, 0.2, 5);
        }
        WeaponFamily.Swing.Tip tip = null;
        ConfigurationSection t = ctx.section(sw, "tip");
        if (t != null) {
            double from = FxParser.nonNegative(ctx, t, "from", reach * 0.7, 10);
            if (from >= reach) ctx.error(t, "from", "tip must start inside the reach");
            tip = new WeaponFamily.Swing.Tip(from, FxParser.nonNegative(ctx, t, "coefficient", coefficient, 5),
                    FxParser.nonNegative(ctx, t, "crit_bonus", 0, 1));
        }
        WeaponFamily.Swing.Close close = null;
        ConfigurationSection c = ctx.section(sw, "close");
        if (c != null) {
            close = new WeaponFamily.Swing.Close(FxParser.nonNegative(ctx, c, "within", 2, 10),
                    FxParser.nonNegative(ctx, c, "factor", 1, 1));
        }
        WeaponFamily.Swing.Combo combo = null;
        ConfigurationSection cb = ctx.section(sw, "combo");
        if (cb != null) {
            ConfigurationSection cbBolt = ctx.section(cb, "bolt");
            combo = new WeaponFamily.Swing.Combo(FxParser.intIn(ctx, cb, "every", 3, 2, 10),
                    FxParser.nonNegative(ctx, cb, "window", 2, 10),
                    cb.contains("coefficient") ? FxParser.nonNegative(ctx, cb, "coefficient", coefficient, 5) : Double.NaN,
                    new SkillParser(fx).actions(ctx, cb, "actions", 1, 0),
                    cbBolt == null ? null : bolt(ctx, cbBolt));
        }
        return new WeaponFamily.Swing(shape, reach, width, angle, maxTargets, secondary, coefficient, cooldown, tip, close,
                combo, fx.particle(ctx, ctx.section(sw, "trail")), fx.hit(ctx, ctx.section(sw, "hit")),
                fx.hit(ctx, ctx.section(sw, "tip_hit")), sounds(ctx, sw, "sounds"), sounds(ctx, sw, "tip_sounds"),
                sounds(ctx, sw, "combo_sounds"), strikes(ctx, sw));
    }

    private List<WeaponFamily.Swing.Strike> strikes(ContentContext ctx, ConfigurationSection sw) {
        List<WeaponFamily.Swing.Strike> out = new ArrayList<>();
        for (ConfigurationSection s : ctx.sectionList(sw, "strikes")) {
            List<Fx.Book> books = new ArrayList<>();
            if (s.isConfigurationSection("slash")) books.add(fx.book(ctx, ctx.section(s, "slash")));
            else for (ConfigurationSection one : ctx.sectionList(s, "slash")) books.add(fx.book(ctx, one));
            books.removeIf(java.util.Objects::isNull);
            if (books.isEmpty()) {
                ctx.error(s, "slash", "a strike needs a slash");
                continue;
            }
            out.add(new WeaponFamily.Swing.Strike(FxParser.nonNegative(ctx, s, "factor", 1, 4), List.copyOf(books), sounds(ctx, s, "sounds"),
                    sounds(ctx, s, "hit_sounds"), new SkillParser(fx).actions(ctx, s, "actions", 1, 0)));
        }
        return List.copyOf(out);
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
