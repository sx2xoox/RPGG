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
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Draws skill particles, sounds, hit bursts and item displays. Main thread only. */
public final class FxPlayer {

    /** Marks skill display entities so stray ones can be removed on chunk load. */
    public static final NamespacedKey DISPLAY_KEY = Keys.of("clazz_fx");
    /** Upper bound of particles spawned by one shaped draw. */
    private static final int MAX_PARTICLES_PER_DRAW = 360;

    private final Map<String, Object> dataCache = new HashMap<>();
    private final Map<String, Particle> particleCache = new HashMap<>();

    /** Anchor for {@link Fx.At}. */
    public static Location anchor(Fx.At at, SkillContext ctx) {
        return switch (at) {
            case CASTER -> ctx.caster().getLocation();
            case PRIMARY -> ctx.primary() != null && ctx.primary().isValid() ? ctx.primary().getLocation() : ctx.origin().clone();
            case ORIGIN -> ctx.origin().clone();
        };
    }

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
            link(spec, from, to);
            return;
        }
        Location base = anchor(spec.at(), ctx);
        Vector facing = ctx.direction();
        if (facing == null || facing.getX() * facing.getX() + facing.getZ() * facing.getZ() < 1e-6) {
            facing = Geometry.horizontal(ctx.caster().getLocation().getYaw());
        }
        draw(spec, base, facing);
    }

    /** Draws a particle spec centred on {@code base} (plus the spec's y offset) facing {@code facing}. */
    public void draw(Fx.Particle spec, Location base, Vector facing) {
        if (spec == null || base.getWorld() == null) return;
        Particle type = particle(spec.particle());
        if (type == null) return;
        Object data = data(type, spec.color(), spec.size());
        World w = base.getWorld();
        Location at = base.clone().add(0, spec.y(), 0);
        double spread = spec.spread();
        int count = spec.count();
        switch (spec.shape()) {
            case POINT -> w.spawnParticle(type, at, count, spread, spread, spread, spec.speed(), data, false);
            case BURST -> w.spawnParticle(type, at, Math.min(count, MAX_PARTICLES_PER_DRAW), spread, spread, spread, spec.speed(), data, false);
            case RING -> points(w, type, data, at, ShapePoints.ring(spec.radius(), spec.points()), spec);
            case ARC -> points(w, type, data, at, ShapePoints.arc(spec.radius(), spec.angle(), spec.points(), Geometry.flatten(facing)), spec);
            case LINE -> {
                Vector dir = Geometry.flatten(facing);
                List<Vector> line = ShapePoints.line(spec.length(), spec.points(), dir);
                if (spec.radius() > 0) {
                    // two rails radius to each side: the centre of a straight-ahead line sits behind the caster in the
                    // rear third-person camera, the edges of a wide strike do not
                    Vector side = new Vector(-dir.getZ(), 0, dir.getX()).multiply(spec.radius());
                    points(w, type, data, at.clone().add(side), line, spec);
                    points(w, type, data, at.clone().subtract(side), line, spec);
                } else {
                    points(w, type, data, at, line, spec);
                }
            }
            case SPIRAL -> points(w, type, data, at, ShapePoints.spiral(spec.radius(), spec.height(), spec.turns(), spec.points()), spec);
            case SPHERE -> points(w, type, data, at, ShapePoints.sphere(spec.radius(), spec.points()), spec);
            case LINK -> points(w, type, data, at, ShapePoints.line(spec.length(), spec.points(), Geometry.flatten(facing)), spec);
        }
    }

    /** Draws a ring of explicit radius (telegraphs, zone edges). */
    public void ring(Fx.Particle spec, Location center, double radius) {
        if (spec == null || center.getWorld() == null) return;
        Particle type = particle(spec.particle());
        if (type == null) return;
        Object data = data(type, spec.color(), spec.size());
        int points = Math.max(8, Math.min(MAX_PARTICLES_PER_DRAW, (int) Math.round(radius * 7)));
        points(center.getWorld(), type, data, center.clone().add(0, spec.y(), 0), ShapePoints.ring(radius, points), spec);
    }

    /** One particle step of a trail at {@code at}. */
    public void trail(Fx.Particle spec, Location at) {
        if (spec == null || at.getWorld() == null) return;
        Particle type = particle(spec.particle());
        if (type == null) return;
        at.getWorld().spawnParticle(type, at.clone().add(0, spec.y(), 0), spec.count(), spec.spread(), spec.spread(), spec.spread(),
                spec.speed(), data(type, spec.color(), spec.size()), false);
    }

    /** Line of particles between two points (chain links, beams). */
    public void link(Fx.Particle spec, Location from, Location to) {
        if (spec == null || from.getWorld() == null || !from.getWorld().equals(to.getWorld())) return;
        Vector d = to.toVector().subtract(from.toVector());
        double len = d.length();
        if (len < 1e-3) return;
        int pts = Math.clamp((int) Math.round(len * 4), 2, 120);
        Particle type = particle(spec.particle());
        if (type == null) return;
        Object data = data(type, spec.color(), spec.size());
        World w = from.getWorld();
        for (int i = 0; i <= pts; i++) {
            Location l = from.clone().add(d.clone().multiply((double) i / pts));
            // a slight sideways jitter makes lightning-like links
            if (spec.spread() > 0 && i > 0 && i < pts) {
                l.add((Math.random() - 0.5) * spec.spread(), (Math.random() - 0.5) * spec.spread(), (Math.random() - 0.5) * spec.spread());
            }
            w.spawnParticle(type, l, 1, 0, 0, 0, 0, data, false);
        }
    }

    private void points(World w, Particle type, Object data, Location at, List<Vector> offsets, Fx.Particle spec) {
        int per = Math.max(1, spec.count());
        int budget = MAX_PARTICLES_PER_DRAW;
        double spread = spec.spread();
        for (Vector o : offsets) {
            if (budget <= 0) break;
            int n = Math.min(per, budget);
            budget -= n;
            w.spawnParticle(type, at.getX() + o.getX(), at.getY() + o.getY(), at.getZ() + o.getZ(), n, spread, spread, spread,
                    spec.speed(), data, false);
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

    /** Burst on an affected entity. */
    public void hit(Fx.Hit spec, LivingEntity e) {
        if (spec == null || !e.isValid()) return;
        Particle type = particle(spec.particle());
        if (type == null) return;
        BoundingBox box = e.getBoundingBox();
        Location c = box.getCenter().toLocation(e.getWorld());
        e.getWorld().spawnParticle(type, c, spec.count(), box.getWidthX() * 0.35, box.getHeight() * 0.3, box.getWidthZ() * 0.35,
                0.02, data(type, spec.color(), 1.0f), false);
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
