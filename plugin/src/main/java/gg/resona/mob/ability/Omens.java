package gg.resona.mob.ability;

import gg.resona.clazz.engine.Flipbook;
import gg.resona.clazz.engine.PackModels;
import gg.resona.combat.Element;
import gg.resona.core.util.ItemBuilder;
import gg.resona.core.util.Keys;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.CustomModelData;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Drawn warning marks of monster attacks (art: tools/pack/art/omen_fx.py). The rim of a mark is exactly where the blow
 * lands; a flood fills it during the wind-up and touches the rim at the moment of the hit. Marks lie on the ground's own
 * slope and carry a low curtain of light on their rim, so the border reads from eye level and across steps. The client
 * animates the flood by itself: a mark costs a handful of entities and next to no packets. Main thread.
 */
public final class Omens {

    /** Displays alive at once; past this the caller falls back to particles. */
    static final int MAX_DISPLAYS = 420;
    /** Marks nobody can see are not drawn. */
    private static final double SEEN = 56;
    /** Ticks before the hit at which the curtain shoots up. */
    private static final int ALARM = 6;
    private static final int HIT_FRAMES = 5, HIT_HOLD = 2;

    private static final List<Mark> marks = new ArrayList<>();
    private static final Map<String, ItemStack> stacks = new HashMap<>();
    private static int displays;

    private Omens() {
    }

    // ------------------------------------------------------------------ colours and pictures

    /** Body and highlight. Unaligned blows are blood red: no ground, player skill or element looks like that. */
    static Color[] tone(Element e) {
        int[] c = switch (e == null ? Element.PHYSICAL : e) {
            case PHYSICAL -> new int[]{0xE02A2E, 0xFFE6BE};
            case FIRE -> new int[]{0xFF5A1C, 0xFFEBA0};
            case FROST -> new int[]{0x2F9BF0, 0xEAFBFF};
            case LIGHTNING -> new int[]{0xF2B50C, 0xFFFFE2};
            case VOID -> new int[]{0x8A3CF2, 0xF0DCFF};
            case HOLY -> new int[]{0xE9A02C, 0xFFFBE6};
        };
        return new Color[]{Color.fromRGB(c[0]), Color.fromRGB(c[1])};
    }

    /** Colour of ground that is safe, whatever the attack is made of. */
    private static final Color[] SAFE = {Color.fromRGB(0xE8E2D2), Color.fromRGB(0xFFFFFF)};

    private static ItemStack stack(String picture, Color[] tone) {
        return stacks.computeIfAbsent(picture + tone[0].asRGB(), k -> {
            ItemStack s = ItemBuilder.of(Material.GLASS_PANE).model("fx/slash/" + picture).hideTooltip().build();
            s.setData(DataComponentTypes.CUSTOM_MODEL_DATA, CustomModelData.customModelData().addColors(List.of(tone[0], tone[1])).build());
            return s;
        });
    }

    private static boolean drawable(Location at) {
        if (at.getWorld() == null || displays >= MAX_DISPLAYS || !PackModels.has("fx/slash/omen_area_0")) return false;
        for (Player p : at.getWorld().getPlayers()) if (p.getLocation().distanceSquared(at) < SEEN * SEEN) return true;
        return false;
    }

    // ------------------------------------------------------------------ ground

    /** Resting pose of a flat mark: raised height of its centre and slope along x and z. */
    record Plane(double y, double gx, double gz) {

        static final double MAX_SLOPE = 0.36, MAX_LIFT = 0.45, GAP = 0.06;

        /** Least-squares plane through ground heights ({@code NaN} = nothing near), lifted so bumps stay below it. */
        static Plane fit(double[] x, double[] z, double[] h, double fallback) {
            int n = 0;
            double sx = 0, sz = 0, sh = 0;
            for (int i = 0; i < h.length; i++) {
                if (Double.isNaN(h[i])) continue;
                n++;
                sx += x[i];
                sz += z[i];
                sh += h[i];
            }
            if (n < 3) return new Plane(fallback + GAP, 0, 0);
            sx /= n;
            sz /= n;
            sh /= n;
            double xx = 0, zz = 0, xz = 0, xh = 0, zh = 0;
            for (int i = 0; i < h.length; i++) {
                if (Double.isNaN(h[i])) continue;
                double a = x[i] - sx, b = z[i] - sz, c = h[i] - sh;
                xx += a * a;
                zz += b * b;
                xz += a * b;
                xh += a * c;
                zh += b * c;
            }
            double det = xx * zz - xz * xz, gx = 0, gz = 0;
            if (det > 1e-6) {
                gx = (xh * zz - zh * xz) / det;
                gz = (zh * xx - xh * xz) / det;
            }
            double g = Math.hypot(gx, gz);
            if (g > MAX_SLOPE) {
                gx *= MAX_SLOPE / g;
                gz *= MAX_SLOPE / g;
            }
            double base = sh - gx * sx - gz * sz, over = 0;
            for (int i = 0; i < h.length; i++) {
                if (!Double.isNaN(h[i])) over = Math.max(over, h[i] - (base + gx * x[i] + gz * z[i]));
            }
            return new Plane(base + Math.min(over, MAX_LIFT) + GAP, gx, gz);
        }
    }

    /** Top of the floor at a column, looked for a little above and below {@code y}; NaN when there is none. */
    private static double floor(World w, double x, double y, double z) {
        int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
        if (!w.isChunkLoaded(bx >> 4, bz >> 4)) return Double.NaN;
        int from = (int) Math.floor(y + 2.2);
        boolean open = w.getBlockAt(bx, from + 1, bz).isPassable();
        for (int by = from; by >= from - 6; by--) {
            var b = w.getBlockAt(bx, by, bz);
            boolean pass = b.isPassable();
            if (!pass && open) return b.getBoundingBox().getMaxY();
            open = pass;
        }
        return Double.NaN;
    }

    private static Plane under(Location c, double radius) {
        double[] x = new double[13], z = new double[13], h = new double[13];
        for (int i = 0; i < 13; i++) {
            double r = i == 0 ? 0 : i < 5 ? radius * 0.45 : radius * 0.88, a = i * Math.PI / (i < 5 ? 2 : 4);
            x[i] = Math.cos(a) * r;
            z[i] = Math.sin(a) * r;
            h[i] = floor(c.getWorld(), c.getX() + x[i], c.getY(), c.getZ() + z[i]);
        }
        return Plane.fit(x, z, h, c.getY());
    }

    // ------------------------------------------------------------------ marks

    /** One drawn mark. The owner moves it, tells it how long the blow is away, and removes it. */
    public abstract static class Mark {
        final List<ItemDisplay> parts = new ArrayList<>(6);
        final Color[] tone;
        long age;
        /** Ticks until the blow, counted down by {@link Omens#tick}. */
        int left;
        /** Ticks it may outlive the blow (a leaping monster is still in the air). */
        int grace = 4;
        boolean gone;

        Mark(Element e, int ticks) {
            this.tone = tone(e);
            this.left = Math.max(1, ticks);
        }

        ItemDisplay add(Location at, String picture, Color[] tone, Transformation pose) {
            ItemDisplay d = at.getWorld().spawn(at, ItemDisplay.class, e -> {
                e.setPersistent(false);
                e.getPersistentDataContainer().set(Keys.TRANSIENT, PersistentDataType.BYTE, (byte) 1);
                e.setItemStack(stack(picture + "_0", tone));
                e.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
                e.setBrightness(new Display.Brightness(15, 15));
                e.setTransformation(pose);
                e.setTeleportDuration(2);
                e.setViewRange(1.4f);
            });
            parts.add(d);
            displays++;
            return d;
        }

        /** The blow now comes in {@code ticks}. */
        public void retime(int ticks) {
            left = Math.max(1, ticks);
            flood();
        }

        abstract void flood();

        void alarm() {
        }

        void step() {
        }

        public void remove() {
            if (gone) return;
            gone = true;
            displays -= parts.size();
            for (ItemDisplay d : parts) d.remove();
        }
    }

    static Transformation pose(double w, double h, double l) {
        return new Transformation(new Vector3f(), new Quaternionf(), new Vector3f((float) w, (float) h, (float) l), new Quaternionf());
    }

    static void glide(ItemDisplay d, Transformation to, int ticks) {
        if (!d.isValid()) return;
        d.setInterpolationDelay(0);
        d.setInterpolationDuration(Math.max(1, ticks));
        d.setTransformation(to);
    }

    /** A disc or ring on the ground. */
    public static final class Area extends Mark {
        private static final double WALL = 1.0, WALL_ALARM = 2.4;
        private final double radius, inner;
        private final ItemDisplay flood, wall;
        private final ItemDisplay[] flat;
        private Location at;

        private Area(Location c, double radius, double inner, boolean share, Element e, int ticks) {
            super(e, ticks);
            this.radius = radius;
            this.inner = inner;
            this.at = c.clone();
            Location l = lay(c);
            String base = inner <= 0 ? (radius < 4.6 ? "omen_area" : "omen_field") : inner / radius < 0.31 ? "omen_ring_a" : "omen_ring_b";
            List<ItemDisplay> f = new ArrayList<>(4);
            f.add(add(l, base, tone, pose(radius, 1, radius)));
            double from = inner > 0 ? inner : 0.05;
            flood = add(l.clone().add(0, 0.03, 0), inner > 0 ? "omen_edge" : "omen_flood", tone, pose(from, 1, from));
            f.add(flood);
            if (inner > 0) f.add(add(l.clone().add(0, 0.05, 0), "omen_safe", SAFE, pose(inner, 1, inner)));
            if (share) f.add(add(l.clone().add(0, 0.06, 0), "omen_gather", tone, pose(radius * 0.8, 1, radius * 0.8)));
            wall = add(l, "omen_wall", tone, pose(radius, WALL, radius));
            f.add(wall);
            flat = f.toArray(new ItemDisplay[0]);
        }

        private Location lay(Location c) {
            Plane p = under(c, radius);
            Location l = new Location(c.getWorld(), c.getX(), p.y(), c.getZ());
            double g2 = p.gx() * p.gx() + p.gz() * p.gz();
            if (g2 > 1e-6) l.setDirection(new Vector(p.gx(), g2, p.gz()));
            return l;
        }

        public void move(Location c) {
            if (gone || c.getWorld() != at.getWorld() || c.distanceSquared(at) < 0.01) return;
            at = c.clone();
            Location l = lay(c);
            double[] up = {0, 0.03, 0.05, 0.06};
            for (int i = 0; i < flat.length; i++) flat[i].teleport(l.clone().add(0, flat[i] == wall ? 0 : up[Math.min(i, 3)], 0));
        }

        @Override
        void flood() {
            glide(flood, pose(radius, 1, radius), left);
        }

        @Override
        void alarm() {
            glide(wall, pose(radius, WALL_ALARM, radius), ALARM);
        }
    }

    /** The path of a charge or a beam. */
    public static final class Lane extends Mark {
        private static final double WALL = 0.8, WALL_ALARM = 1.9;
        private final double half;
        private final boolean live;
        private final ItemDisplay lane, flood, rails;
        private final List<ItemDisplay> arrows = new ArrayList<>(6);
        private double length, drawn;

        private Lane(Location from, Vector dir, double length, double half, Element e, int ticks) {
            super(e, ticks);
            this.half = half;
            this.length = this.drawn = length;
            this.live = ticks <= 0;
            Location l = lay(from, dir);
            lane = add(l, "omen_lane", tone, pose(half * 2, 1, drawn));
            rails = add(l, "omen_rails", tone, pose(half * 2, live ? WALL_ALARM : WALL, drawn));
            flood = add(l.clone().add(0, 0.03, 0), "omen_laneflood", tone, pose(half * 2, 1, live ? drawn : 0.05));
            int n = live ? 0 : (int) Math.clamp(Math.round(length / Math.max(2.6, half * 2.6)), 1, 6);
            for (int i = 0; i < n; i++) arrows.add(add(l.clone().add(0, 0.05, 0), "omen_arrow", tone, arrow(i, n)));
        }

        private Transformation arrow(int i, int n) {
            float s = (float) Math.min(half * 1.15, 1.6);
            return new Transformation(new Vector3f(0, 0, (float) (drawn * (i + 0.72) / n - s / 2)), new Quaternionf(), new Vector3f(s, 1, s), new Quaternionf());
        }

        private Location lay(Location from, Vector dir) {
            double h = Math.max(1e-6, Math.hypot(dir.getX(), dir.getZ())), dx = dir.getX() / h, dz = dir.getZ() / h;
            double[] x = new double[9], z = new double[9], y = new double[9];
            for (int i = 0; i < 9; i++) {
                double t = length * i / 8;
                x[i] = t;
                // samples weave across the lane so that its sides count too
                z[i] = (i % 3 - 1) * half * 0.7;
                y[i] = floor(from.getWorld(), from.getX() + dx * t - dz * z[i], from.getY(), from.getZ() + dz * t + dx * z[i]);
            }
            Plane p = Plane.fit(x, new double[9], y, from.getY());
            drawn = length * Math.sqrt(1 + p.gx() * p.gx());
            Location l = new Location(from.getWorld(), from.getX(), p.y(), from.getZ());
            return l.setDirection(new Vector(dx, p.gx(), dz));
        }

        /** Follows its owner; {@code dir} is read on the ground plane. */
        public void aim(Location from, Vector dir, double length) {
            if (gone) return;
            this.length = length;
            double before = drawn;
            Location l = lay(from, dir);
            lane.teleport(l);
            rails.teleport(l);
            flood.teleport(l.clone().add(0, 0.03, 0));
            for (ItemDisplay a : arrows) a.teleport(l.clone().add(0, 0.05, 0));
            if (Math.abs(before - drawn) < 0.05) return;
            glide(lane, pose(half * 2, 1, drawn), 2);
            glide(rails, pose(half * 2, live || left <= ALARM ? WALL_ALARM : WALL, drawn), 2);
            glide(flood, pose(half * 2, 1, drawn), live ? 2 : left);
            for (int i = 0; i < arrows.size(); i++) glide(arrows.get(i), arrow(i, arrows.size()), 2);
        }

        @Override
        void flood() {
            if (!live) glide(flood, pose(half * 2, 1, drawn), left);
        }

        @Override
        void alarm() {
            if (!live) glide(rails, pose(half * 2, WALL_ALARM, drawn), ALARM);
        }
    }

    /** Which way a sweeping beam will turn. */
    public static final class Turn extends Mark {
        private Turn(Location at, Vector dir, double radius, boolean clockwise, Element e, int ticks) {
            super(e, ticks);
            add(place(at, dir), clockwise ? "omen_turn_a" : "omen_turn_b", tone, pose(radius, 1, radius));
        }

        private static Location place(Location at, Vector dir) {
            Plane p = under(at, 2);
            return new Location(at.getWorld(), at.getX(), p.y() + 0.12, at.getZ()).setDirection(dir.clone().setY(0));
        }

        public void aim(Location at, Vector dir) {
            if (!gone) parts.getFirst().teleport(place(at, dir));
        }

        @Override
        void flood() {
        }
    }

    /** The beam itself. */
    public static final class Ray extends Mark {
        private final double width;
        private final int frames = Flipbook.of("beam") == null ? 1 : Flipbook.of("beam").frames();

        private Ray(Location from, Vector dir, double length, double width, Element e, int ticks) {
            super(e, ticks);
            this.width = width * 4.2;       // the picture's beam is a quarter of a block wide at scale 1
            grace = 0;
            add(from.clone().setDirection(dir), "beam", tone, pose(this.width, this.width, length)).setTeleportDuration(1);
        }

        public void aim(Location from, Vector dir, double length) {
            if (gone) return;
            ItemDisplay d = parts.getFirst();
            d.teleport(from.clone().setDirection(dir));
            glide(d, pose(width, width, length), 1);
        }

        @Override
        void step() {
            if ((age & 1) == 0) parts.getFirst().setItemStack(stack("beam_" + age / 2 % frames, tone));
        }

        @Override
        void flood() {
        }
    }

    /** Ground that hurts for a while; it turns slowly, so it never looks like a warning. */
    public static final class Churn extends Mark {
        private static final int TURN = 30;
        private final double radius;
        private final ItemDisplay wall;
        private float spin;

        private Churn(Location c, double radius, Element e, int ticks) {
            super(e, ticks);
            this.radius = radius;
            grace = 0;
            Plane p = under(c, radius);
            Location l = new Location(c.getWorld(), c.getX(), p.y() + 0.01, c.getZ());
            double g2 = p.gx() * p.gx() + p.gz() * p.gz();
            if (g2 > 1e-6) l.setDirection(new Vector(p.gx(), g2, p.gz()));
            add(l, "omen_zone", tone, pose(radius * 0.3, 1, radius * 0.3));
            wall = radius < 1.4 ? null : add(l, "omen_wall", tone, pose(radius, 0.05, radius));
        }

        private Transformation turned(double r) {
            return new Transformation(new Vector3f(), new Quaternionf().rotateY(spin), new Vector3f((float) r, 1, (float) r), new Quaternionf());
        }

        @Override
        void flood() {
            spin += 0.35f;
            glide(parts.getFirst(), turned(radius), 5);
            if (wall != null) glide(wall, pose(radius, 1.1, radius), 5);
        }

        @Override
        void step() {
            if (left > 8 && age > 7 && age % TURN == 8) {
                spin += 1.3f;
                glide(parts.getFirst(), turned(radius), TURN);
            }
        }

        @Override
        void alarm() {
            spin += 0.4f;
            glide(parts.getFirst(), turned(radius * 0.02), ALARM);
            if (wall != null) glide(wall, pose(radius, 0.02, radius), ALARM);
        }
    }

    /** The blow lands. */
    private static final class Hit extends Mark {
        private final double inner;

        private Hit(Location c, double radius, double inner, Element e) {
            super(e, HIT_FRAMES * HIT_HOLD);
            this.inner = inner;
            grace = 0;
            Plane p = under(c, radius);
            Location l = new Location(c.getWorld(), c.getX(), p.y() + 0.04, c.getZ());
            double g2 = p.gx() * p.gx() + p.gz() * p.gz();
            if (g2 > 1e-6) l.setDirection(new Vector(p.gx(), g2, p.gz()));
            add(l, inner > 0 ? inner / radius < 0.31 ? "omen_ring_a" : "omen_ring_b" : "omen_hit", tone, pose(radius, 1, radius));
            add(l, "omen_wall", tone, pose(radius, 3.2, radius));
        }

        @Override
        void flood() {
            Transformation t = parts.get(1).getTransformation();
            glide(parts.get(1), pose(t.getScale().x, 0.02, t.getScale().z), HIT_FRAMES * HIT_HOLD - 2);
        }

        @Override
        void step() {
            if (inner <= 0 && age % HIT_HOLD == 0) {
                parts.getFirst().setItemStack(stack("omen_hit_" + Math.min(HIT_FRAMES - 1, age / HIT_HOLD), tone));
            }
        }
    }

    /** A ring running out from a body: an aura that has just touched everyone near it. */
    private static final class Pulse extends Mark {
        private final double radius;

        private Pulse(Location c, double radius, Element e) {
            super(e, 9);
            this.radius = radius;
            grace = 0;
            add(new Location(c.getWorld(), c.getX(), under(c, radius).y() + 0.05, c.getZ()), "omen_edge", tone, pose(radius * 0.2, 1, radius * 0.2));
        }

        @Override
        void flood() {
            glide(parts.getFirst(), pose(radius, 1, radius), 7);
        }
    }

    private static <M extends Mark> M live(M m) {
        marks.add(m);
        return m;
    }

    // ------------------------------------------------------------------ factory (null = draw it with particles instead)

    /** @param inner safe radius in the middle, 0 for a full disc; {@code share}: players inside split the damage */
    public static Area area(Location center, double radius, double inner, boolean share, Element e, int ticks) {
        return radius > 0 && drawable(center) ? live(new Area(center, radius, inner, share, e, ticks)) : null;
    }

    /** @param ticks until the blow; 0 = it is hitting now and stays until removed (a channelled beam) */
    public static Lane lane(Location from, Vector dir, double length, double half, Element e, int ticks) {
        if (length <= 0 || !drawable(from)) return null;
        Lane l = new Lane(from, dir, length, half, e, ticks);
        if (ticks <= 0) l.left = 20 * 60;
        return live(l);
    }

    public static Turn turn(Location at, Vector dir, double radius, boolean clockwise, Element e, int ticks) {
        return drawable(at) ? live(new Turn(at, dir, radius, clockwise, e, ticks)) : null;
    }

    public static Ray ray(Location from, Vector dir, double length, double width, Element e, int ticks) {
        return length > 0 && drawable(from) ? live(new Ray(from, dir, length, width, e, ticks)) : null;
    }

    public static Churn churn(Location center, double radius, Element e, int ticks) {
        return radius > 0 && drawable(center) ? live(new Churn(center, radius, e, ticks)) : null;
    }

    public static boolean hit(Location center, double radius, double inner, Element e) {
        if (radius <= 0 || !drawable(center)) return false;
        live(new Hit(center, radius, inner, e));
        return true;
    }

    public static boolean pulse(Location center, double radius, Element e) {
        if (radius <= 0 || !drawable(center)) return false;
        live(new Pulse(center, radius, e));
        return true;
    }

    // ------------------------------------------------------------------ clock

    /** Every tick. */
    public static void tick() {
        for (int i = marks.size() - 1; i >= 0; i--) {
            Mark m = marks.get(i);
            if (!m.gone) {
                m.age++;
                m.left--;
                // the client must know a display before it can animate it
                if (m.age == 2) m.flood();
                if (m.left == ALARM) m.alarm();
                m.step();
                if (m.left < -m.grace) m.remove();
            }
            if (m.gone) {
                marks.set(i, marks.getLast());
                marks.removeLast();
            }
        }
    }

    public static void clear() {
        for (Mark m : marks) m.remove();
        marks.clear();
        stacks.clear();
        displays = 0;
    }

    static int displays() {
        return displays;
    }
}
