package gg.resona.zone.content;

import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentManager;
import gg.resona.core.content.ContentParser;
import gg.resona.zone.model.Shape;
import gg.resona.zone.model.ShrinePalette;
import gg.resona.zone.model.SoundCue;
import gg.resona.zone.model.TitleStyle;
import gg.resona.zone.model.ZoneDef;
import gg.resona.zone.model.ZoneRules;
import gg.resona.zone.model.ZoneType;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/** Parses {@code content/zones/*.yml}. Format: {@code docs/modules/zone.md} §3.1. */
public final class ZoneParser implements ContentParser<ZoneDef> {

    private static final Set<String> KEYS = Set.of("name", "subtitle", "type", "level", "world", "priority", "shape", "rules",
            "title", "discovery_xp", "color", "aliases", "shrine", "description");
    private static final Set<String> RULE_KEYS = Set.of("pvp", "mob_spawning", "build", "fall_damage", "flight", "enterable",
            "weather", "time", "ambient");
    private static final Set<String> SOURCES = Set.of("master", "music", "record", "weather", "block", "hostile", "neutral",
            "player", "ambient", "voice", "ui");

    private final Predicate<String> blockMaterial;
    private final Predicate<String> soundKey;

    /**
     * @param blockMaterial true for a Bukkit block material name (upper case)
     * @param soundKey      true for a known sound event key ({@code minecraft:...})
     */
    public ZoneParser(Predicate<String> blockMaterial, Predicate<String> soundKey) {
        this.blockMaterial = blockMaterial;
        this.soundKey = soundKey;
    }

    @Override
    public ZoneDef parse(String id, ConfigurationSection s, ContentContext ctx) {
        for (String k : s.getKeys(false)) {
            if (!KEYS.contains(k)) ctx.warn(s, k, "unknown key");
        }
        String name = ctx.requireString(s, "name");
        String subtitle = ctx.string(s, "subtitle", "");
        ZoneType type = ctx.enumValue(s, "type", ZoneType.class, ZoneType.FIELD);
        int min = 0, max = 0;
        if (s.contains("level")) {
            double[] lv = Yaml.numbers(ctx, s, "level", 2, 2);
            if (lv != null) {
                min = (int) lv[0];
                max = (int) lv[1];
                if (min < 1 || max < min || max > 1000) {
                    ctx.error(s, "level", "level range must be [min, max] with 1 <= min <= max");
                    min = max = 0;
                }
            }
        }
        String world = s.getString("world");
        if (world != null && world.isBlank()) world = null;
        int priority = ctx.integer(s, "priority", 0);
        Shape shape = ShapeParser.parse(ctx.section(s, "shape"), ctx, min, max);
        if (shape == null && !s.contains("shape")) ctx.error(s, "shape", "zone needs a shape");
        ZoneRules rules = parseRules(ctx, s.getConfigurationSection("rules"), type.defaults());
        TitleStyle title = parseTitle(ctx, s.getConfigurationSection("title"), type);
        long xp = ctx.integer(s, "discovery_xp", 0);
        if (xp < 0) {
            ctx.error(s, "discovery_xp", "must be >= 0");
            xp = 0;
        }
        String color = ctx.string(s, "color", defaultColor(type));
        List<String> aliases = new ArrayList<>();
        for (String a : ctx.strings(s, "aliases")) {
            String al = Yaml.id(a);
            if (al == null || !ContentManager.ID_PATTERN.matcher(al).matches()) ctx.error(s, "aliases", "invalid alias '" + a + "'");
            else if (al.equals(id)) ctx.warn(s, "aliases", "alias equals the zone id");
            else aliases.add(al);
        }
        ShrinePalette palette = parsePalette(ctx, s.getConfigurationSection("shrine"), ShrinePalette.DEFAULT);
        List<String> description = ctx.strings(s, "description");
        if (shape == null) return null;
        return new ZoneDef(id, name, subtitle, type, min, max, world, priority, shape, rules, title, xp, color, aliases,
                palette, description);
    }

    private static String defaultColor(ZoneType t) {
        return switch (t) {
            case SAFE_TOWN, DUNGEON_ENTRY -> "secondary";
            case PVP -> "error";
            case UNCHARTED -> "accent";
            case FIELD -> "primary";
        };
    }

    private ZoneRules parseRules(ContentContext ctx, ConfigurationSection r, ZoneRules d) {
        if (r == null) return d;
        for (String k : r.getKeys(false)) {
            if (!RULE_KEYS.contains(k)) ctx.warn(r, k, "unknown rule");
        }
        double fall = ctx.number(r, "fall_damage", d.fallDamage());
        if (fall < 0) {
            ctx.error(r, "fall_damage", "must be >= 0");
            fall = d.fallDamage();
        }
        ZoneRules.Weather weather = ctx.enumValue(r, "weather", ZoneRules.Weather.class, d.weather());
        long time = d.time();
        if (r.contains("time")) {
            Object o = r.get("time");
            if (o instanceof Number n && n.longValue() >= 0 && n.longValue() < 24000) time = n.longValue();
            else if (o instanceof String str && str.equalsIgnoreCase("none")) time = -1;
            else ctx.error(r, "time", "expected 0..23999 or 'none'");
        }
        SoundCue ambient = r.contains("ambient") ? parseSound(ctx, r, "ambient") : d.ambient();
        return new ZoneRules(ctx.bool(r, "pvp", d.pvp()), ctx.bool(r, "mob_spawning", d.mobSpawning()),
                ctx.bool(r, "build", d.build()), fall, ctx.bool(r, "flight", d.flight()), ctx.bool(r, "enterable", d.enterable()),
                weather, time, ambient);
    }

    private TitleStyle parseTitle(ContentContext ctx, ConfigurationSection t, ZoneType type) {
        TitleStyle.Mode defMode = type == ZoneType.DUNGEON_ENTRY ? TitleStyle.Mode.SUBTLE : TitleStyle.Mode.FULL;
        TitleStyle d = TitleStyle.DEFAULT;
        if (t == null) return new TitleStyle(defMode, d.fadeIn(), d.stay(), d.fadeOut(), null);
        TitleStyle.Mode mode = ctx.enumValue(t, "style", TitleStyle.Mode.class, defMode);
        int in = ticks(ctx, t, "fade_in", d.fadeIn());
        int stay = ticks(ctx, t, "stay", d.stay());
        int out = ticks(ctx, t, "fade_out", d.fadeOut());
        SoundCue sound = t.contains("sound") ? parseSound(ctx, t, "sound") : null;
        return new TitleStyle(mode, in, stay, out, sound);
    }

    /** Seconds in YAML → ticks. */
    private static int ticks(ContentContext ctx, ConfigurationSection s, String key, int defTicks) {
        double sec = ctx.number(s, key, defTicks / 20.0);
        if (sec < 0 || sec > 30) {
            ctx.error(s, key, "seconds must be within 0..30");
            return defTicks;
        }
        return (int) Math.round(sec * 20);
    }

    /** {@code key} as a plain sound key or {sound, category, volume, pitch, interval}. */
    SoundCue parseSound(ContentContext ctx, ConfigurationSection parent, String key) {
        if (parent.isString(key)) {
            String k = parent.getString(key);
            if (k.equalsIgnoreCase("none")) return null;
            return checkSound(ctx, parent, key, new SoundCue(normalizeKey(k), "ambient", 1f, 1f, 0));
        }
        ConfigurationSection c = parent.getConfigurationSection(key);
        if (c == null) {
            ctx.error(parent, key, "expected a sound key or a section {sound, category, volume, pitch, interval}");
            return null;
        }
        String k = ctx.requireString(c, "sound");
        String cat = c.getString("category", "ambient").toLowerCase(Locale.ROOT);
        if (!SOURCES.contains(cat)) {
            ctx.error(c, "category", "unknown sound category '" + cat + "'");
            cat = "ambient";
        }
        float vol = (float) ctx.number(c, "volume", 1);
        float pitch = (float) ctx.number(c, "pitch", 1);
        if (vol <= 0 || vol > 4) ctx.error(c, "volume", "volume must be within (0, 4]");
        if (pitch < 0.5f || pitch > 2f) ctx.error(c, "pitch", "pitch must be within 0.5..2");
        int interval = ctx.integer(c, "interval", 0);
        if (interval < 0) ctx.error(c, "interval", "interval must be >= 0 seconds");
        if (k.isEmpty()) return null;
        return checkSound(ctx, c, "sound", new SoundCue(normalizeKey(k), cat, Math.clamp(vol, 0.05f, 4f),
                Math.clamp(pitch, 0.5f, 2f), Math.max(0, interval)));
    }

    private SoundCue checkSound(ContentContext ctx, ConfigurationSection s, String key, SoundCue cue) {
        if (!soundKey.test(cue.key())) {
            ctx.error(s, key, "unknown sound '" + cue.key() + "'");
            return null;
        }
        return cue;
    }

    private static String normalizeKey(String k) {
        String t = k.trim().toLowerCase(Locale.ROOT);
        return t.contains(":") ? t : "minecraft:" + t;
    }

    ShrinePalette parsePalette(ContentContext ctx, ConfigurationSection p, ShrinePalette base) {
        if (p == null) return base;
        Map<String, String> over = new LinkedHashMap<>();
        for (String role : p.getKeys(false)) {
            if (!ShrinePalette.ROLES.contains(role)) {
                ctx.error(p, role, "unknown shrine role (" + String.join(", ", ShrinePalette.ROLES) + ")");
                continue;
            }
            String mat = p.getString(role, "").trim().toUpperCase(Locale.ROOT);
            if (mat.startsWith("MINECRAFT:")) mat = mat.substring("MINECRAFT:".length());
            if (!blockMaterial.test(mat)) {
                ctx.error(p, role, "unknown block '" + p.getString(role) + "'");
                continue;
            }
            if ((role.equals("apron") || role.equals("beam")) && !mat.endsWith("_SLAB")) {
                ctx.error(p, role, role + " must be a slab");
                continue;
            }
            if (role.equals("lantern") && !mat.endsWith("LANTERN")) {
                ctx.error(p, role, "lantern must be a lantern block");
                continue;
            }
            over.put(role, mat);
        }
        return base.with(over);
    }
}
