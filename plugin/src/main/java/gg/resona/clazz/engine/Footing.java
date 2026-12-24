package gg.resona.clazz.engine;

import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

/** Where a caster can stand after an instant step: on the floor, in the open, with the target in plain sight. */
final class Footing {

    private Footing() {
    }

    /** Space between the caster and the back of the target after a flanking step. */
    private static final double BACK_GAP = 1.1;

    /** Cosine of the angle from a target's facing past which an attacker counts as behind it. */
    private static final double BEHIND_COS = -0.17;

    /** A spot where the player fits, snapped up to 1 block or down to 2 blocks onto the floor. */
    static Location standable(Location at) {
        Location l = grounded(at);
        if (l != null) return l;
        Block feet = at.getBlock();
        if (feet.isPassable() && feet.getRelative(0, 1, 0).isPassable()) return at;
        return null;
    }

    private static Location grounded(Location at) {
        for (int dy : new int[]{0, 1, -1, -2}) {
            Location l = at.clone().add(0, dy, 0);
            Block feet = l.getBlock();
            if (feet.isPassable() && feet.getRelative(0, 1, 0).isPassable() && !feet.getRelative(0, -1, 0).isPassable()) {
                l.setY(feet.getY());
                return l;
            }
        }
        return null;
    }

    /** {@code dx, dz}: from the target to the attacker; {@code yaw}: where the target looks. */
    static boolean behind(double dx, double dz, float yaw) {
        double len = Math.sqrt(dx * dx + dz * dz);
        if (len < 1e-4) return false;
        double r = Math.toRadians(yaw);
        return (-Math.sin(r) * dx + Math.cos(r) * dz) / len < BEHIND_COS;
    }

    static boolean behind(Player caster, LivingEntity target) {
        if (!caster.getWorld().equals(target.getWorld())) return false;
        Location c = caster.getLocation(), t = target.getLocation();
        return behind(c.getX() - t.getX(), c.getZ() - t.getZ(), t.getYaw());
    }

    /** Puts the caster at the target's back, looking at it (its side when the back is walled off). False: no room. */
    static boolean flank(Player p, LivingEntity target) {
        if (!target.isValid() || !target.getWorld().equals(p.getWorld())) return false;
        Vector back = Geometry.horizontal(target.getLocation().getYaw()).multiply(-1);
        double gap = target.getWidth() / 2 + BACK_GAP;
        for (int turn : new int[]{0, 40, -40, 80, -80}) {
            Location at = beside(target, back.clone().rotateAroundY(Math.toRadians(turn)), gap);
            if (at == null) continue;
            Vector look = TargetFinder.center(target).toVector().subtract(at.toVector().add(new Vector(0, p.getEyeHeight(), 0)));
            at.setDirection(look);
            at.setPitch(Math.clamp(at.getPitch(), -30f, 30f));
            move(p, at);
            return true;
        }
        return false;
    }

    /** Puts the caster in front of the target as seen along its own look, which does not change. False: no room. */
    static boolean approach(Player p, LivingEntity target, double reach) {
        Vector toward = Geometry.horizontal(p.getLocation().getYaw()).multiply(-1);
        double gap = target.getWidth() / 2 + reach;
        for (int turn : new int[]{0, 35, -35, 70, -70}) {
            Location at = beside(target, toward.clone().rotateAroundY(Math.toRadians(turn)), gap);
            if (at == null) continue;
            at.setYaw(p.getLocation().getYaw());
            at.setPitch(p.getLocation().getPitch());
            move(p, at);
            return true;
        }
        return false;
    }

    /** Solid ground {@code gap} blocks from the target with nothing between them, or null. */
    private static Location beside(LivingEntity target, Vector dir, double gap) {
        Location at = grounded(target.getLocation().add(dir.multiply(gap)));
        if (at == null) return null;
        return TargetFinder.clearPath(at.getWorld(), at.toVector().add(new Vector(0, 1.4, 0)), target.getBoundingBox().getCenter()) ? at : null;
    }

    private static void move(Player p, Location at) {
        p.teleport(at);
        p.setVelocity(new Vector());
        p.setFallDistance(0);
    }
}
