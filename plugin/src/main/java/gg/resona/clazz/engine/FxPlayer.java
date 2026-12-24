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
import org.bukkit.inventory.ItemStack;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

/**
 * Shows skill effects. Everything with a shape is a drawn flipbook on an {@link ItemDisplay} ({@link #play}); content may
 * name the drawing itself or describe the effect as a particle spec, which {@link Sketch} turns into one. Native
 * particles remain only as a few petals, snowflakes or notes. Displays alive at once and particles per window are
 * capped, so mass combat stays inside client limits.
 */
public final class FxPlayer {

    /** Marks skill display entities so stray ones can be removed on chunk load. */
    public static final NamespacedKey DISPLAY_KEY = Keys.of("clazz_fx");
    /** Rolling cap of loose particles across every draw in one 50 ms window (mass-combat guard). */
    static final int MAX_PARTICLES_PER_WINDOW = 1200;
    private static final long WINDOW_MS = 50;

    private final Map<String, Object> dataCache = new HashMap<>();
    private final Map<String, Particle> particleCache = new HashMap<>();
    private final Map<String, ItemStack> stacks = new HashMap<>();
    private final SplittableRandom random = new SplittableRandom();

    private long windowStart;
    private int windowCount;
    private long fxTick;
    private boolean mirror;
    private final List<Frame> frames = new ArrayList<>();

    private record Frame(long at, Runnable run) {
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

    // ------------------------------------------------------------------ particle specs, drawn

    /** Draws a particle spec relative to the action context. */
    public void particles(Fx.Particle spec, SkillContext ctx) {
        if (spec == null) return;
        if (spec.shape() == Fx.Shape.LINK) {
            play(Sketch.of(spec, false).book(), ctx);
            return;
        }
        Vector facing = ctx.direction();
        if (facing == null || facing.getX() * facing.getX() + facing.getZ() * facing.getZ() < 1e-6) {
            facing = Geometry.horizontal(ctx.caster().getLocation().getYaw());
        }
        draw(spec, anchor(spec.at(), ctx), facing, ctx.caster());
    }

    /** Draws a particle spec centred on {@code base} facing {@code facing}. */
    public void draw(Fx.Particle spec, Location base, Vector facing) {
        draw(spec, base, facing, null);
    }

    private void draw(Fx.Particle spec, Location base, Vector facing, Player caster) {
        if (spec == null || base.getWorld() == null) return;
        Sketch.Plan plan = Sketch.of(spec, mirror = !mirror);
        auto(plan.book(), base, facing, caster);
        if (plan.scatter() != null) {
            double r = Math.max(0.35, spec.shape() == Fx.Shape.BURST ? spec.spread() : spec.radius() * 0.6);
            scatter(plan.scatter(), spec.color(), base.clone().add(0, spec.y(), 0), plan.count(), r);
        }
    }

    /** A few native particles around a point. */
    private void scatter(String name, String color, Location at, int n, double spread) {
        Particle type = particle(name);
        if (type == null) return;
        Object data = data(type, color, 1f);
        List<Player> viewers = viewers(at.getWorld(), at.getX(), at.getY(), at.getZ());
        if (viewers.isEmpty() || !windowTake(n)) return;
        for (Player viewer : viewers) {
            Location eye = viewer.getEyeLocation();
            if (spread < EYE_CLEARANCE && tooCloseToEyes(at.getX() - eye.getX(), at.getY() - eye.getY(), at.getZ() - eye.getZ())) continue;
            viewer.spawnParticle(type, at.getX(), at.getY() + 0.3, at.getZ(), n, spread, spread * 0.4, spread, 0.02, data, false);
        }
    }

    /** Drawings chosen by the engine are left out when the same one just played in the same place. */
    private record Recent(long tick, String name, double x, double y, double z, double scale, Location at, double reach) {
    }

    private final java.util.ArrayDeque<Recent> recent = new java.util.ArrayDeque<>();
    private static final int REPEAT_TICKS = 5;

    private boolean repeats(Fx.Book b, Location at) {
        while (!recent.isEmpty() && fxTick - recent.peekFirst().tick > REPEAT_TICKS) recent.pollFirst();
        for (Recent r : recent) {
            double dx = r.x - at.getX(), dy = r.y - at.getY(), dz = r.z - at.getZ();
            if (sameArt(r.name, b.name()) && dx * dx + dy * dy + dz * dz < 0.7 && Math.abs(r.scale - b.scale()) <= 0.3 * Math.max(r.scale, b.scale())) return true;
        }
        return false;
    }

    /** slash_a and slash_b are one drawing seen from either side; a cone and a ring both show the ground area. */
    static boolean sameArt(String a, String b) {
        String x = a.endsWith("_a") || a.endsWith("_b") ? a.substring(0, a.length() - 2) : a;
        String y = b.endsWith("_a") || b.endsWith("_b") ? b.substring(0, b.length() - 2) : b;
        return x.equals(y);
    }

    private void auto(Fx.Book b, Location anchor, Vector dir, Player caster) {
        if (b == null || anchor.getWorld() == null || repeats(b, anchor)) return;
        play(b, anchor, dir, caster);
    }

    /** Blocks a drawing covers from its pivot; 0 for marks that say nothing about an area. */
    private static double reach(Fx.Book b, Flipbook art) {
        Fx.Look k = b.look();
        if (k.length() > 0) return k.length();
        return art.flat() || art.arc() ? b.scale() + k.travel() : 0;
    }

    /** Whether a drawing about as large as the area was just shown there. */
    private boolean shown(Location center, double size) {
        for (Recent r : recent) {
            if (fxTick - r.tick > REPEAT_TICKS || r.reach < size * 0.7 || !center.getWorld().equals(r.at.getWorld())) continue;
            double ax = r.x - center.getX(), az = r.z - center.getZ(), bx = r.at.getX() - center.getX(), bz = r.at.getZ() - center.getZ();
            if (Math.min(ax * ax + az * az, bx * bx + bz * bz) < 2.5) return true;
        }
        return false;
    }

    /** Shows the judged area of an action that brings no drawing of its own (looked up a tick later, once those played). */
    public void areaTelegraph(Location center, Vector facing, gg.resona.clazz.skill.Selector sel, String color) {
        if (center.getWorld() == null || !sel.isArea()) return;
        Fx.Book b = Sketch.area(sel, color);
        double size = sel.shape() == gg.resona.clazz.skill.Selector.Shape.LINE ? sel.length() : sel.radius();
        if (b != null) later(1, () -> {
            if (!shown(center, size)) auto(b, center, facing, null);
        });
    }

    /** Round flash at a point (muzzles, bolts that end on nothing). */
    public void impact(Location at, String color, double scale) {
        play(Fx.Book.of("burst", color, scale).play(1, 0, false, true), at, null, null);
    }

    /** One step of a trail: the flying drawing carries its own tail, so only petals, snow and the like are left behind. */
    public void trail(Fx.Particle spec, Location at) {
        if (spec == null || at.getWorld() == null) return;
        Sketch.Plan plan = Sketch.of(spec, false);
        if (plan.scatter() != null && random.nextInt(2) == 0) scatter(plan.scatter(), spec.color(), at.clone().add(0, spec.y() - 0.3, 0), 1, 0.12);
    }

    /** Drawn line between two points (chain links, beams). */
    public void link(Fx.Particle spec, Location from, Location to) {
        if (spec == null) return;
        link(Sketch.link(Sketch.color(Sketch.name(spec), spec.color())), from, to);
    }

    public void link(Fx.Book b, Location from, Location to) {
        if (from.getWorld() == null || !from.getWorld().equals(to.getWorld())) return;
        Vector d = to.toVector().subtract(from.toVector());
        double len = d.length();
        if (len < 0.3) return;
        Fx.Look k = b.look();
        start(new Fx.Book(b.name(), b.frames(), b.hold(), b.scale(), 0, 0, 0, b.roll(), 0, 1, 0, false, false, b.at(),
                new Fx.Look(k.color(), k.wide(), k.tall(), len, k.stay(), k.grow(), 0, 0, 0, 0, false)), from, d, null);
    }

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

    public void sound(Fx.Sound spec, SkillContext ctx) {
        if (spec == null) return;
        sound(spec, anchor(spec.at(), ctx));
    }

    public void sound(Fx.Sound spec, Location at) {
        if (spec == null || at.getWorld() == null) return;
        at.getWorld().playSound(at, spec.key(), SoundCategory.PLAYERS, spec.volume(), spec.pitch());
    }

    /** Mark on an affected entity. */
    public void hit(Fx.Hit spec, LivingEntity e) {
        hit(spec, e, 0);
    }

    /** The hit's drawing, {@code delay} ticks from now (a whip's tip still on its way); on the spot where a body fell meanwhile. */
    void hit(Fx.Hit spec, LivingEntity e, int delay) {
        if (delay > 0) {
            if (spec == null) return;
            Location was = e.getLocation().add(0, e.getHeight() * 0.5, 0);
            later(delay, () -> {
                if (e.isValid()) hit(spec, e, 0);
                else if (spec.flash() != null) play(spec.flash(), was, null, null);
            });
            return;
        }
        if (spec == null || !e.isValid()) return;
        BoundingBox box = e.getBoundingBox();
        Location c = box.getCenter().toLocation(e.getWorld());
        if (spec.flash() != null) {
            play(spec.flash(), c, null, null);
            if (spec.count() > 0) scatter(spec.particle(), spec.color(), c, Math.min(spec.count(), Sketch.SCATTER_MAX), box.getWidthX() * 0.4);
            return;
        }
        auto(Sketch.hit(spec, Math.max(box.getWidthX() * 1.3, box.getHeight() * 0.62)), c, null, null);
        String n = spec.particle() == null ? "" : spec.particle().toUpperCase(java.util.Locale.ROOT);
        if (n.equals("HEART") || n.equals("NOTE") || n.equals("CHERRY_LEAVES") || n.equals("SNOWFLAKE")) {
            scatter(n, spec.color(), c, 4, box.getWidthX() * 0.5);
        }
    }

    // ------------------------------------------------------------------ displays

    /** Spawns a non-persistent item display for a projectile or zone. */
    public ItemDisplay display(Fx.Display spec, Location at) {
        return spec == null ? null : display(spec, at, spec.scale());
    }

    /** As {@link #display(Fx.Display, Location)}, but first seen at {@code scale}: the client gets the spawn state at once. */
    ItemDisplay display(Fx.Display spec, Location at, float scale) {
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
            d.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(), new Vector3f(scale), new AxisAngle4f()));
            d.setTeleportDuration(2);
            d.setInterpolationDuration(2);
            d.setViewRange(1.5f);
            d.setBrightness(new Display.Brightness(15, 15));
        });
    }

    /** Most drawn effects alive at once; further ones are skipped (their hits still count). */
    static final int MAX_BOOKS = 420;
    private int books;

    /** Plays a drawing where the action context puts it. */
    public void play(Fx.Book b, SkillContext ctx) {
        if (b == null) return;
        if (b.look().link()) {
            Player p = ctx.caster();
            Runnable run = () -> {
                LivingEntity t = ctx.primary();
                Location to = t != null && t.isValid() && t != p ? TargetFinder.center(t) : ctx.origin().clone().add(0, 1, 0);
                if (to.getWorld() == null || !to.getWorld().equals(p.getWorld())) return;
                Location from = hand(p, b.forward() > 0 ? b.forward() : 0.7, b.look().side() == 0 ? 0.35 : b.look().side());
                if (b.look().travel() > 0) send(b, from, to);
                else link(b, from, to);
            };
            if (b.delay() > 0) later(b.delay(), run);
            else run.run();
            return;
        }
        play(b, anchor(b.at(), ctx), ctx.direction(), ctx.caster());
    }

    /** {@code link} with {@code travel}: the drawing itself flies from the caster's hand to the target while it plays. */
    private void send(Fx.Book b, Location from, Location to) {
        Fx.Look k = b.look();
        ItemDisplay d = start(new Fx.Book(b.name(), b.frames(), b.hold(), b.scale(), 0, 0, 0, b.roll(), 0, 0, 0, false, b.billboard(), b.at(),
                new Fx.Look(k.color(), k.wide(), k.tall(), 0, k.stay(), k.grow(), 0, 0, 0, 0, false)), from, null, null);
        if (d == null) return;
        int life = Math.max(3, Flipbook.of(b.name()).life(b.hold(), k.stay()) - 2);
        later(1, () -> {
            if (!d.isValid()) return;
            d.setTeleportDuration(life);
            d.teleport(to.clone().setDirection(d.getLocation().getDirection()));
        });
    }

    /** Where a line leaves the caster: beside and a little ahead of the body, clear of the first-person camera. */
    static Location hand(Player p, double ahead, double side) {
        Vector f = Geometry.horizontal(p.getLocation().getYaw());
        return p.getLocation().add(f.getX() * ahead - f.getZ() * side, 1.05, f.getZ() * ahead + f.getX() * side);
    }

    /**
     * From where a drawing of {@code caster} starts (it stands beside the body, at the whip's tip) to {@code to}: a
     * line drawn parallel to the aim would miss what it hits.
     */
    static Vector converge(Player caster, Fx.Book b, Location to) {
        Vector f = Geometry.horizontal(caster.getLocation().getYaw());
        double ahead = b.forward() + b.look().ahead(), side = b.look().side();
        Location from = caster.getLocation().add(f.getX() * ahead - f.getZ() * side, b.y(), f.getZ() * ahead + f.getX() * side);
        return to.toVector().subtract(from.toVector());
    }

    /**
     * Plays a drawn effect: one display whose picture is swapped every {@code hold} ticks. {@code dir} is the aim
     * (null for billboards); {@code follow} books stay on {@code caster} while they play.
     */
    public void play(Fx.Book b, Location anchor, Vector dir, Player caster) {
        if (b == null) return;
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

    /** One playing drawing. */
    private static final class Playing {
        final Fx.Book b;
        final Flipbook art;
        final Quaternionf turn;
        final Vector3f size;
        final float near;
        final int frames;
        final int life;

        Playing(Fx.Book b, Flipbook art, Quaternionf turn, Vector3f size, float near) {
            this.b = b;
            this.art = art;
            this.turn = turn;
            this.size = size;
            this.near = near;
            this.frames = b.frames() > 0 ? Math.min(b.frames(), art.frames()) : art.frames();
            int all = art.life(b.hold(), b.look().stay());
            this.life = Math.max(1, b.frames() > 0 ? all - (art.frames() - frames) * b.hold() : all);
        }

        /** Pose at {@code f} (0..1) of its life. */
        Transformation at(float f) {
            Fx.Look k = b.look();
            float g = (float) (1 + (k.grow() - 1) * f);
            Vector3f move = new Vector3f(0, (float) (k.rise() * f), (float) (k.travel() * f) + near);
            // spin runs around the drawing's own axis: the vertical one, or the line of sight of a billboard
            float a = (float) Math.toRadians(k.spin() * f);
            Quaternionf q = b.billboard() ? new Quaternionf(turn).rotateZ(a) : new Quaternionf(turn).rotateY(a);
            return new Transformation(move, q, new Vector3f(size).mul(g), new Quaternionf());
        }
    }

    /** Longest step the client interpolates in one go (a turn of 180 degrees or more would go the short way). */
    private static final int MOVE_TICKS = 6;

    private ItemDisplay start(Fx.Book b, Location anchor, Vector dir, Player caster) {
        World w = anchor.getWorld();
        if (Flipbook.PAIRS.contains(b.name())) b = b.named(b.name() + ((mirror = !mirror) ? "_a" : "_b"), mirror ? b.roll() : -b.roll());
        Flipbook art = Flipbook.of(b.name());
        if (w == null || art == null || books >= MAX_BOOKS || viewers(w, anchor.getX(), anchor.getY(), anchor.getZ()).isEmpty()) return null;
        Vector flat = dir == null ? new Vector(0, 0, 1) : Geometry.flatten(dir);
        if (flat.lengthSquared() < 1e-6) flat = caster == null ? new Vector(0, 0, 1) : Geometry.horizontal(caster.getLocation().getYaw());
        Fx.Look k = b.look();
        // a billboard is brought towards the viewer instead, out of the body it marks
        Vector shift = flat.clone().multiply(b.billboard() ? 0 : b.forward()).setY(b.y())
                .add(new Vector(flat.getX() * k.ahead() - flat.getZ() * k.side(), 0, flat.getZ() * k.ahead() + flat.getX() * k.side()));
        Location at = anchor.clone().add(shift);
        at.setDirection(flat);
        double pitch = b.pitch();
        if (b.aim() > 0 && dir != null && dir.lengthSquared() > 1e-9) {
            pitch -= b.aim() * Math.toDegrees(Math.asin(Math.clamp(dir.clone().normalize().getY(), -1, 1)));
        }
        boolean scattered = b.billboard() && !art.loop() && !b.name().equals("bubble") && !b.name().equals("flare");
        Quaternionf turn = new Quaternionf().rotateX((float) Math.toRadians(pitch))
                .rotateZ((float) Math.toRadians(scattered ? random.nextDouble(-22, 22) : b.roll()))
                .rotateY((float) Math.toRadians(b.turn()));
        float s = b.scale();
        Vector3f size = new Vector3f((float) (s * k.wide()), (float) (s * k.tall()), k.length() > 0 ? (float) k.length() : s);
        Playing p = new Playing(b, art, turn, size, b.billboard() ? (float) b.forward() : 0);
        // a burst on the caster's own body fills their view and shows them nothing; everyone else sees it
        boolean blinding = caster != null && b.billboard() && !art.loop() && !b.name().equals("bubble")
                && caster.getWorld() == w && caster.getEyeLocation().distanceSquared(at) < 1;
        ItemDisplay d = spawn(at, stack(b.name(), 0, k.color()), p.at(0), b.billboard(), blinding ? caster : null);
        books++;
        recent.addLast(new Recent(fxTick, b.name(), anchor.getX(), anchor.getY(), anchor.getZ(), s, at, reach(b, art)));
        step(p, d, 1, b.follow() ? caster : null, shift);
        return d;
    }

    private ItemDisplay spawn(Location at, ItemStack stack, Transformation pose, boolean billboard) {
        return spawn(at, stack, pose, billboard, null);
    }

    private ItemDisplay spawn(Location at, ItemStack stack, Transformation pose, boolean billboard, Player hiddenFrom) {
        return at.getWorld().spawn(at, ItemDisplay.class, e -> {
            if (hiddenFrom != null) hiddenFrom.hideEntity(gg.resona.ResonaPlugin.get(), e);
            e.setPersistent(false);
            e.getPersistentDataContainer().set(DISPLAY_KEY, PersistentDataType.BYTE, (byte) 1);
            e.getPersistentDataContainer().set(Keys.TRANSIENT, PersistentDataType.BYTE, (byte) 1);
            e.setItemStack(stack);
            e.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            e.setBillboard(billboard ? Display.Billboard.CENTER : Display.Billboard.FIXED);
            e.setTransformation(pose);
            e.setTeleportDuration(1);
            e.setInterpolationDuration(0);
            e.setBrightness(new Display.Brightness(15, 15));
        });
    }

    private void step(Playing p, ItemDisplay d, int tick, Player follow, Vector shift) {
        if (frames.size() > 3000) {
            books--;
            d.remove();
            return;
        }
        later(1, () -> {
            if (!d.isValid() || tick >= p.life) {
                books--;
                d.remove();
                return;
            }
            Fx.Book b = p.b;
            if (follow != null && follow.isOnline() && follow.getWorld().equals(d.getWorld())) {
                Location to = follow.getLocation().add(shift);
                to.setYaw(d.getYaw());
                to.setPitch(d.getPitch());
                if (to.distanceSquared(d.getLocation()) > 1e-4) d.teleport(to);
            }
            if (b.look().moves() && (tick - 1) % MOVE_TICKS == 0) {
                move(d, p.at(Math.min(1f, (tick - 1 + MOVE_TICKS) / (float) p.life)), MOVE_TICKS);
            }
            int f = Math.min(p.frames - 1, p.art.frameAt(tick, b.hold(), b.look().stay()));
            if (f != Math.min(p.frames - 1, p.art.frameAt(tick - 1, b.hold(), b.look().stay()))) d.setItemStack(stack(b.name(), f, b.look().color()));
            step(p, d, tick + 1, follow, shift);
        });
    }

    /** The picture of one frame in one colour (cached; displays copy it). */
    private ItemStack stack(String name, int frame, String color) {
        return stacks.computeIfAbsent(name + '_' + frame + '|' + color, x -> {
            Tone t = Tone.of(color);
            ItemStack s = ItemBuilder.of(Material.GLASS_PANE).model(PackModels.pick("fx/slash/" + name + "_" + frame, null)).hideTooltip().build();
            s.setData(io.papermc.paper.datacomponent.DataComponentTypes.CUSTOM_MODEL_DATA, io.papermc.paper.datacomponent.item.CustomModelData
                    .customModelData().addColors(List.of(t.veil(), t.light())).build());
            return s;
        });
    }

    /** Lasting circle under an area; the caller removes it when the area ends early. */
    ItemDisplay sigil(String name, String color, Location center, double radius, int ticks) {
        Fx.Book b = Fx.Book.of(name, color, radius).place(0.07, 0, 0).play(2, 0, false, false)
                .with(Fx.Look.of(color).stay(Math.max(2, ticks - 8)).move(1, Math.min(ticks, 1200) * 0.6, 0, 0));
        return start(b, center, null, null);
    }

    /** Warning circle of something about to land: a still sigil and a ring that closes on its centre. */
    void warn(String name, String color, Location center, double radius, int ticks) {
        sigil(name, color, center, radius, ticks);
        start(Fx.Book.of("rim", color, radius).place(0.12, 0, 0).with(Fx.Look.of(color).stay(Math.max(1, ticks - 1)).move(0.08, 0, 0, 0)), center, null, null);
    }

    /** Seen end-on by its shooter, a drawing needs more size far out than beside them. */
    private static final float FLIGHT_SIZE = 1.35f;

    /** Drawing of a projectile in flight; {@link #fly} moves it and turns its pages. */
    ItemDisplay flight(Fx.Book b, Location at, Vector dir) {
        if (at.getWorld() == null || Flipbook.of(b.name()) == null) return null;
        Location l = at.clone();
        l.setDirection(dir);
        ItemDisplay d = spawn(l, stack(b.name(), 0, b.look().color()),
                new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(b.scale() * 0.45f), new Quaternionf()), false);   // full size at the eye it would cover the screen
        d.setTeleportDuration(2);
        return d;
    }

    void fly(ItemDisplay d, Fx.Book b, Location at, Vector dir, long age) {
        if (d == null || !d.isValid()) return;
        Location l = at.clone();
        if (dir.lengthSquared() > 1e-6) l.setDirection(dir);
        d.teleport(l);
        if (age == 2) scale(d, b.scale() * FLIGHT_SIZE, 4);
        if (age % b.hold() == 0) d.setItemStack(stack(b.name(), (int) (age / b.hold() % Flipbook.of(b.name()).frames()), b.look().color()));
    }

    /** A drawn dart that rides a vanilla arrow until it lands. */
    public void escort(Entity arrow, String color, double size, String drawing) {
        Fx.Book b = Sketch.flight(new Fx.Particle("DUST", color, 1, Fx.Shape.POINT, Fx.At.ORIGIN, 0, 0, 0, 0, 0, 1, 1, 0, 0, 0, 0), true, 0).sized(size);
        if (drawing != null) b = b.named(drawing, b.roll());
        ItemDisplay d = flight(b, arrow.getLocation(), arrow.getVelocity());
        if (d != null) escort(arrow, d, b, 1);
    }

    private void escort(Entity arrow, ItemDisplay d, Fx.Book b, int age) {
        later(1, () -> {
            if (!d.isValid()) return;
            if (!arrow.isValid() || arrow.isOnGround() || age > 60 || frames.size() > 2900) {
                d.remove();
                return;
            }
            fly(d, b, arrow.getLocation(), arrow.getVelocity(), age);
            escort(arrow, d, b, age + 1);
        });
    }

    /** See {@link gg.resona.clazz.skill.SkillAction.Rain}. */
    void rain(gg.resona.clazz.skill.SkillAction.Rain r, Location from, Vector dir) {
        for (int i = 0; i < r.count(); i++) {
            double a = random.nextDouble(Math.PI * 2), d = r.radius() * Math.sqrt(random.nextDouble());
            Location at = from.clone().add(Math.cos(a) * d, 0, Math.sin(a) * d);
            int wait = r.over() * i / r.count();
            if (wait > 0) later(wait, () -> play(r.book(), at, dir, null));
            else play(r.book(), at, dir, null);
        }
    }

    /** See {@link gg.resona.clazz.skill.SkillAction.Rubble}. */
    void rubble(gg.resona.clazz.skill.SkillAction.Rubble r, Location from, Vector dir) {
        World w = from.getWorld();
        if (w == null || books >= MAX_BOOKS || viewers(w, from.getX(), from.getY(), from.getZ()).isEmpty()) return;
        Vector flat = Geometry.flatten(dir);
        if (flat.lengthSquared() < 1e-6) flat = Geometry.horizontal(from.getYaw());
        double base = Math.atan2(flat.getZ(), flat.getX());
        int lanes = Math.max(1, r.lanes()), rows = (int) Math.ceil(r.count() / (double) lanes);
        for (int i = 0; i < r.count(); i++) {
            int row = i / lanes, lane = i % lanes;
            double side = r.angle() >= 360 ? (double) lane / lanes : lanes == 1 ? 0 : (double) lane / (lanes - 1) - 0.5;
            double a = base + Math.toRadians(r.angle() * side + random.nextDouble(-4, 4) + (r.angle() >= 360 && row % 2 == 1 ? 180.0 / lanes : 0));
            double f = rows == 1 ? 0.85 : 0.3 + 0.68 * row / (rows - 1);
            Location at = ground(from.clone().add(Math.cos(a) * r.radius() * f, 0, Math.sin(a) * r.radius() * f));
            if (at == null) continue;
            // taller towards the far end, leaning outward as if driven up from the cut
            float size = (float) (r.size() * (0.55 + 0.45 * f) * random.nextDouble(0.88, 1.14));
            Quaternionf lean = new Quaternionf().rotateY((float) (Math.PI / 2 - a)).rotateX((float) Math.toRadians(random.nextDouble(12, 26)))
                    .rotateY((float) random.nextDouble(-0.7, 0.7));
            later(1 + r.delay() + row * r.step(), () -> shard(at, r, lean, size));
        }
    }

    private void shard(Location at, gg.resona.clazz.skill.SkillAction.Rubble r, Quaternionf lean, float size) {
        if (books >= MAX_BOOKS || at.getWorld() == null) return;
        Location l = at.clone();
        l.setYaw(0);
        l.setPitch(0);
        // an item model's middle sits on the pivot: the shard stands on its own base there
        Transformation down = new Transformation(new Vector3f(0, -size * 1.45f, 0), lean, new Vector3f(size * 0.8f, size, size * 0.8f), new Quaternionf());
        Transformation up = new Transformation(new Vector3f(0, -0.05f, 0), lean, new Vector3f(size), new Quaternionf());
        ItemDisplay d = spawn(l, stack(r.art(), 0, r.color()), down, false);
        if (!r.art().equals("ice")) d.setBrightness(null);
        books++;
        if (r.art().equals("rock")) {
            var block = at.clone().subtract(0, 0.5, 0).getBlock().getBlockData();
            // turf particles are untinted grey; the soil under it is what flies up
            var dust = block.getMaterial() == Material.GRASS_BLOCK ? Material.DIRT.createBlockData() : block;
            if (!block.getMaterial().isAir() && windowTake(5)) at.getWorld().spawnParticle(Particle.BLOCK, at, 5, 0.25, 0.1, 0.25, 0, dust);
        }
        later(1, () -> move(d, up, 2));
        later(r.ticks(), () -> move(d, down, 7));
        later(r.ticks() + 8, () -> {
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

    /** Sets a display's size, growing into it over {@code ticks}. */
    static void scale(ItemDisplay d, float scale, int ticks) {
        if (!d.isValid()) return;
        d.setInterpolationDelay(0);
        d.setInterpolationDuration(ticks);
        d.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(), new Vector3f(scale), new AxisAngle4f()));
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
