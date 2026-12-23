package gg.resona.clazz.skill;

/** Visual and audio building blocks shared by skill actions and deliveries. */
public final class Fx {
    private Fx() {
    }

    /**
     * Particle shapes drawn by the fx renderer. The outline shapes (RING, ARC, LINE) render as layered
     * bands with a ground projection so the judged area reads at a glance; the filled shapes are:
     * {@code SECTOR} a filled ground fan (cone areas), {@code SLASH} an animated sweeping weapon band,
     * {@code WAVE} an expanding ground ring, {@code PILLAR} a vertical column of stacked rings.
     * {@code LINK}: a line from the caster's right hand (feet plus {@code y}, 0.35 to the right) to the
     * primary target's centre.
     */
    public enum Shape { POINT, BURST, RING, ARC, LINE, SPIRAL, SPHERE, LINK, SECTOR, SLASH, WAVE, PILLAR }

    /** Where an effect is drawn relative to the action context. */
    public enum At { ORIGIN, CASTER, PRIMARY }

    /**
     * A particle spec. {@code particle} is the Bukkit {@code Particle} constant name (upper case);
     * {@code color} is a palette name for DUST-like particles (null otherwise).
     *
     * @param count  particles per point (BURST: total)
     * @param points sample points for shaped effects
     * @param spread random offset per axis
     * @param speed  particle extra/speed
     * @param y      vertical offset from the anchor
     * @param offset distance the shape is moved along the aim (horizontal) before drawing, like an area's {@code offset}
     *               (e.g. a bolt on the whip tip 6 blocks ahead). {@code TRAIL} particles stay where they spawn for
     *               {@code speed} seconds (default 0.7 s): they are lit at full brightness, unlike {@code DUST}, so they
     *               read at night
     */
    public record Particle(String particle, String color, float size, Shape shape, At at, double radius, double angle,
                           double length, double height, double turns, int points, int count, double spread,
                           double speed, double y, double offset) {
        public Particle(String particle, String color, float size, Shape shape, At at, double radius, double angle,
                        double length, double height, double turns, int points, int count, double spread,
                        double speed, double y) {
            this(particle, color, size, shape, at, radius, angle, length, height, turns, points, count, spread, speed, y, 0);
        }
    }

    /** A sound at the anchor. {@code key} is a namespaced sound event id. */
    public record Sound(String key, float volume, float pitch, At at) {
    }

    /**
     * An item display rendered for a projectile or zone (art: {@code resona:<model>}).
     * {@code material} is the carrier item shown if the resource pack is missing.
     */
    public record Display(String model, String material, float scale, double height, boolean spin) {
    }

    /**
     * A drawn effect: one display whose picture changes every {@code hold} ticks ({@code fx/slash/<name>_<frame>}, drawn by
     * tools/pack/art/slash_fx.py). The pictures are colourless; {@code look} colours them.
     *
     * @param frames   number of drawn frames, 0 = all the drawing has ({@link gg.resona.clazz.engine.Flipbook})
     * @param hold     ticks each frame stays
     * @param scale    1 = the art reaches one block (slashes) from the pivot
     * @param y        pivot height above the anchor
     * @param forward  pivot shift along the aim
     * @param pitch    degrees the plane dips ahead (added to {@code aim} times the caster's own pitch)
     * @param roll     degrees the right side dips; 180 plays the sweep right to left, 90 top to bottom
     * @param turn     degrees the sweep's centre turns towards its starting side, within the plane
     * @param aim      share of the caster's look pitch the plane follows
     * @param delay    ticks before the first frame
     * @param follow   the drawing moves along with the caster
     * @param billboard always faces the viewer (impacts)
     */
    public record Book(String name, int frames, int hold, float scale, double y, double forward, double pitch,
                       double roll, double turn, double aim, int delay, boolean follow, boolean billboard, At at, Look look) {

        /** A plain drawing in {@code color} at {@code scale}. */
        public static Book of(String name, String color, double scale) {
            return new Book(name, 0, 1, (float) scale, 0, 0, 0, 0, 0, 0, 0, false, false, At.CASTER, Look.of(color));
        }

        public String model(int frame) {
            return "fx/slash/" + name + "_" + frame;
        }

        public Book named(String other, double roll) {
            return new Book(other, frames, hold, scale, y, forward, pitch, roll, turn, aim, delay, follow, billboard, at, look);
        }

        public Book with(Look l) {
            return new Book(name, frames, hold, scale, y, forward, pitch, roll, turn, aim, delay, follow, billboard, at, l);
        }

        public Book sized(double k) {
            return new Book(name, frames, hold, (float) (scale * k), y, forward, pitch, roll, turn, aim, delay, follow, billboard, at, look);
        }

        public Book place(double y, double forward, double roll) {
            return new Book(name, frames, hold, scale, y, forward, pitch, roll, turn, aim, delay, follow, billboard, at, look);
        }

        public Book play(int hold, int delay, boolean follow, boolean billboard) {
            return new Book(name, frames, hold, scale, y, forward, pitch, roll, turn, aim, delay, follow, billboard, at, look);
        }
    }

    /**
     * Colour, proportions and motion of a {@link Book}.
     *
     * @param color  palette colour (or a tone of {@link gg.resona.clazz.engine.Tone})
     * @param wide   width multiplier (the caster's left-right)
     * @param tall   height multiplier
     * @param length blocks along the aim for drawings that run forward, 0 = {@code scale}
     * @param stay   ticks the drawing rests on its fullest frame (areas, shields); looping drawings keep running
     * @param grow   size reached at the end, as a multiple of {@code scale}
     * @param spin   degrees turned over its life
     * @param travel blocks flown along the aim over its life
     * @param rise   blocks climbed over its life
     * @param side   blocks to the caster's right
     * @param link   runs from the caster's hand to the target
     * @param ahead  blocks the pivot moves along the aim ({@code forward} of a drawing that faces the viewer brings it
     *               towards the viewer instead)
     */
    public record Look(String color, double wide, double tall, double length, int stay, double grow, double spin,
                       double travel, double rise, double side, boolean link, double ahead) {

        public Look(String color, double wide, double tall, double length, int stay, double grow, double spin,
                    double travel, double rise, double side, boolean link) {
            this(color, wide, tall, length, stay, grow, spin, travel, rise, side, link, 0);
        }

        public static Look of(String color) {
            return new Look(color, 1, 1, 0, 0, 1, 0, 0, 0, 0, false);
        }

        public Look color(String c) {
            return new Look(c, wide, tall, length, stay, grow, spin, travel, rise, side, link, ahead);
        }

        public Look size(double wide, double tall, double length) {
            return new Look(color, wide, tall, length, stay, grow, spin, travel, rise, side, link, ahead);
        }

        public Look stay(int ticks) {
            return new Look(color, wide, tall, length, ticks, grow, spin, travel, rise, side, link, ahead);
        }

        /** Moves the pivot {@code blocks} along the aim. */
        public Look ahead(double blocks) {
            return new Look(color, wide, tall, length, stay, grow, spin, travel, rise, side, link, blocks);
        }

        public Look move(double grow, double spin, double travel, double rise) {
            return new Look(color, wide, tall, length, stay, grow, spin, travel, rise, side, link, ahead);
        }

        public boolean moves() {
            return grow != 1 || spin != 0 || travel != 0 || rise != 0;
        }
    }

    /** Burst drawn on every entity an action affects; {@code flash} replaces the automatic one. */
    public record Hit(String particle, String color, int count, Book flash) {
        public Hit(String particle, String color, int count) {
            this(particle, color, count, null);
        }
    }
}
