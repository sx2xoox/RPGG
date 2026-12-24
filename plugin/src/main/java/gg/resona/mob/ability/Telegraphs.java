package gg.resona.mob.ability;

import gg.resona.combat.Element;
import gg.resona.core.text.Palette;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;

/**
 * Particle telegraphs: the fallback of {@link Omens} (which draws every mark while its budget lasts), and small loose
 * effects. Every ability that hits an area shows exactly where it lands before it lands: an outline
 * at full size plus a fill that grows with the cast progress, in the ability's element color (physical uses the
 * warning red so it reads as danger on any terrain). Particles go only to players within 48 blocks.
 */
public final class Telegraphs {
    private Telegraphs() {
    }

    private static final int RECEIVE = 48;

    public static Color color(Element e) {
        TextColor c = switch (e == null ? Element.PHYSICAL : e) {
            case PHYSICAL -> Palette.ERROR;
            case FIRE -> Palette.FIRE;
            case FROST -> Palette.FROST;
            case LIGHTNING -> Palette.LIGHTNING;
            case VOID -> Palette.VOID;
            case HOLY -> Palette.HOLY;
        };
        return Color.fromRGB(c.value());
    }

    private static void dust(World w, double x, double y, double z, Color c, float size) {
        Particle.DUST.builder().location(w, x, y, z).count(1).offset(0, 0, 0).color(c, size).receivers(RECEIVE).spawn();
    }

    /**
     * Circle telegraph: full outline plus an inner ring at {@code progress} of the radius.
     *
     * @param progress 0..1 cast progress
     */
    public static void circle(Location center, double radius, double progress, Element e) {
        World w = center.getWorld();
        if (w == null || radius <= 0) return;
        Color c = color(e);
        double y = center.getY() + 0.15;
        int points = (int) Math.clamp(Math.round(radius * 7), 10, 96);
        for (int i = 0; i < points; i++) {
            double a = Math.PI * 2 * i / points;
            dust(w, center.getX() + Math.cos(a) * radius, y, center.getZ() + Math.sin(a) * radius, c, 1.1f);
        }
        double inner = radius * Math.clamp(progress, 0, 1);
        if (inner > 0.3) {
            int ip = (int) Math.clamp(Math.round(inner * 5), 6, 64);
            for (int i = 0; i < ip; i++) {
                double a = Math.PI * 2 * i / ip + progress;
                dust(w, center.getX() + Math.cos(a) * inner, y, center.getZ() + Math.sin(a) * inner, c, 0.8f);
            }
        }
    }

    /**
     * Line telegraph from {@code from} along the horizontal direction (dx, dz) — charge lanes and beams. Two edge
     * rails at ± half-width and a center fill that grows with the cast progress.
     */
    public static void lane(Location from, double dx, double dy, double dz, double length, double halfWidth,
                            double progress, Element e) {
        World w = from.getWorld();
        if (w == null || length <= 0) return;
        double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (len < 1e-6) return;
        dx /= len;
        dy /= len;
        dz /= len;
        // Perpendicular in the horizontal plane.
        double px = -dz, pz = dx;
        double ph = Math.sqrt(px * px + pz * pz);
        if (ph < 1e-6) {
            px = 1;
            pz = 0;
        } else {
            px /= ph;
            pz /= ph;
        }
        Color c = color(e);
        double y0 = from.getY() + 0.15;
        int steps = (int) Math.clamp(Math.round(length * 2), 4, 96);
        double fill = length * Math.clamp(progress, 0, 1);
        for (int i = 0; i <= steps; i++) {
            double t = length * i / steps;
            double x = from.getX() + dx * t, y = y0 + dy * t, z = from.getZ() + dz * t;
            dust(w, x + px * halfWidth, y, z + pz * halfWidth, c, 0.9f);
            dust(w, x - px * halfWidth, y, z - pz * halfWidth, c, 0.9f);
            if (t <= fill) dust(w, x, y, z, c, 0.7f);
        }
    }

    /** Short charging flourish around a caster (volleys, summons, heals, enrage). */
    public static void charge(Location at, double height, double progress, Element e) {
        World w = at.getWorld();
        if (w == null) return;
        Color c = color(e);
        double r = 0.9 - 0.5 * Math.clamp(progress, 0, 1);
        double base = progress * Math.PI * 4;
        for (int i = 0; i < 3; i++) {
            double a = base + i * (Math.PI * 2 / 3);
            dust(w, at.getX() + Math.cos(a) * r, at.getY() + height * (0.3 + 0.6 * progress), at.getZ() + Math.sin(a) * r, c, 1.0f);
        }
    }

    /** Burst on impact. */
    public static void burst(Location at, double radius, Element e) {
        World w = at.getWorld();
        if (w == null) return;
        Color c = color(e);
        int points = (int) Math.clamp(Math.round(radius * 10), 12, 120);
        for (int i = 0; i < points; i++) {
            double a = Math.PI * 2 * i / points;
            double r = radius * (0.35 + 0.65 * ((i * 37) % 11) / 10.0);
            dust(w, at.getX() + Math.cos(a) * r, at.getY() + 0.2, at.getZ() + Math.sin(a) * r, c, 1.4f);
        }
        Particle.EXPLOSION.builder().location(at).count(Math.max(1, (int) (radius / 2))).offset(radius * 0.3, 0.1, radius * 0.3)
                .receivers(RECEIVE).spawn();
    }

    /** The blow lands: drawn over the whole struck area, or a particle burst when that is not possible. */
    public static void impact(Location at, double inner, double radius, Element e) {
        if (Omens.hit(at, radius, inner, e)) return;
        if (inner > 0) ringBurst(at, inner, radius, e);
        else burst(at, radius, e);
    }

    /** Vanilla particle at a point (zones, auras, teleports). */
    public static void puff(Particle p, Location at, int count, double spread, double speed) {
        if (at.getWorld() == null) return;
        if (p.getDataType() != Void.class) return;
        p.builder().location(at).count(count).offset(spread, spread, spread).speed(speed).receivers(RECEIVE).spawn();
    }

    /** Ground fill used by persistent zones (sparse random points inside the disc). */
    public static void zone(Location center, double radius, Element e, java.util.random.RandomGenerator rng) {
        World w = center.getWorld();
        if (w == null) return;
        Color c = color(e);
        int n = (int) Math.clamp(Math.round(radius * radius * 1.2), 6, 60);
        for (int i = 0; i < n; i++) {
            double a = rng.nextDouble() * Math.PI * 2;
            double r = Math.sqrt(rng.nextDouble()) * radius;
            dust(w, center.getX() + Math.cos(a) * r, center.getY() + 0.1, center.getZ() + Math.sin(a) * r, c, 1.2f);
        }
        circle(center, radius, 0, e);
    }

    /** Safe inner ring of a ring pulse: a bright white dotted circle players step into (the inside is not hit). */
    public static void safeRing(Location center, double radius) {
        World w = center.getWorld();
        if (w == null || radius <= 0) return;
        Color c = Color.fromRGB(0xF4EFE2);
        double y = center.getY() + 0.2;
        int points = (int) Math.clamp(Math.round(radius * 5), 8, 64);
        for (int i = 0; i < points; i += 1) {
            if (i % 3 == 2) continue;
            double a = Math.PI * 2 * i / points;
            dust(w, center.getX() + Math.cos(a) * radius, y, center.getZ() + Math.sin(a) * radius, c, 1.3f);
        }
    }

    /** Impact of a ring pulse: the burst only between the safe ring and the outer radius. */
    public static void ringBurst(Location at, double inner, double radius, Element e) {
        World w = at.getWorld();
        if (w == null) return;
        Color c = color(e);
        int points = (int) Math.clamp(Math.round(radius * 10), 12, 140);
        for (int i = 0; i < points; i++) {
            double a = Math.PI * 2 * i / points;
            double r = inner + (radius - inner) * (0.15 + 0.85 * ((i * 37) % 11) / 10.0);
            dust(w, at.getX() + Math.cos(a) * r, at.getY() + 0.2, at.getZ() + Math.sin(a) * r, c, 1.4f);
        }
    }

    /**
     * Turning direction of a sweeping beam: a short arc of dots from the aim line toward the side it will turn,
     * so players know which way to run.
     */
    public static void sweepArrow(Location base, double dx, double dz, double degreesPerSecond, double radius, Element e) {
        World w = base.getWorld();
        if (w == null || radius <= 0) return;
        Color c = color(e);
        double start = Math.atan2(dz, dx);
        double sign = Math.signum(degreesPerSecond);
        double y = base.getY() - 0.7;
        for (int i = 1; i <= 8; i++) {
            double a = start + sign * Math.toRadians(5.0 * i);
            dust(w, base.getX() + Math.cos(a) * radius, y, base.getZ() + Math.sin(a) * radius, c, 0.6f + 0.1f * i);
        }
    }
}
