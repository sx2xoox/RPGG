package gg.resona.mob.ability;

import gg.resona.core.util.Keys;
import gg.resona.mob.model.EquipSpec;
import gg.resona.mob.model.Gait;
import gg.resona.mob.model.ProjectileKind;
import gg.resona.mob.runtime.ActiveMob;
import gg.resona.mob.runtime.MobFactory;
import gg.resona.mob.runtime.MobRuntime;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Snowball;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Mob projectiles. Arrows and snowballs are real vanilla projectiles tagged in memory: their hit is cancelled and
 * replaced by the strike. Orbs are simulated (ray-cast each tick) and drawn with an item display (pack model when
 * present) plus an element-colored trail, so they never collide with vanilla physics or other plugins.
 */
public final class Projectiles {

    /** Upper bound of simulated orbs; older ones fizzle first. */
    public static final int MAX_ORBS = 256;
    private static final int ORB_LIFE = 60;

    private final MobRuntime rt;
    private final MobFactory factory;
    private final Map<UUID, Strike> tagged = new HashMap<>();
    private final List<Orb> orbs = new ArrayList<>();
    /** True while a mob launches a vanilla projectile through us (the launch guard lets it through). */
    private boolean launching;

    private static final class Orb {
        final Strike strike;
        final Location pos;
        final Vector vel;
        final ItemDisplay display;
        int life = ORB_LIFE;

        Orb(Strike strike, Location pos, Vector vel, ItemDisplay display) {
            this.strike = strike;
            this.pos = pos;
            this.vel = vel;
            this.display = display;
        }
    }

    public Projectiles(MobRuntime rt, MobFactory factory) {
        this.rt = rt;
        this.factory = factory;
    }

    public boolean isLaunching() {
        return launching;
    }

    /** Fires one projectile from the mob's eyes along {@code dir} (normalized inside). */
    public void fire(ActiveMob m, ProjectileKind kind, Vector dir, double speed, Strike strike, String model) {
        if (dir.lengthSquared() < 1e-6) return;
        Vector v = dir.clone().normalize().multiply(Math.max(0.1, speed));
        switch (kind) {
            case ARROW, SNOWBALL -> {
                Class<? extends Projectile> type = kind == ProjectileKind.ARROW ? Arrow.class : Snowball.class;
                Projectile p;
                launching = true;
                try {
                    p = m.entity.launchProjectile(type, v);
                } finally {
                    launching = false;
                }
                if (!p.isValid()) return;
                p.setPersistent(false);
                p.getPersistentDataContainer().set(Keys.TRANSIENT, PersistentDataType.BYTE, (byte) 1);
                if (p instanceof AbstractArrow a) {
                    a.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
                    a.setDamage(0);
                    a.setCritical(false);
                }
                tagged.put(p.getUniqueId(), strike);
            }
            case ORB -> {
                if (orbs.size() >= MAX_ORBS) fizzle(orbs.removeFirst());
                Location from = m.entity.getEyeLocation().add(dir.clone().normalize().multiply(0.6));
                if (m.def.move() == Gait.GLIDE) from.add(0, m.entity.getHeight() * 0.13, 0); // out of the light in the ribs, not the belt
                orbs.add(new Orb(strike, from, v, display(from, model)));
                from.getWorld().playSound(from, Sound.ENTITY_BLAZE_SHOOT, 0.6f, 1.6f);
            }
        }
    }

    private ItemDisplay display(Location at, String model) {
        if (model == null || !rt.models.has(model)) return null;
        ItemStack item = factory.item(new EquipSpec("snowball", model, null, -1));
        if (item == null) return null;
        return at.getWorld().spawn(at, ItemDisplay.class, d -> {
            d.setPersistent(false);
            d.getPersistentDataContainer().set(Keys.TRANSIENT, PersistentDataType.BYTE, (byte) 1);
            d.setItemStack(item);
            d.setBillboard(Display.Billboard.CENTER);
            d.setBrightness(new Display.Brightness(15, 15));
            d.setTeleportDuration(1);
            d.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(), new Vector3f(0.6f, 0.6f, 0.6f), new AxisAngle4f()));
        });
    }

    /** The strike of a tagged vanilla projectile, removing the tag; null for foreign projectiles. */
    public Strike claim(Entity projectile) {
        return tagged.remove(projectile.getUniqueId());
    }

    public boolean isTagged(Entity projectile) {
        return tagged.containsKey(projectile.getUniqueId());
    }

    public void forget(UUID projectile) {
        tagged.remove(projectile);
    }

    /** Advances orbs one tick. */
    public void tick() {
        if (orbs.isEmpty()) return;
        Iterator<Orb> it = orbs.iterator();
        while (it.hasNext()) {
            Orb o = it.next();
            World w = o.pos.getWorld();
            if (w == null || --o.life <= 0 || o.strike.source().removed
                    || !w.isChunkLoaded(o.pos.getBlockX() >> 4, o.pos.getBlockZ() >> 4)) {
                fizzle(o);
                it.remove();
                continue;
            }
            double len = o.vel.length();
            Vector dir = o.vel.clone().multiply(1 / len);
            RayTraceResult block = w.rayTraceBlocks(o.pos, dir, len, FluidCollisionMode.NEVER, true);
            double travel = block == null ? len : block.getHitPosition().distance(o.pos.toVector());
            Player hit = null;
            double best = Double.MAX_VALUE;
            Location mid = o.pos.clone().add(dir.clone().multiply(travel / 2));
            for (Player p : w.getNearbyPlayers(mid, travel / 2 + 1.5)) {
                if (p.isDead() || p.getGameMode() == org.bukkit.GameMode.SPECTATOR
                        || p.getGameMode() == org.bukkit.GameMode.CREATIVE) continue;
                BoundingBox box = p.getBoundingBox().expand(0.25);
                RayTraceResult r = box.rayTrace(o.pos.toVector(), dir, travel);
                if (r == null) continue;
                double d = r.getHitPosition().distanceSquared(o.pos.toVector());
                if (d < best) {
                    best = d;
                    hit = p;
                }
            }
            if (hit != null) {
                o.strike.apply(rt, hit, o.pos);
                impact(o, hit.getLocation().add(0, 1, 0));
                it.remove();
                continue;
            }
            if (block != null) {
                impact(o, block.getHitPosition().toLocation(w));
                it.remove();
                continue;
            }
            o.pos.add(o.vel);
            if (o.display != null && o.display.isValid()) o.display.teleport(o.pos);
            Particle.DUST.builder().location(o.pos).count(2).offset(0.08, 0.08, 0.08)
                    .color(Telegraphs.color(o.strike.element()), 1.1f).receivers(48).spawn();
        }
    }

    private void impact(Orb o, Location at) {
        Particle.DUST.builder().location(at).count(10).offset(0.3, 0.3, 0.3)
                .color(Telegraphs.color(o.strike.element()), 1.3f).receivers(48).spawn();
        at.getWorld().playSound(at, Sound.ENTITY_GENERIC_EXTINGUISH_FIRE, 0.4f, 1.8f);
        if (o.display != null) o.display.remove();
    }

    private static void fizzle(Orb o) {
        if (o.display != null && o.display.isValid()) o.display.remove();
    }

    /** Removes every orb and forgets tags (disable/reload). */
    public void clear() {
        for (Orb o : orbs) fizzle(o);
        orbs.clear();
        for (UUID id : tagged.keySet()) {
            Entity e = org.bukkit.Bukkit.getEntity(id);
            if (e != null) e.remove();
        }
        tagged.clear();
    }

    public int orbCount() {
        return orbs.size();
    }
}
