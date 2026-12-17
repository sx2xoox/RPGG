package gg.resona.mob.content;

import gg.resona.combat.Element;
import gg.resona.core.content.ContentContext;
import gg.resona.mob.model.EffectSpec;
import gg.resona.mob.model.LevelRange;
import gg.resona.mob.model.ParticleSpec;
import gg.resona.mob.model.SoundSpec;
import net.kyori.adventure.key.InvalidKeyException;
import net.kyori.adventure.key.Key;
import org.bukkit.Particle;
import org.bukkit.configuration.ConfigurationSection;

import java.util.List;
import java.util.Locale;

/** Shared typed readers for mob content. Every failure is recorded in the {@link ContentContext}. */
final class Fields {
    private Fields() {
    }

    static final double FAR = 1e9;

    /** Integer or [min, max] or {min, max}. */
    static LevelRange range(ContentContext ctx, ConfigurationSection s, String key, LevelRange def, int lo, int hi) {
        if (!s.contains(key)) return def;
        Object o = s.get(key);
        LevelRange r;
        if (o instanceof Number n) {
            r = LevelRange.of(n.intValue());
        } else if (o instanceof List<?> l && l.size() == 2 && l.get(0) instanceof Number a && l.get(1) instanceof Number b) {
            r = new LevelRange(a.intValue(), b.intValue());
        } else if (s.isConfigurationSection(key)) {
            ConfigurationSection c = s.getConfigurationSection(key);
            r = new LevelRange(ctx.integer(c, "min", lo), ctx.integer(c, "max", lo));
        } else {
            ctx.error(s, key, "expected integer, [min, max] or {min, max}");
            return def;
        }
        if (r.min() < lo || r.max() > hi) {
            ctx.error(s, key, "range " + r + " outside [" + lo + ", " + hi + "]");
            return new LevelRange(Math.clamp(r.min(), lo, hi), Math.clamp(r.max(), lo, hi));
        }
        return r;
    }

    /** [min, max] of doubles, written as a 2-list; returns {min, max}. */
    static double[] doublePair(ContentContext ctx, ConfigurationSection s, String key, double[] def) {
        if (!s.contains(key)) return def;
        Object o = s.get(key);
        if (o instanceof List<?> l && l.size() == 2 && l.get(0) instanceof Number a && l.get(1) instanceof Number b) {
            double x = a.doubleValue(), y = b.doubleValue();
            if (x > y) {
                ctx.error(s, key, "min greater than max");
                return def;
            }
            return new double[]{x, y};
        }
        ctx.error(s, key, "expected [min, max]");
        return def;
    }

    static double num(ContentContext ctx, ConfigurationSection s, String key, double def, double lo, double hi) {
        double v = ctx.number(s, key, def);
        if (v < lo || v > hi || !Double.isFinite(v)) {
            ctx.error(s, key, "value " + v + " out of range [" + lo + ", " + hi + "]");
            return Math.clamp(Double.isFinite(v) ? v : def, lo, hi);
        }
        return v;
    }

    /** Seconds in YAML → ticks. */
    static int ticks(ContentContext ctx, ConfigurationSection s, String key, double defSeconds, double loSeconds, double hiSeconds) {
        return (int) Math.round(num(ctx, s, key, defSeconds, loSeconds, hiSeconds) * 20.0);
    }

    static Element element(ContentContext ctx, ConfigurationSection s, String key, Element def) {
        String raw = s.getString(key);
        if (raw == null) return def;
        try {
            return Element.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            ctx.error(s, key, "unknown element '" + raw + "' (physical, fire, frost, lightning, void, holy)");
            return def;
        }
    }

    static Element elementName(ContentContext ctx, ConfigurationSection s, String key, String raw) {
        try {
            return Element.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            ctx.error(s, key, "unknown element '" + raw + "'");
            return null;
        }
    }

    /** {@code key: id} or {@code key: {id, seconds, stacks, chance}}. */
    static EffectSpec effect(ContentContext ctx, ConfigurationSection s, String key) {
        if (!s.contains(key)) return null;
        if (s.isString(key)) return new EffectSpec(s.getString(key).trim(), 0, 1, 1.0);
        ConfigurationSection c = ctx.section(s, key);
        if (c == null) return null;
        String id = ctx.requireString(c, "id");
        int ticks = ticks(ctx, c, "seconds", 0, 0, 600);
        int stacks = (int) num(ctx, c, "stacks", 1, 1, 100);
        double chance = num(ctx, c, "chance", 1, 0, 1);
        return id.isEmpty() ? null : new EffectSpec(id, ticks, stacks, chance);
    }

    /** Particle without extra data: {@code key: flame} or {@code {particle, count, spread, speed}}. */
    static ParticleSpec particle(ContentContext ctx, ConfigurationSection s, String key, int defCount) {
        if (!s.contains(key)) return null;
        String name;
        int count = defCount;
        double spread = 0.4, speed = 0.02;
        if (s.isString(key)) {
            name = s.getString(key);
        } else {
            ConfigurationSection c = ctx.section(s, key);
            if (c == null) return null;
            name = ctx.requireString(c, "particle");
            count = (int) num(ctx, c, "count", defCount, 1, 200);
            spread = num(ctx, c, "spread", spread, 0, 8);
            speed = num(ctx, c, "speed", speed, 0, 2);
        }
        Particle p = particleType(ctx, s, key, name);
        return p == null ? null : new ParticleSpec(p, count, spread, speed);
    }

    static Particle particleType(ContentContext ctx, ConfigurationSection s, String key, String name) {
        if (name == null || name.isBlank()) return null;
        try {
            Particle p = Particle.valueOf(name.trim().toUpperCase(Locale.ROOT).replace("MINECRAFT:", ""));
            if (p.getDataType() != Void.class) {
                ctx.error(s, key, "particle '" + name + "' needs extra data; use a data-less particle");
                return null;
            }
            return p;
        } catch (IllegalArgumentException e) {
            ctx.error(s, key, "unknown particle '" + name + "'");
            return null;
        }
    }

    /** {@code key: entity.zombie.ambient} or {@code {sound, volume, pitch}}. */
    static SoundSpec sound(ContentContext ctx, ConfigurationSection s, String key) {
        if (!s.contains(key)) return null;
        String raw;
        float volume = 1f, pitch = 1f;
        if (s.isString(key)) {
            raw = s.getString(key);
        } else {
            ConfigurationSection c = ctx.section(s, key);
            if (c == null) return null;
            raw = ctx.requireString(c, "sound");
            volume = (float) num(ctx, c, "volume", 1, 0.05, 4);
            pitch = (float) num(ctx, c, "pitch", 1, 0.5, 2);
        }
        try {
            return new SoundSpec(Key.key(raw.trim().toLowerCase(Locale.ROOT)), volume, pitch);
        } catch (InvalidKeyException e) {
            ctx.error(s, key, "invalid sound key '" + raw + "'");
            return null;
        }
    }

    static String lowerId(String raw) {
        return raw == null ? null : raw.trim().toLowerCase(Locale.ROOT);
    }
}
