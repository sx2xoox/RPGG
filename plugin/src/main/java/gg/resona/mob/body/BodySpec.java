package gg.resona.mob.body;

import java.util.List;

/**
 * The original body of a mob ({@code body:} section of {@code content/mobs/*.yml}, docs/modules/mob_bodies.md §4):
 * item-display parts riding the content mob. With {@code hideBase} the vanilla body is invisible and the parts are the
 * whole body (rig R); without it the parts are accessories on the vanilla body (P). The parts never touch AI, hitbox
 * or abilities.
 *
 * @param hideBase     make the base entity invisible (only when the main part's model is in the pack)
 * @param shadow       shadow radius drawn by the main part, blocks at base scale 1 (invisible bodies cast none)
 * @param plateLift    extra nameplate height, blocks at base scale 1 (tall horns, crowns)
 * @param pitch        parts follow the base pitch too (flyers)
 * @param squash       stretch on take-off and squash on landing (slimes)
 * @param bob          float amplitude, blocks (hovering bodies)
 * @param hurt         hurt feedback of the parts
 * @param death        death animation of the parts
 * @param vanillaHorns goats keep their own horns (false: horns removed, the parts carry new ones)
 * @param frogVariant  fixed frog variant ({@code cold}, {@code temperate}, {@code warm}) or null
 * @param parts        parts; the first is the main part (its model decides whether the rig is used at all)
 * @param ambient      particles drawn around the body while it is near players ({@link Fx#every()} ticks apart), or null
 * @param attackFx     particle burst when an attack frame starts (weapon resonance), or null
 * @param castFx       particle burst when an ability's telegraph starts (cast frame), or null: {@code attackFx}
 */
public record BodySpec(boolean hideBase, double shadow, double plateLift, boolean pitch, boolean squash, double bob,
                       Hurt hurt, Death death, boolean vanillaHorns, String frogVariant, List<Part> parts,
                       Fx ambient, Fx attackFx, Fx castFx) {

    public BodySpec {
        parts = List.copyOf(parts);
    }

    public BodySpec(boolean hideBase, double shadow, double plateLift, boolean pitch, boolean squash, double bob,
                    Hurt hurt, Death death, boolean vanillaHorns, String frogVariant, List<Part> parts) {
        this(hideBase, shadow, plateLift, pitch, squash, bob, hurt, death, vanillaHorns, frogVariant, parts, null, null,
                null);
    }

    /**
     * A particle effect anchored in body space (blocks at base scale 1, like a part's {@code at}).
     *
     * @param particle data-less particle, count, spread (cloud) and speed
     * @param x        right of the body
     * @param y        height above the ground
     * @param z        forward
     * @param ring     radius of a horizontal ring the particles start on and fly outward from at {@code speed}
     *                 (a resonance wave); 0 = a cloud of {@code spread}
     * @param every    ambient cadence, ticks (bursts ignore it)
     */
    public record Fx(gg.resona.mob.model.ParticleSpec particle, double x, double y, double z, double ring, int every) {
    }

    /** Hurt feedback: TINT turns the parts red for a few ticks (item tint, like the vanilla hurt overlay). */
    public enum Hurt { TINT, NONE }

    /** TOPPLE tips the parts over sideways, FADE shrinks them away, NONE leaves them until the body is removed. */
    public enum Death { TOPPLE, FADE, NONE }

    /**
     * One display part.
     *
     * @param model  item model id below {@code resona:} (rest pose)
     * @param x      offset to the body's right, blocks at base scale 1
     * @param y      height of the model centre above the ground, blocks at base scale 1
     * @param z      offset forward, blocks at base scale 1
     * @param scale  model scale (16 model units = 1 block at scale 1)
     * @param walk   frames shown in turn every 4 ticks while the body moves (empty: rest model only)
     * @param attack frame shown while the mob attacks or casts (null: no attack frame)
     * @param spin   constant spin around the part's own vertical axis, degrees per second
     * @param neck   head pivot (body space, blocks at base scale 1) the part turns around with the base's head yaw and
     *               pitch (horns, crowns on a visible head), or null: the part follows the body only
     * @param glow   display brightness override 0-15 (block and sky light: glowing rings, windows stay lit at night),
     *               or -1: lit by the world
     * @param pulse  scale breathing amplitude (0.1 = +-10 % over {@link BodyMath#PULSE_TICKS} ticks) about the part
     *               centre, 0 = none
     */
    public record Part(String model, double x, double y, double z, double scale, List<String> walk, String attack,
                       double spin, Pivot neck, int glow, double pulse) {
        public Part {
            walk = List.copyOf(walk);
        }

        public Part(String model, double x, double y, double z, double scale, List<String> walk, String attack,
                    double spin, Pivot neck) {
            this(model, x, y, z, scale, walk, attack, spin, neck, -1, 0);
        }

        public Part(String model, double x, double y, double z, double scale, List<String> walk, String attack,
                    double spin) {
            this(model, x, y, z, scale, walk, attack, spin, null);
        }

        /** Every model id this part can show. */
        public List<String> models() {
            java.util.List<String> out = new java.util.ArrayList<>();
            out.add(model);
            for (String w : walk) if (!out.contains(w)) out.add(w);
            if (attack != null && !out.contains(attack)) out.add(attack);
            return out;
        }
    }

    /**
     * Frames that replace a part's own while a boss is in a phase ({@code boss.phases[].frames}, one entry per body part
     * in order, {@code ~} keeps the part as it is). Any field may be null (or {@code walk} empty) to keep the part's own.
     *
     * @param model  rest pose
     * @param walk   walk cycle
     * @param attack attack frame
     * @param cast   frame held during an ability's telegraph (cast windup); null falls back to the attack frame
     */
    public record Frames(String model, List<String> walk, String attack, String cast) {
        public Frames {
            walk = walk == null ? List.of() : List.copyOf(walk);
        }

        /** {@code over} on top of this: its non-null fields win. */
        public Frames merge(Frames over) {
            if (over == null) return this;
            return new Frames(over.model != null ? over.model : model, !over.walk.isEmpty() ? over.walk : walk,
                    over.attack != null ? over.attack : attack, over.cast != null ? over.cast : cast);
        }

        public List<String> models() {
            java.util.List<String> out = new java.util.ArrayList<>();
            if (model != null) out.add(model);
            for (String w : walk) if (!out.contains(w)) out.add(w);
            if (attack != null && !out.contains(attack)) out.add(attack);
            if (cast != null && !out.contains(cast)) out.add(cast);
            return out;
        }
    }

    /** A point in body space: right, height above the ground, forward (blocks at base scale 1). */
    public record Pivot(double x, double y, double z) {
    }

    /** Every model id the body references. */
    public List<String> models() {
        java.util.List<String> out = new java.util.ArrayList<>();
        for (Part p : parts) for (String m : p.models()) if (!out.contains(m)) out.add(m);
        return out;
    }
}
