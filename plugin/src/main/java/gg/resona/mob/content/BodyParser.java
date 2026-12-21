package gg.resona.mob.content;

import gg.resona.core.content.ContentContext;
import gg.resona.mob.body.BodySpec;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.EntityType;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Parses the {@code body:} section of a mob (docs/modules/mob_bodies.md §4.1). */
public final class BodyParser {

    private static final String MODEL = "[a-z0-9_./-]+";
    private static final List<String> FROGS = List.of("cold", "temperate", "warm");

    private BodyParser() {
    }

    /** Null when the mob has no {@code body:} section. */
    public static BodySpec parse(ContentContext ctx, ConfigurationSection s, EntityType type) {
        if (!s.contains("body")) return null;
        ConfigurationSection b = ctx.section(s, "body");
        if (b == null) return null;
        boolean hide = ctx.bool(b, "hide_base", true);
        double shadow = Fields.num(ctx, b, "shadow", hide ? 0.5 : 0, 0, 8);
        double lift = Fields.num(ctx, b, "plate_lift", 0, 0, 8);
        boolean pitch = ctx.bool(b, "pitch", false);
        boolean squash = ctx.bool(b, "squash", false);
        double bob = Fields.num(ctx, b, "bob", 0, 0, 1);
        BodySpec.Hurt hurt = ctx.enumValue(b, "hurt", BodySpec.Hurt.class, BodySpec.Hurt.TINT);
        BodySpec.Death death = ctx.enumValue(b, "death", BodySpec.Death.class, hide ? BodySpec.Death.TOPPLE : BodySpec.Death.NONE);
        boolean horns = ctx.bool(b, "vanilla_horns", true);
        if (b.contains("vanilla_horns") && type != null && type != EntityType.GOAT) {
            ctx.warn(b, "vanilla_horns", "only goats have horns");
        }
        String frog = Fields.lowerId(b.getString("frog_variant"));
        if (frog != null) {
            if (type != null && type != EntityType.FROG) {
                ctx.warn(b, "frog_variant", "only frogs have a frog variant");
                frog = null;
            } else if (!FROGS.contains(frog)) {
                ctx.error(b, "frog_variant", "unknown frog variant '" + frog + "' (cold, temperate, warm)");
                frog = null;
            }
        }
        List<BodySpec.Part> parts = new ArrayList<>();
        for (ConfigurationSection p : ctx.sectionList(b, "parts")) {
            BodySpec.Part part = part(ctx, p);
            if (part != null) parts.add(part);
        }
        // part-less bodies: goats without horns, or a visible body that only lifts its nameplate (tall 3D head)
        if (parts.isEmpty() && (hide || (horns && lift <= 0))) {
            ctx.error(b, "parts", "a body needs at least one part");
            return null;
        }
        if (parts.size() > 6) ctx.warn(b, "parts", parts.size() + " parts; the budget is 1-2 (normal), 3 (elite), 5 (boss)");
        BodySpec.Fx ambient = fx(ctx, b, "ambient", true);
        BodySpec.Fx attackFx = null, castFx = null;
        ConfigurationSection fx = b.contains("fx") ? ctx.section(b, "fx") : null;
        if (fx != null) {
            for (String k : fx.getKeys(false)) {
                if (!k.equals("attack") && !k.equals("cast")) ctx.error(fx, k, "unknown fx '" + k + "' (attack, cast)");
            }
            attackFx = fx(ctx, fx, "attack", false);
            castFx = fx(ctx, fx, "cast", false);
        }
        return new BodySpec(hide, shadow, lift, pitch, squash, bob, hurt, death, horns, frog, parts, ambient, attackFx,
                castFx);
    }

    /**
     * {@code {particle, count, spread, speed, at: [right, height, forward], ring, every}}: a body-anchored particle
     * effect (data-less particles only, like {@code aura}). {@code every} (ticks, ambient only) is at least 5.
     */
    private static BodySpec.Fx fx(ContentContext ctx, ConfigurationSection s, String key, boolean ambient) {
        if (!s.contains(key)) return null;
        ConfigurationSection c = ctx.section(s, key);
        if (c == null) return null;
        double[] at = {0, 1, 0};
        if (c.contains("at")) {
            List<?> raw = c.getList("at");
            if (raw == null || raw.size() != 3 || !raw.stream().allMatch(o -> o instanceof Number)) {
                ctx.error(c, "at", "expected [right, height, forward] in blocks");
            } else {
                for (int i = 0; i < 3; i++) at[i] = ((Number) raw.get(i)).doubleValue();
                if (Math.abs(at[0]) > 8 || at[1] < -2 || at[1] > 16 || Math.abs(at[2]) > 8) {
                    ctx.error(c, "at", "offset out of range (|right|, |forward| <= 8, height -2..16)");
                }
            }
        }
        double ring = Fields.num(ctx, c, "ring", 0, 0, 8);
        int every = (int) Fields.num(ctx, c, "every", 10, 5, 200);
        if (!ambient && c.contains("every")) ctx.warn(c, "every", "only ambient particles repeat");
        gg.resona.mob.model.ParticleSpec p = Fields.particle(ctx, s, key, ambient ? 2 : 12);
        if (p == null) return null;
        return new BodySpec.Fx(p, at[0], at[1], at[2], ring, every);
    }

    private static BodySpec.Part part(ContentContext ctx, ConfigurationSection p) {
        String model = Fields.lowerId(p.getString("model"));
        if (model == null || !model.matches(MODEL)) {
            ctx.error(p, "model", "part needs a model id ([a-z0-9_./-])");
            return null;
        }
        double[] at = {0, 0.5, 0};
        if (p.contains("at")) {
            List<?> raw = p.getList("at");
            if (raw == null || raw.size() != 3 || !raw.stream().allMatch(o -> o instanceof Number)) {
                ctx.error(p, "at", "expected [right, height, forward] in blocks");
            } else {
                for (int i = 0; i < 3; i++) at[i] = ((Number) raw.get(i)).doubleValue();
                if (Math.abs(at[0]) > 8 || at[1] < -2 || at[1] > 16 || Math.abs(at[2]) > 8) {
                    ctx.error(p, "at", "offset out of range (|right|, |forward| <= 8, height -2..16)");
                }
            }
        }
        double scale = Fields.num(ctx, p, "scale", 1, 0.05, 16);
        List<String> walk = new ArrayList<>();
        for (String w : ctx.strings(p, "walk")) {
            String id = w.trim().toLowerCase(Locale.ROOT);
            if (!id.matches(MODEL)) ctx.error(p, "walk", "invalid model id '" + w + "'");
            else walk.add(id);
        }
        String attack = Fields.lowerId(p.getString("attack"));
        if (attack != null && !attack.matches(MODEL)) {
            ctx.error(p, "attack", "invalid model id '" + attack + "'");
            attack = null;
        }
        double spin = Fields.num(ctx, p, "spin", 0, -720, 720);
        BodySpec.Pivot neck = null;
        if (p.contains("neck")) {
            List<?> raw = p.getList("neck");
            if (raw == null || raw.size() != 3 || !raw.stream().allMatch(o -> o instanceof Number)) {
                ctx.error(p, "neck", "expected the head pivot [right, height, forward] in blocks");
            } else {
                neck = new BodySpec.Pivot(((Number) raw.get(0)).doubleValue(), ((Number) raw.get(1)).doubleValue(),
                        ((Number) raw.get(2)).doubleValue());
                if (Math.abs(neck.x()) > 8 || neck.y() < -2 || neck.y() > 16 || Math.abs(neck.z()) > 8) {
                    ctx.error(p, "neck", "pivot out of range (|right|, |forward| <= 8, height -2..16)");
                    neck = null;
                }
            }
        }
        int glow = p.contains("glow") ? (int) Fields.num(ctx, p, "glow", 15, 0, 15) : -1;
        double pulse = Fields.num(ctx, p, "pulse", 0, 0, 0.5);
        return new BodySpec.Part(model, at[0], at[1], at[2], scale, walk, attack, spin, neck, glow, pulse);
    }
}
