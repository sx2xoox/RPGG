package gg.resona.clazz.engine;

import gg.resona.clazz.AllyRule;
import gg.resona.clazz.skill.Selector;
import gg.resona.combat.CombatService;
import gg.resona.combat.Combatant;
import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Tameable;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Relations (enemy / ally) and spatial target selection for skills. Main thread only.
 */
public final class TargetFinder {

    private final CombatService combat;
    private final List<AllyRule> allyRules = new CopyOnWriteArrayList<>();

    public TargetFinder(CombatService combat) {
        this.combat = combat;
    }

    public void addAllyRule(AllyRule rule) {
        allyRules.add(rule);
    }

    public void removeAllyRule(AllyRule rule) {
        allyRules.remove(rule);
    }

    // ------------------------------------------------------------------ relations

    /** A living, damageable entity the caster may harm. */
    public boolean isEnemy(Player caster, LivingEntity e) {
        if (e == null || e == caster || !e.isValid() || e.isDead() || e instanceof ArmorStand) return false;
        if (combat.isDying(e)) return false;
        Combatant target = combat.resolve(e);
        if (target == null) return false;
        if (e instanceof Player p) {
            if (p.getGameMode() == GameMode.SPECTATOR || p.getGameMode() == GameMode.CREATIVE) return false;
            if (isPartyAlly(caster, p)) return false;
            return combat.isPvpAllowed(caster, p);
        }
        if (e instanceof Tameable t && t.isTamed() && t.getOwnerUniqueId() != null) {
            Player owner = Bukkit.getPlayer(t.getOwnerUniqueId());
            if (owner == null || owner.equals(caster)) return false;
            return combat.isPvpAllowed(caster, owner) && !isPartyAlly(caster, owner);
        }
        return true;
    }

    /** The caster or a player with a loaded character the caster cannot harm (or a party member). */
    public boolean isAlly(Player caster, LivingEntity e) {
        if (e == caster) return true;
        if (!(e instanceof Player p) || !p.isValid() || p.isDead()) return false;
        if (p.getGameMode() == GameMode.SPECTATOR) return false;
        if (combat.player(p) == null || combat.isDying(p)) return false;
        return isPartyAlly(caster, p) || !combat.isPvpAllowed(caster, p);
    }

    private boolean isPartyAlly(Player caster, Player other) {
        for (AllyRule r : allyRules) {
            try {
                if (r.allied(caster, other)) return true;
            } catch (Exception ex) {
                Bukkit.getLogger().log(java.util.logging.Level.SEVERE, "Ally rule failed: " + r.getClass().getName(), ex);
            }
        }
        return false;
    }

    public boolean matches(Player caster, LivingEntity e, Selector.Who who, boolean includeSelf) {
        if (e == caster && !includeSelf) return false;
        return switch (who) {
            case ENEMIES -> isEnemy(caster, e);
            case ALLIES -> isAlly(caster, e);
            case ALL -> isEnemy(caster, e) || isAlly(caster, e);
        };
    }

    // ------------------------------------------------------------------ selection

    /** Entities affected by a selector, nearest to the selection centre first. */
    public List<LivingEntity> select(Selector sel, SkillContext ctx) {
        Player caster = ctx.caster();
        Selector.Who who = sel.who() == null ? Selector.Who.ENEMIES : sel.who();
        switch (sel.target()) {
            case SELF -> {
                return caster.isValid() && !caster.isDead() ? List.of(caster) : List.of();
            }
            case PRIMARY -> {
                LivingEntity p = ctx.primary();
                if (p == null || !p.isValid()) return List.of();
                if (!p.getWorld().equals(ctx.origin().getWorld())) return List.of();
                return matches(caster, p, who, sel.includeSelf()) ? List.of(p) : List.of();
            }
            default -> {
                return area(sel, who, ctx);
            }
        }
    }

    private List<LivingEntity> area(Selector sel, Selector.Who who, SkillContext ctx) {
        Player caster = ctx.caster();
        Location center = switch (sel.anchor()) {
            case CASTER -> caster.getLocation();
            case PRIMARY -> ctx.primary() != null && ctx.primary().isValid() ? ctx.primary().getLocation() : ctx.origin();
            case ORIGIN -> ctx.origin();
        };
        World world = center.getWorld();
        if (world == null || !world.equals(caster.getWorld())) return List.of();
        Vector dir = ctx.direction();
        // looking straight up or down leaves no horizontal facing: use the caster's body yaw instead
        if (dir == null || dir.getX() * dir.getX() + dir.getZ() * dir.getZ() < 1e-6) {
            dir = Geometry.horizontal(caster.getLocation().getYaw());
        }
        if (sel.shape() == Selector.Shape.CIRCLE && sel.offset() != 0) {
            center = offsetCenter(world, center, Geometry.flatten(dir), sel.offset());
        }
        Vector c = center.toVector();
        double reach = sel.reach() + 2;
        double height = Math.max(2.5, sel.radius() * 0.6);
        Vector lineStart = sel.anchor() == Selector.Anchor.CASTER ? caster.getLocation().add(0, 1.0, 0).toVector() : c.clone().add(new Vector(0, 0.5, 0));
        List<LivingEntity> out = new ArrayList<>();
        for (LivingEntity e : world.getNearbyLivingEntities(center, reach, reach, reach)) {
            if (!matches(caster, e, who, sel.includeSelf())) continue;
            BoundingBox box = e.getBoundingBox();
            double pad = Math.max(box.getWidthX(), box.getWidthZ()) / 2.0;
            Vector closestY = new Vector(box.getCenterX(), Math.clamp(c.getY(), box.getMinY(), box.getMaxY()), box.getCenterZ());
            boolean inside = switch (sel.shape()) {
                case CIRCLE -> Geometry.inCircle(c, closestY, sel.radius(), height, pad);
                case CONE -> Geometry.inCone(c, Geometry.flatten(dir), closestY, sel.radius(), sel.angle(), height, pad);
                case LINE -> Geometry.inFlatLine(lineStart,
                        dir, new Vector(box.getCenterX(), Math.clamp(lineStart.getY(), box.getMinY(), box.getMaxY()), box.getCenterZ()),
                        sel.length(), sel.width(), height, pad);
            };
            if (!inside) continue;
            if (sel.lineOfSight() && e != caster
                    && !visible(world, sel.shape() == Selector.Shape.LINE ? lineStart : c.clone().add(new Vector(0, 0.8, 0)), caster, box)) {
                continue;
            }
            out.add(e);
        }
        Vector ref = sel.shape() == Selector.Shape.LINE ? lineStart : c;
        out.sort(Comparator.comparingDouble(e -> e.getBoundingBox().getCenter().distanceSquared(ref)));
        return out.size() > sel.max() ? List.copyOf(out.subList(0, sel.max())) : out;
    }

    /**
     * Circle centre moved {@code offset} blocks along the flat direction, stopped short of the first wall
     * (checked at waist height) so a forward zone never lands behind a wall.
     */
    static Location offsetCenter(World world, Location center, Vector flatDir, double offset) {
        Vector dir = offset < 0 ? flatDir.clone().multiply(-1) : flatDir.clone();
        double dist = Math.abs(offset);
        Location from = center.clone().add(0, 1.0, 0);
        RayTraceResult r = world.rayTraceBlocks(from, dir, dist, FluidCollisionMode.NEVER, true);
        if (r != null) dist = Math.max(0, r.getHitPosition().distance(from.toVector()) - 0.3);
        return center.clone().add(dir.multiply(dist));
    }

    /**
     * Line of sight for an area hit: from the zone's own reference point or from the caster's eyes, to the target's
     * centre or upper body. A target standing on a ledge above the zone (2 blocks up) was blocked by the ledge's own
     * edge on the single low ray (snapback "raised 2": one of two hits) though the caster saw it plainly.
     */
    static boolean visible(World world, Vector ref, Player caster, BoundingBox box) {
        Vector mid = box.getCenter();
        Vector top = new Vector(mid.getX(), box.getMaxY() - Math.min(0.3, box.getHeight() / 4), mid.getZ());
        if (clearPath(world, ref, mid) || clearPath(world, ref, top)) return true;
        Vector eye = caster.getEyeLocation().toVector();
        return clearPath(world, eye, mid) || clearPath(world, eye, top);
    }

    /** No solid block between two points. */
    public static boolean clearPath(World world, Vector from, Vector to) {
        Vector d = to.clone().subtract(from);
        double len = d.length();
        if (len < 1e-3) return true;
        RayTraceResult r = world.rayTraceBlocks(from.toLocation(world), d.multiply(1.0 / len), len, FluidCollisionMode.NEVER, true);
        return r == null;
    }

    // ------------------------------------------------------------------ aiming

    /** First entity under the crosshair matching the filter within range, blocked by walls. */
    public LivingEntity raycast(Player caster, double range, Selector.Who who) {
        Location eye = caster.getEyeLocation();
        Vector dir = eye.getDirection();
        RayTraceResult hit = caster.getWorld().rayTrace(eye, dir, range, FluidCollisionMode.NEVER, true, 0.35,
                en -> en instanceof LivingEntity le && en != caster && matches(caster, le, who, false));
        if (hit != null && hit.getHitEntity() instanceof LivingEntity le) return le;
        if (hit != null && hit.getHitBlock() != null) return null;
        // Aim assist: a wider ray when the precise one passed beside the target.
        RayTraceResult wide = caster.getWorld().rayTrace(eye, dir, range, FluidCollisionMode.NEVER, true, 1.1,
                en -> en instanceof LivingEntity le && en != caster && matches(caster, le, who, false));
        if (wide != null && wide.getHitEntity() instanceof LivingEntity le
                && clearPath(caster.getWorld(), eye.toVector(), le.getBoundingBox().getCenter())) {
            return le;
        }
        return null;
    }

    /** Ground point under the crosshair within range (or straight ahead at max range, dropped to the floor). */
    public Location groundPoint(Player caster, double range) {
        Location eye = caster.getEyeLocation();
        Vector dir = eye.getDirection();
        World w = caster.getWorld();
        RayTraceResult r = w.rayTraceBlocks(eye, dir, range, FluidCollisionMode.NEVER, true);
        Vector p;
        if (r != null) {
            p = r.getHitPosition().subtract(dir.clone().multiply(0.2));
        } else {
            p = eye.toVector().add(dir.clone().multiply(range));
        }
        Location loc = p.toLocation(w);
        RayTraceResult down = w.rayTraceBlocks(loc, new Vector(0, -1, 0), 8, FluidCollisionMode.NEVER, true);
        if (down != null) loc.setY(down.getHitPosition().getY());
        loc.setYaw(caster.getLocation().getYaw());
        return loc;
    }

    /** Entity bounding-box centre. */
    public static Location center(Entity e) {
        return e.getBoundingBox().getCenter().toLocation(e.getWorld());
    }
}
