package gg.resona.clazz.content;

import gg.resona.clazz.skill.Fx;
import gg.resona.core.content.ContentContext;
import gg.resona.core.text.Palette;
import org.bukkit.Color;
import org.bukkit.Particle;
import org.bukkit.configuration.ConfigurationSection;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/** Parses particle, sound, display and hit-burst specs. Shared by skill and class parsers. */
public final class FxParser {

    private static final Pattern SOUND_KEY = Pattern.compile("([a-z0-9_.-]+:)?[a-z0-9_./-]+");
    private static final Pattern MODEL_KEY = Pattern.compile("[a-z0-9_./-]+");
    private static final Set<String> PALETTE = new HashSet<>();

    static {
        for (Field f : Palette.class.getFields()) {
            if (Modifier.isStatic(f.getModifiers()) && f.getType() == net.kyori.adventure.text.format.TextColor.class) {
                PALETTE.add(f.getName().toLowerCase(Locale.ROOT));
            }
        }
    }

    private final Predicate<String> soundExists;

    /** @param soundExists true when a namespaced sound event id exists (server registry; tests accept all) */
    public FxParser(Predicate<String> soundExists) {
        this.soundExists = soundExists;
    }

    public static boolean isPaletteColor(String name) {
        return name != null && PALETTE.contains(name.toLowerCase(Locale.ROOT));
    }

    /** Particle data types the renderer can supply. */
    public static boolean supported(Particle p) {
        Class<?> t = p.getDataType();
        return t == Void.class || t == Particle.DustOptions.class || t == Color.class || t == Particle.Trail.class;
    }

    public Fx.Particle particle(ContentContext ctx, ConfigurationSection s) {
        if (s == null) return null;
        String raw = ctx.requireString(s, "particle");
        Particle type = particleType(ctx, s, "particle", raw);
        if (type == null) return null;
        String color = s.getString("color");
        if (type.getDataType() != Void.class) {
            if (color == null) {
                ctx.error(s, "color", "particle " + raw + " needs a palette color");
                color = "secondary";
            }
        }
        if (color != null && !isPaletteColor(color)) {
            ctx.error(s, "color", "unknown palette color '" + color + "'");
            color = "secondary";
        }
        Fx.Shape shape = ctx.enumValue(s, "shape", Fx.Shape.class, Fx.Shape.POINT);
        Fx.At at = ctx.enumValue(s, "at", Fx.At.class, Fx.At.ORIGIN);
        // a line's radius draws it as two rails that far to each side (FxPlayer); unset, it is one centre line
        double radius = nonNegative(ctx, s, "radius", shape == Fx.Shape.LINE ? 0.0 : 1.0, 32);
        double angle = nonNegative(ctx, s, "angle", 90, 360);
        double length = nonNegative(ctx, s, "length", 4, 48);
        double height = nonNegative(ctx, s, "height", 2, 16);
        double turns = nonNegative(ctx, s, "turns", 2, 12);
        int defPoints = switch (shape) {
            case RING -> Math.max(8, (int) Math.round(radius * 8));
            case ARC -> Math.max(6, (int) Math.round(radius * angle / 30));
            case LINE -> Math.max(4, (int) Math.round(length * 3));
            case SPIRAL -> 24;
            case SPHERE -> 30;
            case LINK -> 2;
            case SECTOR, SLASH -> Math.max(8, (int) Math.round(radius * angle / 24));
            case WAVE -> Math.max(10, (int) Math.round(radius * 10));
            case PILLAR -> Math.max(10, (int) Math.round(radius * 8));
            case POINT, BURST -> 1;
        };
        int points = intIn(ctx, s, "points", defPoints, 1, 256);
        int count = intIn(ctx, s, "count", shape == Fx.Shape.BURST ? 12 : 1, 1, 200);
        double spread = nonNegative(ctx, s, "spread", shape == Fx.Shape.BURST ? 0.4 : 0.0, 8);
        double speed = nonNegative(ctx, s, "speed", 0, 4);
        double y = ctx.number(s, "y", 0.1);
        float size = (float) nonNegative(ctx, s, "size", 1.0, 4);
        double offset = ctx.number(s, "offset", 0.0);
        if (offset < -16 || offset > 48) {
            ctx.error(s, "offset", "offset must be within -16..48");
            offset = Math.clamp(offset, -16, 48);
        }
        return new Fx.Particle(type.name(), color, size, shape, at, radius, angle, length, height, turns, points, count,
                spread, speed, y, offset);
    }

    public Fx.Sound sound(ContentContext ctx, ConfigurationSection s) {
        if (s == null) return null;
        String raw = ctx.requireString(s, "sound").trim().toLowerCase(Locale.ROOT);
        if (raw.isEmpty()) return null;
        String key = raw.contains(":") ? raw : "minecraft:" + raw;
        if (!SOUND_KEY.matcher(key).matches()) {
            ctx.error(s, "sound", "malformed sound id '" + raw + "'");
            return null;
        }
        if (!soundExists.test(key)) {
            ctx.error(s, "sound", "unknown sound '" + key + "'");
            return null;
        }
        float volume = (float) nonNegative(ctx, s, "volume", 1.0, 4);
        float pitch = (float) ctx.number(s, "pitch", 1.0);
        if (pitch < 0.5f || pitch > 2.0f) {
            ctx.error(s, "pitch", "pitch must be within 0.5..2.0");
            pitch = Math.clamp(pitch, 0.5f, 2.0f);
        }
        Fx.At at = ctx.enumValue(s, "at", Fx.At.class, Fx.At.ORIGIN);
        return new Fx.Sound(key, volume, pitch, at);
    }

    public Fx.Display display(ContentContext ctx, ConfigurationSection s) {
        if (s == null) return null;
        String model = ctx.requireString(s, "model").trim();
        if (!MODEL_KEY.matcher(model).matches()) {
            ctx.error(s, "model", "invalid item model path '" + model + "'");
            return null;
        }
        String material = s.getString("material", "amethyst_shard").toLowerCase(Locale.ROOT);
        float scale = (float) nonNegative(ctx, s, "scale", 1.0, 8);
        double height = ctx.number(s, "height", 0.0);
        boolean spin = ctx.bool(s, "spin", false);
        return new Fx.Display(model, material, scale, height, spin);
    }

    /** A drawn flipbook ({@code book: slash_a, frames: 6, scale: 3.4, roll: 24, ...}). */
    public Fx.Book book(ContentContext ctx, ConfigurationSection s) {
        if (s == null) return null;
        String name = ctx.requireString(s, "book").trim();
        if (!MODEL_KEY.matcher(name).matches()) {
            ctx.error(s, "book", "invalid flipbook name '" + name + "'");
            return null;
        }
        if (gg.resona.clazz.engine.Flipbook.of(name) == null) {
            ctx.error(s, "book", "unknown drawing '" + name + "'");
            return null;
        }
        String color = s.getString("color", "physical");
        if (!gg.resona.clazz.engine.Tone.known(color)) {
            ctx.error(s, "color", "unknown colour '" + color + "'");
            color = "physical";
        }
        gg.resona.clazz.engine.Flipbook art = gg.resona.clazz.engine.Flipbook.of(name);
        Fx.Look look = new Fx.Look(color, nonNegative(ctx, s, "wide", 1, 8), nonNegative(ctx, s, "tall", 1, 8),
                nonNegative(ctx, s, "length", 0, 48), intIn(ctx, s, "stay", 0, 0, 1200), nonNegative(ctx, s, "grow", 1, 8),
                ctx.number(s, "spin", 0), ctx.number(s, "travel", 0), ctx.number(s, "rise", 0), ctx.number(s, "side", 0),
                ctx.bool(s, "link", false), ctx.number(s, "ahead", 0));
        return new Fx.Book(name, intIn(ctx, s, "frames", 0, 0, 24), intIn(ctx, s, "hold", 1, 1, 20),
                (float) nonNegative(ctx, s, "scale", 1.0, 16), ctx.number(s, "y", art.flat() ? 0.08 : 1.0), ctx.number(s, "forward", 0.0),
                ctx.number(s, "pitch", 0.0), ctx.number(s, "roll", 0.0), ctx.number(s, "turn", 0.0),
                nonNegative(ctx, s, "aim", 0.0, 1), intIn(ctx, s, "delay", 0, 0, 200), ctx.bool(s, "follow", false),
                ctx.bool(s, "billboard", art.billboard()), ctx.enumValue(s, "at", Fx.At.class, Fx.At.CASTER), look);
    }

    public Fx.Hit hit(ContentContext ctx, ConfigurationSection s) {
        if (s == null) return null;
        String raw = ctx.requireString(s, "particle");
        Particle type = particleType(ctx, s, "particle", raw);
        if (type == null) return null;
        String color = s.getString("color");
        if (type.getDataType() != Void.class && color == null) {
            ctx.error(s, "color", "particle " + raw + " needs a palette color");
            color = "secondary";
        }
        if (color != null && !isPaletteColor(color)) {
            ctx.error(s, "color", "unknown palette color '" + color + "'");
            color = "secondary";
        }
        return new Fx.Hit(type.name(), color, intIn(ctx, s, "count", 8, s.contains("flash") ? 0 : 1, 60), book(ctx, ctx.section(s, "flash")));
    }

    private static Particle particleType(ContentContext ctx, ConfigurationSection s, String key, String raw) {
        if (raw == null || raw.isBlank()) return null;
        Particle type;
        try {
            type = Particle.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            ctx.error(s, key, "unknown particle '" + raw + "'");
            return null;
        }
        if (!supported(type)) {
            ctx.error(s, key, "particle '" + raw + "' needs data that skills cannot supply");
            return null;
        }
        return type;
    }

    static double nonNegative(ContentContext ctx, ConfigurationSection s, String key, double def, double max) {
        double v = ctx.number(s, key, def);
        if (v < 0 || v > max || !Double.isFinite(v)) {
            ctx.error(s, key, "value " + v + " outside [0, " + max + "]");
            return Math.clamp(Double.isFinite(v) ? v : def, 0, max);
        }
        return v;
    }

    static int intIn(ContentContext ctx, ConfigurationSection s, String key, int def, int min, int max) {
        int v = ctx.integer(s, key, def);
        if (v < min || v > max) {
            ctx.error(s, key, "value " + v + " outside [" + min + ", " + max + "]");
            return Math.clamp(v, min, max);
        }
        return v;
    }
}
