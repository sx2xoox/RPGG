package gg.resona.clazz.engine;

import gg.resona.clazz.skill.Fx;
import gg.resona.core.text.Text;
import gg.resona.core.util.ItemBuilder;
import gg.resona.core.util.Keys;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

/**
 * Draws skill particles, sounds, hit bursts and item displays. Main thread only.
 *
 * <p>Every shape renders as a layered form, never a single row of motes: outline shapes (arc, ring,
 * line) draw a bright band at striking height plus a ground projection of the judged area (sector
 * edges, ring, lane), filled shapes (sector, wave, pillar, slash) draw the area itself. Dust motes
 * are paired with full-bright {@code TRAIL} cores of the same colour so effects read at night, and
 * slashes/waves play over a few ticks (see {@link #tickFx()}) so the motion has a direction.
 * A per-draw budget and a rolling per-window cap keep mass combat inside client particle limits.
 */
public final class FxPlayer {

    /** Marks skill display entities so stray ones can be removed on chunk load. */
    public static final NamespacedKey DISPLAY_KEY = Keys.of("clazz_fx");
    /** Upper bound of logical particles spawned by one top-level draw (all its layers and echoes). */
    static final int MAX_PARTICLES_PER_DRAW = 560;
    /** Rolling cap across every draw in one 50 ms window (mass-combat guard). */
    static final int MAX_PARTICLES_PER_WINDOW = 16000;
    private static final long WINDOW_MS = 50;
    /** Target spacing between outline motes; denser than the old one-row outlines by design. */
    static final double OUTLINE_SPACING = 0.30;
    /** Height of ground projections above the anchor plane. */
    static final double GROUND_LIFT = 0.14;

    /** Palette colour used for the full-bright core paired with an uncoloured particle. */
    private static final Map<String, String> GLOW_COLOR = Map.ofEntries(
            Map.entry("FLAME", "fire"), Map.entry("SMALL_FLAME", "fire"), Map.entry("LAVA", "fire"),
            Map.entry("SOUL_FIRE_FLAME", "secondary"), Map.entry("SNOWFLAKE", "frost"),
            Map.entry("ELECTRIC_SPARK", "lightning"), Map.entry("END_ROD", "holy"),
            Map.entry("REVERSE_PORTAL", "void"), Map.entry("PORTAL", "void"), Map.entry("WITCH", "void"),
            Map.entry("CRIT", "physical"), Map.entry("ENCHANTED_HIT", "accent"),
            Map.entry("CHERRY_LEAVES", "mythic"), Map.entry("SMALL_GUST", "secondary"),
            Map.entry("GUST", "secondary"), Map.entry("SWEEP_ATTACK", "physical"),
            Map.entry("CLOUD", "common"), Map.entry("POOF", "common"), Map.entry("HAPPY_VILLAGER", "success"));

    /** Vanilla sprites so large that densifying them covers the screen (sonic boom rings, explosions). */
    private static final java.util.Set<String> BIG_SPRITES = java.util.Set.of(
            "SONIC_BOOM", "EXPLOSION", "EXPLOSION_EMITTER", "FLASH", "SWEEP_ATTACK", "GUST");

    private final Map<String, Object> dataCache = new HashMap<>();
    private final Map<String, Particle> particleCache = new HashMap<>();
    private final SplittableRandom random = new SplittableRandom();

    private long windowStart;
    private int windowCount;
    private long fxTick;
    private boolean arcFlip;
    private final List<Frame> frames = new ArrayList<>();

    private record Frame(long at, Runnable run) {
    }

    /** Mutable particle budget shared by every layer of one draw. */
    private static final class Budget {
        int left = MAX_PARTICLES_PER_DRAW;

        boolean take(int n) {
            if (left <= 0) return false;
            left -= n;
            return true;
        }
    }

    /** Anchor for {@link Fx.At}. */
    public static Location anchor(Fx.At at, SkillContext ctx) {
        return switch (at) {
            case CASTER -> ctx.caster().getLocation();
            case PRIMARY -> ctx.primary() != null && ctx.primary().isValid() ? ctx.primary().getLocation() : ctx.origin().clone();
            case ORIGIN -> ctx.origin().clone();
        };
    }

    // ------------------------------------------------------------------ animation queue

    /** Plays {@code run} after {@code delayTicks} fx ticks (dropped when the queue is saturated). */
    public void later(int delayTicks, Runnable run) {
        if (frames.size() > 3000) return;
        frames.add(new Frame(fxTick + Math.max(1, delayTicks), run));
    }

    /** Advances scheduled effect frames. Called every server tick by the skill runtime. */
    public void tickFx() {
        fxTick++;
        if (frames.isEmpty()) return;
        List<Frame> due = new ArrayList<>();
        for (Iterator<Frame> it = frames.iterator(); it.hasNext(); ) {
            Frame f = it.next();
            if (f.at <= fxTick) {
                due.add(f);
                it.remove();
            }
        }
        for (Frame f : due) {
            try {
                f.run.run();
            } catch (RuntimeException ignored) {
                // a stale frame (world unloaded, entity gone) must not break the tick
            }
        }
    }

    // ------------------------------------------------------------------ entry points

    public void particles(Fx.Particle spec, SkillContext ctx) {
        if (spec == null) return;
        if (spec.shape() == Fx.Shape.LINK) {
            // caster to target: a thrown chain or a bolt along the cast, ending on the target however far it stood.
            // It leaves from the right hand (0.35 to the side): from the body's centre line the rear third-person
            // camera saw none of it, since the aimed target sits right behind the caster's head
            Location from = ctx.caster().getLocation().add(0, spec.y(), 0);
            Vector fwd = Geometry.horizontal(from.getYaw());
            from.add(-fwd.getZ() * 0.35, 0, fwd.getX() * 0.35);
            LivingEntity t = ctx.primary();
            Location to = t != null && t.isValid() ? TargetFinder.center(t) : ctx.origin().clone().add(0, spec.y(), 0);
            // the first metre leaves the hand right under the first-person camera, where each mote fills a quarter of the screen
            link(spec, from, to, ctx.caster() instanceof Player ? CAMERA_CLEARANCE : 0);
            return;
        }
        Location base = anchor(spec.at(), ctx);
        Vector facing = ctx.direction();
        if (facing == null || facing.getX() * facing.getX() + facing.getZ() * facing.getZ() < 1e-6) {
            facing = Geometry.horizontal(ctx.caster().getLocation().getYaw());
        }
        // a line that starts on the caster's body begins under the first-person camera: skip its first metre
        double skip = 0;
        if (spec.shape() == Fx.Shape.LINE && spec.offset() == 0 && ctx.caster() instanceof Player) {
            Location c = ctx.caster().getLocation();
            if (c.getWorld() == base.getWorld()) {
                double dx = c.getX() - base.getX(), dz = c.getZ() - base.getZ();
                if (dx * dx + dz * dz < 1.0) skip = CAMERA_CLEARANCE;
            }
        }
        draw(spec, base, facing, skip);
    }

    /** Distance from the caster a line or link starts drawing (first-person camera clearance). */
    static final double CAMERA_CLEARANCE = 1.1;

    /**
     * Particles are sent per viewer and dropped inside this distance of the viewer's eyes: a dust mote that
     * crosses right in front of the first-person camera fills a quarter of the screen as a solid square
     * (sonic_cage's ring passing the caster). Other viewers still see that mote.
     */
    static final double EYE_CLEARANCE = 1.2;

    /** Whether a particle at this offset from a viewer's eyes is too close to send to that viewer. */
    static boolean tooCloseToEyes(double dx, double dy, double dz) {
        return dx * dx + dy * dy + dz * dz < EYE_CLEARANCE * EYE_CLEARANCE;
    }

    /** Outline mote count for a curve of {@code length}: the spec's count, raised to the spacing floor. */
    static int outlinePoints(double length, int specPoints) {
        int bySpacing = (int) Math.round(length / OUTLINE_SPACING);
        return Math.clamp(Math.max(specPoints, bySpacing), 2, 220);
    }

    /** Players close enough to see particles around {@code center} (vanilla culls past ~32 blocks). */
    private static List<Player> viewers(World w, double x, double y, double z) {
        return w.getPlayers().stream()
                .filter(pl -> {
                    Location l = pl.getLocation();
                    double dx = l.getX() - x, dy = l.getY() - y, dz = l.getZ() - z;
                    return dx * dx + dy * dy + dz * dz < 32 * 32;
                })
                .toList();
    }

    /** Draws a particle spec centred on {@code base} (plus the spec's y offset) facing {@code facing}. */
    public void draw(Fx.Particle spec, Location base, Vector facing) {
        draw(spec, base, facing, 0);
    }

    private void draw(Fx.Particle spec, Location base, Vector facing, double lineSkip) {
        if (spec == null || base.getWorld() == null) return;
        Particle type = particle(spec.particle());
        if (type == null) return;
        World w = base.getWorld();
        Location at = base.clone().add(0, spec.y(), 0);
        Vector flat = Geometry.flatten(facing);
        if (spec.offset() != 0) at.add(flat.clone().multiply(spec.offset()));
        Location ground = base.clone().add(0, GROUND_LIFT, 0);
        if (spec.offset() != 0) ground.add(flat.clone().multiply(spec.offset()));
        List<Player> viewers = viewers(w, at.getX(), at.getY(), at.getZ());
        if (viewers.isEmpty()) return;
        Budget budget = new Budget();
        String glow = glowColor(spec);
        if (BIG_SPRITES.contains(spec.particle())) {
            sparseBig(viewers, spec, type, at, flat, budget, lineSkip);
            return;
        }
        switch (spec.shape()) {
            case POINT -> {
                spawn(viewers, type, data(type, spec.color(), effSize(spec)), at.getX(), at.getY(), at.getZ(),
                        Math.max(4, spec.count()), Math.max(spec.spread(), 0.08), spec, budget);
                sparkle(viewers, at, glow, 0.28, budget);
            }
            case BURST -> burst(viewers, spec, type, at, ground, glow, budget);
            case RING -> ringLayers(viewers, spec, type, at, ground, glow, budget, true);
            case ARC -> slashLayers(viewers, spec, type, at, ground, flat, glow, budget, false);
            case SLASH -> slashLayers(viewers, spec, type, at, ground, flat, glow, budget, true);
            case SECTOR -> sectorLayers(viewers, spec, type, at, ground, flat, glow, budget);
            case WAVE -> waveLayers(viewers, spec, type, ground, glow, budget);
            case PILLAR -> pillarLayers(viewers, spec, type, ground, glow, budget);
            case LINE -> lineLayers(viewers, spec, type, at, ground, flat, glow, budget, lineSkip);
            case SPIRAL -> {
                int n = Math.max(spec.points(), 40);
                points(viewers, type, data(type, spec.color(), effSize(spec)), at,
                        ShapePoints.spiral(spec.radius(), spec.height(), spec.turns(), n), spec, glow, budget);
                List<Vector> second = new ArrayList<>();
                for (Vector v : ShapePoints.spiral(spec.radius(), spec.height(), spec.turns(), n / 2)) {
                    second.add(new Vector(-v.getX(), v.getY(), -v.getZ()));
                }
                points(viewers, type, data(type, spec.color(), effSize(spec) * 0.8f), at, second, spec, glow, budget);
                groundRing(viewers, spec, type, ground, spec.radius(), glow, budget);
            }
            case SPHERE -> {
                int n = Math.max(spec.points(), 56);
                points(viewers, type, data(type, spec.color(), effSize(spec)), at,
                        ShapePoints.sphere(spec.radius(), n), spec, glow, budget);
                points(viewers, type, data(type, spec.color(), effSize(spec)), at,
                        ShapePoints.ring(spec.radius(), outlinePoints(2 * Math.PI * spec.radius(), 0)), spec, glow, budget);
                groundRing(viewers, spec, type, ground, spec.radius(), glow, budget);
            }
            case LINK -> lineLayers(viewers, spec, type, at, ground, flat, glow, budget, lineSkip);
        }
    }

    /** Big vanilla sprites at the authored density only: outline points, no layers, no glow pairing. */
    private void sparseBig(List<Player> viewers, Fx.Particle spec, Particle type, Location at, Vector flat,
                           Budget budget, double lineSkip) {
        int n = Math.clamp(spec.points(), 1, 24);
        List<Vector> pts = switch (spec.shape()) {
            case RING, WAVE, PILLAR -> ShapePoints.ring(Math.max(0.3, spec.radius()), n);
            case ARC, SLASH, SECTOR -> ShapePoints.arc(Math.max(0.6, spec.radius()),
                    Math.clamp(spec.angle(), 20, 360), n, flat);
            case LINE, LINK -> filterForward(ShapePoints.ray(0, Math.max(0.5, spec.length()), n, flat), flat, lineSkip);
            case SPIRAL -> ShapePoints.spiral(spec.radius(), spec.height(), spec.turns(), n);
            case SPHERE -> ShapePoints.sphere(spec.radius(), n);
            case POINT, BURST -> List.of(new Vector());
        };
        int per = spec.shape() == Fx.Shape.BURST ? Math.clamp(spec.count(), 1, 12) : Math.max(1, spec.count());
        for (Vector o : pts) {
            if (!budget.take(per)) break;
            spawnRaw(viewers, type, null, at.getX() + o.getX(), at.getY() + o.getY(), at.getZ() + o.getZ(),
                    per, spec.spread(), spec);
        }
    }

    // ------------------------------------------------------------------ shape layers

    /** Effective dust size: outlines were drawn too small to read, so specs are scaled up within a cap. */
    private static float effSize(Fx.Particle spec) {
        return Math.clamp(spec.size() * 1.35f, 1.1f, 3.2f);
    }

    private String glowColor(Fx.Particle spec) {
        if (spec.color() != null) return spec.color();
        return GLOW_COLOR.get(spec.particle());
    }

    private void burst(List<Player> viewers, Fx.Particle spec, Particle type, Location at, Location ground,
                       String glow, Budget budget) {
        int n = Math.min(200, (int) Math.round(spec.count() * 1.6));
        spawn(viewers, type, data(type, spec.color(), effSize(spec)), at.getX(), at.getY(), at.getZ(), n,
                spec.spread(), spec, budget);
        if (glow != null) glowBurst(viewers, at, glow, Math.max(6, n / 3), Math.max(spec.spread(), 0.25), budget);
        double r = Math.clamp(spec.spread() * 2.6, 0.8, 4.5);
        groundRing(viewers, spec, type, ground, r, glow, budget);
        // upward sparks so the burst has a vertical read, not just a ball
        List<Vector> column = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            column.add(new Vector((random.nextDouble() - 0.5) * 0.5, i * 0.28, (random.nextDouble() - 0.5) * 0.5));
        }
        points(viewers, type, data(type, spec.color(), effSize(spec) * 0.85f), at, column, spec, glow, budget);
    }

    private void ringLayers(List<Player> viewers, Fx.Particle spec, Particle type, Location at, Location ground,
                            String glow, Budget budget, boolean echo) {
        double r = Math.max(0.3, spec.radius());
        Object data = data(type, spec.color(), effSize(spec));
        points(viewers, type, data, at, ShapePoints.ring(r, outlinePoints(2 * Math.PI * r, spec.points())), spec, glow, budget);
        points(viewers, type, data(type, spec.color(), effSize(spec) * 0.8f), at,
                ShapePoints.ring(r * 0.82, outlinePoints(2 * Math.PI * r * 0.82, 0) / 2 + 6), spec, glow, budget);
        points(viewers, type, data, at, ShapePoints.ringTicks(r, 8, Math.min(0.45, r * 0.18)), spec, glow, budget);
        if (spec.y() > 0.45) groundRing(viewers, spec, type, ground, r, glow, budget);
        if (echo && r >= 1.2) {
            Location atCopy = at.clone();
            later(2, () -> {
                List<Player> v = viewers(atCopy.getWorld(), atCopy.getX(), atCopy.getY(), atCopy.getZ());
                points(v, type, data(type, spec.color(), effSize(spec) * 0.9f), atCopy,
                        ShapePoints.ring(r * 1.12, outlinePoints(2 * Math.PI * r * 1.12, 0) / 2 + 8), spec, glow, new Budget());
            });
        }
    }

    /** Ground ring in the spec's particle (the judged-area projection). */
    private void groundRing(List<Player> viewers, Fx.Particle spec, Particle type, Location ground, double r,
                            String glow, Budget budget) {
        if (r < 0.4) return;
        points(viewers, type, data(type, spec.color(), Math.max(1.2f, effSize(spec) * 0.9f)), ground,
                ShapePoints.ring(r, outlinePoints(2 * Math.PI * r, 0)), spec, glow, budget);
        points(viewers, type, data(type, spec.color(), effSize(spec) * 0.8f), ground,
                ShapePoints.ringTicks(r, 8, Math.min(0.4, r * 0.16)), spec, glow, budget);
    }

    /**
     * Weapon swing: a three-radius band that travels across the arc over three ticks (alternating
     * direction), a bright leading edge, and the sector outline on the ground. {@code big} (SLASH)
     * adds a filled ground sector and a fourth frame.
     */
    private void slashLayers(List<Player> viewers, Fx.Particle spec, Particle type, Location at, Location ground,
                             Vector flat, String glow, Budget budget, boolean big) {
        double r = Math.max(0.6, spec.radius());
        double angle = Math.clamp(spec.angle(), 20, 360);
        boolean flip = arcFlip = !arcFlip;
        Object data = data(type, spec.color(), effSize(spec));
        // ground sector: filled for SLASH, outline + sparse fill for ARC
        List<Vector> sector = ShapePoints.sector(r, angle, flat, big ? 0.6 : 0.85, big ? 0.42 : 0.6);
        points(viewers, type, data(type, spec.color(), Math.max(1.15f, effSize(spec) * 0.85f)), ground, sector, spec, glow, budget);
        // dust motes die within a few ticks; redraw the judged sector once mid-swing so the area
        // stays readable for the whole swing instead of flashing and vanishing
        Location groundCopy = ground.clone();
        later(4, () -> {
            List<Player> v = viewers(groundCopy.getWorld(), groundCopy.getX(), groundCopy.getY(), groundCopy.getZ());
            points(v, type, data(type, spec.color(), Math.max(1.1f, effSize(spec) * 0.8f)), groundCopy, sector, spec, glow, new Budget());
        });
        int frames = big ? 4 : 3;
        double half = angle / 2;
        double window = angle * 0.58;
        for (int i = 0; i < frames; i++) {
            double t = frames == 1 ? 0 : (double) i / (frames - 1);
            double center = flip ? half - window / 2 - t * (angle - window) : -half + window / 2 + t * (angle - window);
            List<Vector> band = ShapePoints.slashBand(r, center - window / 2, center + window / 2, flat, OUTLINE_SPACING);
            if (i == 0) {
                points(viewers, type, data, at, band, spec, glow, budget);
                leadingEdge(viewers, spec, type, at, flat, r, center + (flip ? -window / 2 : window / 2), glow, budget);
            } else {
                Location atCopy = at.clone();
                int frame = i;
                later(i * 2, () -> {
                    List<Player> v = viewers(atCopy.getWorld(), atCopy.getX(), atCopy.getY(), atCopy.getZ());
                    Budget b = new Budget();
                    points(v, type, data, atCopy, band, spec, glow, b);
                    if (frame == frames - 1) {
                        leadingEdge(v, spec, type, atCopy, flat, r, center + (flip ? -window / 2 : window / 2), glow, b);
                    }
                });
            }
        }
    }

    /** Vertical bright edge at the travelling end of a slash band. */
    private void leadingEdge(List<Player> viewers, Fx.Particle spec, Particle type, Location at, Vector flat,
                             double r, double deg, String glow, Budget budget) {
        Vector d = Geometry.rotateY(flat, deg);
        List<Vector> edge = new ArrayList<>();
        for (int i = 0; i < 5; i++) edge.add(d.clone().multiply(r).add(new Vector(0, -0.45 + i * 0.3, 0)));
        points(viewers, type, data(type, spec.color(), effSize(spec) * 1.1f), at, edge, spec, glow, budget);
        if (glow != null) {
            Location tip = at.clone().add(d.clone().multiply(r));
            glowBurst(viewers, tip, glow, 5, 0.18, budget);
        }
    }

    private void sectorLayers(List<Player> viewers, Fx.Particle spec, Particle type, Location at, Location ground,
                              Vector flat, String glow, Budget budget) {
        double r = Math.max(0.6, spec.radius());
        double angle = Math.clamp(spec.angle(), 20, 360);
        Object data = data(type, spec.color(), Math.max(1.2f, effSize(spec) * 0.9f));
        points(viewers, type, data, ground, ShapePoints.sector(r, angle, flat, 0.6, 0.42), spec, glow, budget);
        // raised outer arc so the fan's reach also reads in the air
        Location raised = ground.clone().add(0, 0.85, 0);
        points(viewers, type, data(type, spec.color(), effSize(spec)), raised,
                ShapePoints.arc(r, angle, outlinePoints(Math.toRadians(angle) * r, spec.points()), flat), spec, glow, budget);
        later(3, () -> {
            List<Player> v = viewers(raised.getWorld(), raised.getX(), raised.getY(), raised.getZ());
            points(v, type, data(type, spec.color(), effSize(spec) * 0.9f), raised,
                    ShapePoints.arc(r * 1.05, angle, outlinePoints(Math.toRadians(angle) * r, 0) / 2 + 6, flat),
                    spec, glow, new Budget());
        });
    }

    private void waveLayers(List<Player> viewers, Fx.Particle spec, Particle type, Location ground,
                            String glow, Budget budget) {
        double r = Math.max(0.8, spec.radius());
        Object data = data(type, spec.color(), Math.max(1.25f, effSize(spec)));
        points(viewers, type, data, ground, ShapePoints.disc(r * 0.4, 0.55, 0.5), spec, glow, budget);
        double[] steps = {0.45, 0.72, 1.0};
        for (int i = 0; i < steps.length; i++) {
            double rr = r * steps[i];
            List<Vector> ring = ShapePoints.ring(rr, outlinePoints(2 * Math.PI * rr, spec.points()));
            List<Vector> ticks = ShapePoints.ringTicks(rr, 12, Math.min(0.5, rr * 0.15));
            if (i == 0) {
                points(viewers, type, data, ground, ring, spec, glow, budget);
                points(viewers, type, data, ground, ticks, spec, glow, budget);
            } else {
                Location g = ground.clone();
                later(i * 2, () -> {
                    List<Player> v = viewers(g.getWorld(), g.getX(), g.getY(), g.getZ());
                    Budget b = new Budget();
                    points(v, type, data, g, ring, spec, glow, b);
                    points(v, type, data, g, ticks, spec, glow, b);
                    // a low wall of motes on the final ring so the wave has height
                    if (rr >= r * 0.99) {
                        List<Vector> wall = new ArrayList<>();
                        for (Vector p : ShapePoints.ring(rr, outlinePoints(2 * Math.PI * rr, 0) / 2 + 8)) {
                            wall.add(p.clone().add(new Vector(0, 0.55, 0)));
                        }
                        points(v, type, data(type, spec.color(), effSize(spec) * 0.85f), g, wall, spec, glow, b);
                    }
                });
            }
        }
    }

    private void pillarLayers(List<Player> viewers, Fx.Particle spec, Particle type, Location ground,
                              String glow, Budget budget) {
        double r = Math.max(0.4, spec.radius());
        double h = Math.max(1.2, spec.height());
        Object data = data(type, spec.color(), effSize(spec));
        points(viewers, type, data, ground, ShapePoints.pillar(r, h, 0.42), spec, glow, budget);
        groundRing(viewers, spec, type, ground, r * 1.25, glow, budget);
        Location top = ground.clone().add(0, h, 0);
        spawn(viewers, type, data, top.getX(), top.getY(), top.getZ(), 14, r * 0.5, spec, budget);
        if (glow != null) glowBurst(viewers, top, glow, 8, r * 0.4, budget);
        later(2, () -> {
            List<Player> v = viewers(ground.getWorld(), ground.getX(), ground.getY(), ground.getZ());
            List<Vector> up = new ArrayList<>();
            for (Vector p : ShapePoints.pillar(r * 0.85, h, 0.6)) up.add(p.add(new Vector(0, 0.35, 0)));
            points(v, type, data(type, spec.color(), effSize(spec) * 0.85f), ground, up, spec, glow, new Budget());
        });
    }

    private void lineLayers(List<Player> viewers, Fx.Particle spec, Particle type, Location at, Location ground,
                            Vector flat, String glow, Budget budget, double skip) {
        double length = Math.max(0.5, spec.length());
        double halfWidth = spec.radius() > 0 ? spec.radius() : 0.38;
        Object data = data(type, spec.color(), effSize(spec));
        Vector side = new Vector(-flat.getZ(), 0, flat.getX());
        int n = outlinePoints(length, spec.points());
        // centre core plus both rails at striking height: one centre row hid behind the caster
        for (double off : new double[]{0, -halfWidth, halfWidth}) {
            List<Vector> rail = new ArrayList<>();
            for (Vector v : ShapePoints.ray(0, length, n, flat)) rail.add(v.add(side.clone().multiply(off)));
            points(viewers, type, data, at, filterForward(rail, flat, skip), spec, glow, budget);
        }
        // ground lane with chevrons: the judged strip, readable from behind and above
        List<Vector> lane = ShapePoints.lane(length, halfWidth * 2, flat, 0.42, 1.6);
        points(viewers, type, data(type, spec.color(), Math.max(1.15f, effSize(spec) * 0.85f)), ground,
                filterForward(lane, flat, skip), spec, glow, budget);
        // end cap flash where the strike stops
        if (glow != null) {
            Location end = at.clone().add(flat.clone().multiply(length));
            glowBurst(viewers, end, glow, 6, 0.25, budget);
        }
    }

    /** Drops points whose forward distance is inside the camera clearance. */
    private static List<Vector> filterForward(List<Vector> pts, Vector flat, double skip) {
        if (skip <= 0) return pts;
        return pts.stream().filter(v -> v.getX() * flat.getX() + v.getZ() * flat.getZ() >= skip).toList();
    }

    // ------------------------------------------------------------------ area telegraph & basics

    /**
     * Ground form of a judged area (cone sector / circle disc / line lane) in one palette colour,
     * drawn with full-bright cores so it reads day and night. Called for area damage/heal/shield
     * actions so the range is visible even when a skill's own particles are sparse.
     */
    public void areaTelegraph(Location center, Vector facing, gg.resona.clazz.skill.Selector sel, String color) {
        if (center.getWorld() == null || !sel.isArea()) return;
        Vector flat = Geometry.flatten(facing);
        Location ground = center.clone().add(0, GROUND_LIFT, 0);
        List<Player> viewers = viewers(center.getWorld(), ground.getX(), ground.getY(), ground.getZ());
        if (viewers.isEmpty()) return;
        Fx.Particle spec = new Fx.Particle("DUST", color, 1.5f, Fx.Shape.RING, Fx.At.ORIGIN,
                sel.radius(), sel.angle(), sel.length(), 0, 0, 24, 1, 0, 0, GROUND_LIFT);
        Budget budget = new Budget();
        Object data = data(Particle.DUST, color, 1.6f);
        switch (sel.shape()) {
            case CONE -> {
                if (sel.radius() < 1.2) return;
                points(viewers, Particle.DUST, data, ground,
                        ShapePoints.sector(sel.radius(), sel.angle(), flat, 0.75, 0.5), spec, color, budget);
            }
            case CIRCLE -> {
                if (sel.radius() < 1.2) return;
                points(viewers, Particle.DUST, data, ground,
                        ShapePoints.disc(sel.radius(), 0.8, 0.55), spec, color, budget);
            }
            case LINE -> {
                if (sel.length() < 1.5) return;
                double w = Math.max(0.8, sel.width());
                points(viewers, Particle.DUST, data, ground,
                        ShapePoints.lane(sel.length(), w, flat, 0.45, 1.8), spec, color, budget);
            }
        }
    }

    /**
     * Basic-attack swing for melee families: an animated slash band in the class colour over a ground
     * sector, alternating direction each swing. {@code heavy} widens the band and adds a ground wave.
     */
    public void meleeSlash(Player p, double radius, double angle, String color, boolean heavy) {
        Location base = p.getLocation();
        Vector flat = Geometry.horizontal(base.getYaw());
        Fx.Particle spec = new Fx.Particle("DUST", color, heavy ? 1.9f : 1.6f, Fx.Shape.SLASH, Fx.At.CASTER,
                radius, angle, 0, 0, 0, 24, 1, 0, 0, 1.05);
        draw(spec, base, flat, 0);
        // white-hot core arc through the middle of the band
        Location at = base.clone().add(0, 1.1, 0);
        List<Player> viewers = viewers(base.getWorld(), at.getX(), at.getY(), at.getZ());
        Fx.Particle core = new Fx.Particle("SWEEP_ATTACK", null, 1f, Fx.Shape.ARC, Fx.At.CASTER,
                radius * 0.92, angle * 0.8, 0, 0, 0, 6, 1, 0, 0, 1.1);
        points(viewers, Particle.SWEEP_ATTACK, null, at,
                ShapePoints.arc(radius * 0.92, angle * 0.8, 5, flat), core, "physical", new Budget());
        if (heavy) {
            Fx.Particle wave = new Fx.Particle("DUST", color, 1.5f, Fx.Shape.WAVE, Fx.At.CASTER,
                    radius * 0.95, 0, 0, 0, 0, 24, 1, 0, 0, GROUND_LIFT);
            draw(wave, base, flat, 0);
        }
    }

    /** Impact flash at a point: burst, shards, a small ground ring and a full-bright core. */
    public void impact(Location at, String color, double scale) {
        if (at.getWorld() == null) return;
        List<Player> viewers = viewers(at.getWorld(), at.getX(), at.getY(), at.getZ());
        if (viewers.isEmpty()) return;
        Budget budget = new Budget();
        Fx.Particle spec = new Fx.Particle("DUST", color, 1.6f, Fx.Shape.BURST, Fx.At.ORIGIN,
                0, 0, 0, 0, 0, 1, 12, 0.3, 0.04, 0);
        spawn(viewers, Particle.CRIT, null, at.getX(), at.getY(), at.getZ(),
                (int) Math.round(10 * scale), 0.35 * scale, spec, budget);
        glowBurst(viewers, at, color, (int) Math.round(8 * scale), 0.3 * scale, budget);
        if (scale >= 0.7) {
            Location ground = at.clone();
            ground.setY(Math.floor(at.getY()) + GROUND_LIFT);
            points(viewers, Particle.DUST, data(Particle.DUST, color, 1.5f), ground,
                    ShapePoints.ring(0.65 * scale, 14), spec, color, budget);
        }
    }

    /** One full-bright trail mote (arrow / bolt cores that must read at night). */
    public void glowMote(Location at, String color, int lifeTicks) {
        if (at.getWorld() == null) return;
        List<Player> viewers = viewers(at.getWorld(), at.getX(), at.getY(), at.getZ());
        Budget budget = new Budget();
        glowPoints(viewers, at, List.of(new Vector()), color, lifeTicks, budget);
    }

    // ------------------------------------------------------------------ ring / trail / link

    /** Draws a ring of explicit radius (telegraphs, zone edges): rim, inner ring and compass ticks. */
    public void ring(Fx.Particle spec, Location center, double radius) {
        if (spec == null || center.getWorld() == null) return;
        Particle type = particle(spec.particle());
        if (type == null) return;
        Location at = center.clone().add(0, spec.y(), 0);
        List<Player> viewers = viewers(center.getWorld(), at.getX(), at.getY(), at.getZ());
        if (viewers.isEmpty()) return;
        Budget budget = new Budget();
        String glow = glowColor(spec);
        points(viewers, type, data(type, spec.color(), effSize(spec)), at,
                ShapePoints.ring(radius, outlinePoints(2 * Math.PI * radius, 0)), spec, glow, budget);
        points(viewers, type, data(type, spec.color(), effSize(spec) * 0.8f), at,
                ShapePoints.ring(radius * 0.85, outlinePoints(2 * Math.PI * radius * 0.85, 0) / 2 + 6), spec, glow, budget);
        points(viewers, type, data(type, spec.color(), effSize(spec)), at,
                ShapePoints.ringTicks(radius, 12, Math.min(0.45, radius * 0.14)), spec, glow, budget);
    }

    /** One particle step of a trail at {@code at}, with a full-bright core mote. */
    public void trail(Fx.Particle spec, Location at) {
        if (spec == null || at.getWorld() == null) return;
        Particle type = particle(spec.particle());
        if (type == null) return;
        Location l = at.clone().add(0, spec.y(), 0);
        List<Player> viewers = viewers(at.getWorld(), l.getX(), l.getY(), l.getZ());
        if (viewers.isEmpty()) return;
        Budget budget = new Budget();
        int n = Math.max(2, spec.count());
        spawn(viewers, type, data(type, spec.color(), Math.max(1.0f, effSize(spec) * 0.8f)),
                l.getX(), l.getY(), l.getZ(), n, Math.max(spec.spread(), 0.04), spec, budget);
        String glow = glowColor(spec);
        if (glow != null && type != Particle.TRAIL) {
            glowBurst(viewers, l, glow, 2, 0.05, budget);
        }
    }

    /** Line of particles between two points (chain links, beams): two strands plus a bright core. */
    public void link(Fx.Particle spec, Location from, Location to) {
        link(spec, from, to, 0);
    }

    /** Line of particles between two points, leaving out the first {@code skip} blocks from {@code from}. */
    public void link(Fx.Particle spec, Location from, Location to, double skip) {
        if (spec == null || from.getWorld() == null || !from.getWorld().equals(to.getWorld())) return;
        Vector d = to.toVector().subtract(from.toVector());
        double len = d.length();
        if (len < 1e-3) return;
        Particle type = particle(spec.particle());
        if (type == null) return;
        Object data = data(type, spec.color(), effSize(spec));
        World w = from.getWorld();
        List<Player> viewers = viewers(w, (from.getX() + to.getX()) / 2, (from.getY() + to.getY()) / 2, (from.getZ() + to.getZ()) / 2);
        if (viewers.isEmpty()) return;
        Budget budget = new Budget();
        String glow = glowColor(spec);
        int pts = Math.clamp((int) Math.round(len * 5), 3, 150);
        Vector dir = d.clone().multiply(1.0 / len);
        Vector side = new Vector(-dir.getZ(), 0, dir.getX());
        if (side.lengthSquared() < 1e-6) side = new Vector(1, 0, 0);
        side.normalize().multiply(0.13);
        double from0 = Math.min(skip, len * 0.5) / len;
        for (int i = 0; i <= pts; i++) {
            double f = (double) i / pts;
            if (f < from0) continue;
            Location l = from.clone().add(d.clone().multiply(f));
            if (spec.spread() > 0 && i > 0 && i < pts) {
                l.add((random.nextDouble() - 0.5) * spec.spread(), (random.nextDouble() - 0.5) * spec.spread(),
                        (random.nextDouble() - 0.5) * spec.spread());
            }
            spawn(viewers, type, data, l.getX(), l.getY(), l.getZ(), 1, 0, spec, budget);
            if (i % 2 == 0) {
                Location a = l.clone().add(side);
                Location b = l.clone().subtract(side);
                spawn(viewers, type, data(type, spec.color(), effSize(spec) * 0.8f), a.getX(), a.getY(), a.getZ(), 1, 0, spec, budget);
                spawn(viewers, type, data(type, spec.color(), effSize(spec) * 0.8f), b.getX(), b.getY(), b.getZ(), 1, 0, spec, budget);
            }
            if (glow != null && i % 3 == 0) glowBurst(viewers, l, glow, 1, 0.02, budget);
        }
        // crack flash at the far end (whip tip, chain bite)
        if (glow != null) glowBurst(viewers, to, glow, 6, 0.22, budget);
        spawn(viewers, Particle.CRIT, null, to.getX(), to.getY(), to.getZ(), 6, 0.2, spec, budget);
    }

    // ------------------------------------------------------------------ low level

    private void points(List<Player> viewers, Particle type, Object data, Location at, List<Vector> offsets,
                        Fx.Particle spec, String glow, Budget budget) {
        int per = Math.max(1, spec.count());
        double spread = spec.spread();
        List<Vector> glowPts = glow != null && type != Particle.TRAIL ? new ArrayList<>() : null;
        int i = 0;
        for (Vector o : offsets) {
            if (!budget.take(per)) break;
            spawnRaw(viewers, type, data, at.getX() + o.getX(), at.getY() + o.getY(), at.getZ() + o.getZ(), per, spread, spec);
            if (glowPts != null && i % 2 == 0) glowPts.add(o);
            i++;
        }
        if (glowPts != null && !glowPts.isEmpty()) {
            // full-bright cores on every other mote: dust alone disappears at night
            int life = type == Particle.DUST ? 16 : 12;
            glowPoints(viewers, at, glowPts, glow, life, budget);
        }
    }

    /** Cross-shaped sparkle of full-bright motes. */
    private void sparkle(List<Player> viewers, Location at, String glow, double arm, Budget budget) {
        if (glow == null) return;
        List<Vector> pts = new ArrayList<>();
        pts.add(new Vector());
        for (double s : new double[]{-arm, arm}) {
            pts.add(new Vector(s, 0, 0));
            pts.add(new Vector(0, s, 0));
            pts.add(new Vector(0, 0, s));
        }
        glowPoints(viewers, at, pts, glow, 12, budget);
    }

    private void glowBurst(List<Player> viewers, Location at, String color, int n, double spread, Budget budget) {
        List<Vector> pts = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            pts.add(new Vector((random.nextDouble() - 0.5) * 2 * spread,
                    (random.nextDouble() - 0.5) * 2 * spread,
                    (random.nextDouble() - 0.5) * 2 * spread));
        }
        glowPoints(viewers, at, pts, color, 14, budget);
    }

    /** Sends full-bright TRAIL motes at {@code at + offsets}. */
    private void glowPoints(List<Player> viewers, Location at, List<Vector> offsets, String color, int life, Budget budget) {
        Color c = Color.fromRGB(Text.color(color).value());
        for (Vector o : offsets) {
            if (!budget.take(1) || !windowTake(1)) return;
            double px = at.getX() + o.getX(), py = at.getY() + o.getY(), pz = at.getZ() + o.getZ();
            for (Player viewer : viewers) {
                Location eye = viewer.getEyeLocation();
                if (tooCloseToEyes(px - eye.getX(), py - eye.getY(), pz - eye.getZ())) continue;
                Location l = new Location(viewer.getWorld(), px, py, pz);
                // the target must differ from the spawn point: a trail mote dies on arrival, so a
                // same-location target made every glow core vanish the tick it spawned. Aim it a
                // little above the spawn so it drifts up over its full life like a rising ember.
                Location target = new Location(viewer.getWorld(), px, py + 0.45, pz);
                viewer.spawnParticle(Particle.TRAIL, l, 1, 0, 0, 0, 0, new Particle.Trail(target, c, life), false);
            }
        }
    }

    /** Rolling window cap; returns false when this window is saturated. */
    private boolean windowTake(int n) {
        long now = System.currentTimeMillis();
        if (now - windowStart >= WINDOW_MS) {
            windowStart = now;
            windowCount = 0;
        }
        if (windowCount + n > MAX_PARTICLES_PER_WINDOW) return false;
        windowCount += n;
        return true;
    }

    /** Default life of a {@code TRAIL} mote (ticks) when the spec gives no {@code speed}. */
    static final int TRAIL_TICKS = 14;

    private void spawn(List<Player> viewers, Particle type, Object data, double x, double y, double z, int n,
                       double spread, Fx.Particle spec, Budget budget) {
        if (!budget.take(n)) return;
        spawnRaw(viewers, type, data, x, y, z, n, spread, spec);
    }

    /**
     * Spawns {@code n} particles at a point. {@code TRAIL} motes carry their own data (a target and a life), so each is
     * sent on its own and held in place: full-bright, they are the night-readable counterpart of {@code DUST}.
     */
    private void spawnRaw(List<Player> viewers, Particle type, Object data, double x, double y, double z, int n,
                          double spread, Fx.Particle spec) {
        if (viewers.isEmpty() || n <= 0 || !windowTake(n)) return;
        if (type == Particle.TRAIL) {
            Color c = Color.fromRGB(Text.color(spec.color() == null ? "secondary" : spec.color()).value());
            int life = spec.speed() > 0 ? Math.max(2, (int) Math.round(spec.speed() * 20)) : TRAIL_TICKS;
            for (int i = 0; i < n; i++) {
                double px = x, py = y, pz = z;
                if (spread > 0) {
                    px += (random.nextDouble() - 0.5) * 2 * spread;
                    py += (random.nextDouble() - 0.5) * 2 * spread;
                    pz += (random.nextDouble() - 0.5) * 2 * spread;
                }
                for (Player viewer : viewers) {
                    Location eye = viewer.getEyeLocation();
                    if (tooCloseToEyes(px - eye.getX(), py - eye.getY(), pz - eye.getZ())) continue;
                    Location l = new Location(viewer.getWorld(), px, py, pz);
                    Location target = new Location(viewer.getWorld(), px, py + 0.45, pz);
                    viewer.spawnParticle(type, l, 1, 0, 0, 0, 0, new Particle.Trail(target, c, life), false);
                }
            }
            return;
        }
        for (Player viewer : viewers) {
            Location eye = viewer.getEyeLocation();
            if (tooCloseToEyes(x - eye.getX(), y - eye.getY(), z - eye.getZ())) continue;
            viewer.spawnParticle(type, x, y, z, n, spread, spread, spread, spec.speed(), data, false);
        }
    }

    public void sound(Fx.Sound spec, SkillContext ctx) {
        if (spec == null) return;
        sound(spec, anchor(spec.at(), ctx));
    }

    public void sound(Fx.Sound spec, Location at) {
        if (spec == null || at.getWorld() == null) return;
        at.getWorld().playSound(at, spec.key(), SoundCategory.PLAYERS, spec.volume(), spec.pitch());
    }

    /**
     * Burst on an affected entity: the spec's particles, a sweep flash, outward shards, a small ground
     * ring at its feet and a full-bright core, so a hit lands visibly even in a crowd.
     */
    public void hit(Fx.Hit spec, LivingEntity e) {
        if (spec == null || !e.isValid()) return;
        Particle type = particle(spec.particle());
        if (type == null) return;
        BoundingBox box = e.getBoundingBox();
        if (spec.flash() != null) {
            Location c = box.getCenter().toLocation(e.getWorld());
            play(spec.flash(), c, null, null);
            List<Player> seen = viewers(e.getWorld(), c.getX(), c.getY(), c.getZ());
            if (spec.count() > 0 && !seen.isEmpty()) spawn(seen, type, data(type, spec.color(), 1f), c.getX(), c.getY(), c.getZ(), spec.count(),
                    box.getWidthX() * 0.3, new Fx.Particle(spec.particle(), spec.color(), 1f, Fx.Shape.BURST, Fx.At.PRIMARY,
                            0, 0, 0, 0, 0, 1, spec.count(), 0.25, 0.25, 0), new Budget());
            return;
        }
        Location c = box.getCenter().toLocation(e.getWorld());
        List<Player> viewers = viewers(e.getWorld(), c.getX(), c.getY(), c.getZ());
        if (viewers.isEmpty()) return;
        Budget budget = new Budget();
        Fx.Particle asSpec = new Fx.Particle(spec.particle(), spec.color(), 1.4f, Fx.Shape.BURST, Fx.At.PRIMARY,
                0, 0, 0, 0, 0, 1, spec.count(), 0.3, 0.03, 0);
        int n = Math.min(60, (int) Math.round(spec.count() * 1.6));
        if (type == Particle.TRAIL) {
            glowBurst(viewers, c, spec.color() == null ? "secondary" : spec.color(), n, box.getWidthX() * 0.4, budget);
        } else {
            spawn(viewers, type, data(type, spec.color(), 1.5f), c.getX(), c.getY(), c.getZ(), n,
                    Math.max(box.getWidthX(), box.getWidthZ()) * 0.38, asSpec, budget);
            // vertical spread so tall mobs flash along the body, not only at the centre
            spawn(viewers, type, data(type, spec.color(), 1.3f), c.getX(), c.getY(), c.getZ(),
                    Math.max(3, n / 2), box.getHeight() * 0.32, asSpec, budget);
        }
        if (type != Particle.SWEEP_ATTACK) {
            spawn(viewers, Particle.SWEEP_ATTACK, null, c.getX(), c.getY(), c.getZ(), 1, 0.05, asSpec, budget);
        }
        String glow = spec.color() != null ? spec.color() : GLOW_COLOR.get(spec.particle());
        if (glow != null) {
            glowBurst(viewers, c, glow, 7, Math.max(box.getWidthX(), box.getWidthZ()) * 0.45, budget);
            Location feet = e.getLocation().add(0, GROUND_LIFT, 0);
            double r = Math.clamp(Math.max(box.getWidthX(), box.getWidthZ()) * 0.75, 0.45, 1.6);
            points(viewers, Particle.DUST, data(Particle.DUST, glow, 1.4f), feet,
                    ShapePoints.ring(r, outlinePoints(2 * Math.PI * r, 0)), asSpec, glow, budget);
            later(2, () -> {
                if (!e.isValid()) return;
                Location f2 = e.getLocation().add(0, GROUND_LIFT, 0);
                List<Player> v = viewers(f2.getWorld(), f2.getX(), f2.getY(), f2.getZ());
                points(v, Particle.DUST, data(Particle.DUST, glow, 1.3f), f2,
                        ShapePoints.ring(r * 1.35, outlinePoints(2 * Math.PI * r * 1.35, 0) / 2 + 6),
                        asSpec, glow, new Budget());
            });
        }
    }

    // ------------------------------------------------------------------ displays

    /** Spawns a non-persistent item display for a projectile or zone. */
    public ItemDisplay display(Fx.Display spec, Location at) {
        if (spec == null || at.getWorld() == null) return null;
        Material mat = Material.matchMaterial(spec.material());
        if (mat == null || !mat.isItem()) mat = Material.AMETHYST_SHARD;
        var stack = ItemBuilder.of(mat).model(PackModels.pick(spec.model(), null)).hideTooltip().build();
        Location loc = at.clone().add(0, spec.height(), 0);
        return at.getWorld().spawn(loc, ItemDisplay.class, d -> {
            d.setPersistent(false);
            d.getPersistentDataContainer().set(DISPLAY_KEY, PersistentDataType.BYTE, (byte) 1);
            d.getPersistentDataContainer().set(Keys.TRANSIENT, PersistentDataType.BYTE, (byte) 1);
            d.setItemStack(stack);
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            d.setBillboard(spec.spin() ? Display.Billboard.FIXED : Display.Billboard.CENTER);
            d.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(), new Vector3f(spec.scale()), new AxisAngle4f()));
            d.setTeleportDuration(2);
            d.setInterpolationDuration(2);
            d.setViewRange(1.5f);
            d.setBrightness(new Display.Brightness(15, 15));
        });
    }

    /** Most drawn effects alive at once; further ones are skipped (their hits still count). */
    static final int MAX_BOOKS = 160;
    private int books;

    /**
     * Plays a drawn effect: one display whose picture is swapped every {@code hold} ticks. {@code dir} is the aim
     * (null for billboards); {@code follow} books stay on {@code caster} while they play.
     */
    public void play(Fx.Book b, Location anchor, Vector dir, Player caster) {
        if (b.delay() > 0) {
            later(b.delay(), () -> {
                if (caster == null || caster.isOnline() && !caster.isDead()) {
                    start(b, b.follow() && caster != null ? caster.getLocation() : anchor, dir, caster);
                }
            });
        } else {
            start(b, anchor, dir, caster);
        }
    }

    private void start(Fx.Book b, Location anchor, Vector dir, Player caster) {
        World w = anchor.getWorld();
        if (w == null || books >= MAX_BOOKS || viewers(w, anchor.getX(), anchor.getY(), anchor.getZ()).isEmpty()) return;
        Vector flat = dir == null ? new Vector(0, 0, 1) : Geometry.flatten(dir);
        if (flat.lengthSquared() < 1e-6) flat = caster == null ? new Vector(0, 0, 1) : Geometry.horizontal(caster.getLocation().getYaw());
        // a billboard is brought towards the viewer instead, out of the body it marks
        Vector shift = flat.clone().multiply(b.billboard() ? 0 : b.forward()).setY(b.y());
        Vector3f near = new Vector3f(0, 0, b.billboard() ? (float) b.forward() : 0);
        Location at = anchor.clone().add(shift);
        at.setDirection(flat);
        double pitch = b.pitch();
        if (b.aim() > 0 && dir != null) pitch -= b.aim() * Math.toDegrees(Math.asin(Math.clamp(dir.clone().normalize().getY(), -1, 1)));
        org.joml.Quaternionf turn = new org.joml.Quaternionf().rotateX((float) Math.toRadians(pitch))
                .rotateZ((float) Math.toRadians(b.billboard() ? random.nextDouble(-22, 22) : b.roll()))
                .rotateY((float) Math.toRadians(b.turn()));
        ItemDisplay d = w.spawn(at, ItemDisplay.class, e -> {
            e.setPersistent(false);
            e.getPersistentDataContainer().set(DISPLAY_KEY, PersistentDataType.BYTE, (byte) 1);
            e.getPersistentDataContainer().set(Keys.TRANSIENT, PersistentDataType.BYTE, (byte) 1);
            e.setItemStack(frame(b, 0));
            e.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            e.setBillboard(b.billboard() ? Display.Billboard.CENTER : Display.Billboard.FIXED);
            e.setTransformation(new Transformation(near, turn, new Vector3f(b.scale()), new org.joml.Quaternionf()));
            e.setTeleportDuration(1);
            e.setInterpolationDuration(0);
            e.setBrightness(new Display.Brightness(15, 15));
        });
        books++;
        step(b, d, 1, b.follow() ? caster : null, shift);
    }

    private void step(Fx.Book b, ItemDisplay d, int tick, Player follow, Vector shift) {
        boolean queued = frames.size() <= 3000;
        if (!queued) {
            books--;
            d.remove();
            return;
        }
        later(1, () -> {
            if (!d.isValid() || tick >= b.frames() * b.hold()) {
                books--;
                d.remove();
                return;
            }
            if (follow != null && follow.isOnline() && follow.getWorld().equals(d.getWorld())) {
                Location to = follow.getLocation().add(shift);
                to.setYaw(d.getYaw());
                to.setPitch(d.getPitch());
                if (to.distanceSquared(d.getLocation()) > 1e-4) d.teleport(to);
            }
            if (tick % b.hold() == 0) d.setItemStack(frame(b, tick / b.hold()));
            step(b, d, tick + 1, follow, shift);
        });
    }

    private static org.bukkit.inventory.ItemStack frame(Fx.Book b, int i) {
        return ItemBuilder.of(Material.GLASS_PANE).model(PackModels.pick(b.model(i), null)).hideTooltip().build();
    }

    /** See {@link gg.resona.clazz.skill.SkillAction.Rubble}. */
    void rubble(gg.resona.clazz.skill.SkillAction.Rubble r, Location from, Vector dir) {
        World w = from.getWorld();
        if (w == null || books >= MAX_BOOKS || viewers(w, from.getX(), from.getY(), from.getZ()).isEmpty()) return;
        Vector flat = Geometry.flatten(dir);
        if (flat.lengthSquared() < 1e-6) flat = Geometry.horizontal(from.getYaw());
        double base = Math.atan2(flat.getZ(), flat.getX());
        int rows = r.count() <= 4 ? 1 : 3;
        for (int i = 0; i < r.count(); i++) {
            int row = i % rows;
            int inRow = (r.count() + rows - 1 - row) / rows;
            double side = inRow <= 1 ? 0 : (double) (i / rows) / (inRow - 1) - 0.5;
            double a = base + Math.toRadians(r.angle() * 0.86 * side + random.nextDouble(-7, 7));
            double dist = r.radius() * (rows == 1 ? 0.75 : 0.42 + 0.25 * row) + random.nextDouble(-0.2, 0.2);
            Location at = ground(from.clone().add(Math.cos(a) * dist, 0, Math.sin(a) * dist));
            if (at == null) continue;
            org.bukkit.block.data.BlockData block = at.clone().subtract(0, 0.5, 0).getBlock().getBlockData();
            float size = (float) (0.42 + 0.16 * row + random.nextDouble(0.12));
            // leaning outward, as if pushed up from below
            org.joml.Quaternionf lean = new org.joml.Quaternionf()
                    .rotateY((float) (Math.PI / 2 - a)).rotateX((float) Math.toRadians(random.nextDouble(24, 46)))
                    .rotateY((float) random.nextDouble(-0.5, 0.5));
            later(1 + row * 2, () -> piece(w, at, block, lean, size, r.ticks()));
        }
    }

    private void piece(World w, Location at, org.bukkit.block.data.BlockData block, org.joml.Quaternionf lean, float size, int ticks) {
        Vector3f half = lean.transform(new Vector3f(-size / 2, -size / 2, -size / 2));
        Transformation down = new Transformation(new Vector3f(half).add(0, -size * 0.95f, 0), lean, new Vector3f(size), new org.joml.Quaternionf());
        Transformation up = new Transformation(new Vector3f(half).add(0, size * 0.18f, 0), lean, new Vector3f(size), new org.joml.Quaternionf());
        org.bukkit.entity.BlockDisplay d = w.spawn(at, org.bukkit.entity.BlockDisplay.class, e -> {
            e.setPersistent(false);
            e.getPersistentDataContainer().set(DISPLAY_KEY, PersistentDataType.BYTE, (byte) 1);
            e.getPersistentDataContainer().set(Keys.TRANSIENT, PersistentDataType.BYTE, (byte) 1);
            e.setBlock(block);
            e.setTransformation(down);
        });
        books++;
        // turf particles are untinted grey; the soil under it is what flies up
        var dust = block.getMaterial() == Material.GRASS_BLOCK ? Material.DIRT.createBlockData() : block;
        w.spawnParticle(Particle.BLOCK, at, 4, 0.2, 0.1, 0.2, 0, dust);
        later(1, () -> move(d, up, 2));
        later(ticks, () -> move(d, down, 6));
        later(ticks + 7, () -> {
            books--;
            d.remove();
        });
    }

    private static void move(Display d, Transformation to, int ticks) {
        if (!d.isValid()) return;
        d.setInterpolationDelay(0);
        d.setInterpolationDuration(ticks);
        d.setTransformation(to);
    }

    /** Top of the ground within 1.5 blocks above or below, null over a drop or inside a wall. */
    private static Location ground(Location l) {
        Location top = l.clone().add(0, 1.5, 0);
        if (!top.getBlock().isPassable()) return null;
        var hit = l.getWorld().rayTraceBlocks(top, new Vector(0, -1, 0), 3, org.bukkit.FluidCollisionMode.NEVER, true);
        return hit == null ? null : hit.getHitPosition().toLocation(l.getWorld());
    }

    /** Moves a display, rotating spinning ones about Y. */
    public static void moveDisplay(ItemDisplay d, Location to, Fx.Display spec, long age, Vector facing) {
        if (d == null || !d.isValid()) return;
        Location l = to.clone().add(0, spec.height(), 0);
        if (facing != null && facing.lengthSquared() > 1e-6) l.setDirection(facing);
        d.teleport(l);
        if (spec.spin()) {
            float angle = (float) Math.toRadians((age * 18) % 360);
            d.setInterpolationDelay(0);
            d.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(angle, 0, 1, 0), new Vector3f(spec.scale()),
                    new AxisAngle4f()));
        }
    }

    /** Interpolates a display to a scale, height offset and Y rotation (degrees) over {@code ticks}. */
    public static void animate(ItemDisplay d, int ticks, float scale, double rise, float spinDegrees) {
        if (d == null || !d.isValid()) return;
        d.setInterpolationDelay(0);
        d.setInterpolationDuration(Math.max(1, ticks));
        d.setTransformation(new Transformation(new Vector3f(0, (float) rise, 0),
                new AxisAngle4f((float) Math.toRadians(spinDegrees), 0, 1, 0), new Vector3f(Math.max(0.01f, scale)),
                new AxisAngle4f()));
    }

    public static boolean isSkillDisplay(Entity e) {
        return e instanceof ItemDisplay && e.getPersistentDataContainer().has(DISPLAY_KEY, PersistentDataType.BYTE);
    }

    // ------------------------------------------------------------------ data

    private Particle particle(String name) {
        return particleCache.computeIfAbsent(name, n -> {
            try {
                return Particle.valueOf(n);
            } catch (IllegalArgumentException e) {
                return null;
            }
        });
    }

    private Object data(Particle type, String color, float size) {
        Class<?> t = type.getDataType();
        if (t == Void.class) return null;
        String key = type.name() + '|' + color + '|' + size;
        return dataCache.computeIfAbsent(key, k -> {
            TextColor tc = Text.color(color == null ? "secondary" : color);
            Color c = Color.fromRGB(tc.value());
            if (t == Particle.DustOptions.class) return new Particle.DustOptions(c, Math.max(0.2f, size));
            if (t == Color.class) return c;
            return null;
        });
    }
}
