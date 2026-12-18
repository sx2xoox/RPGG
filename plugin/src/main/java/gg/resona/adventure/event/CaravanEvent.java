package gg.resona.adventure.event;

import gg.resona.adventure.Adv;
import gg.resona.adventure.fx.Displays;
import gg.resona.adventure.logic.RewardMath;
import gg.resona.adventure.logic.RoutePlanner;
import gg.resona.adventure.model.EventParams;
import gg.resona.adventure.model.WorldEventDef;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.hud.Toast;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Mule;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 상단 호위: a mule-drawn cart walks a planned route. It halts while monsters are close and loses durability to the
 * ones next to it; ambushes come at fixed points along the way. Players near the cart earn credit every second even
 * without fighting, so a healer or a slow class is paid too. Success when the cart reaches the end of its route.
 */
final class CaravanEvent extends ActiveEvent {

    private static final double HALT_RADIUS = 7;
    /** adventure/caravan_cart is drawn with its wheels at model y -16: offset 1.5 at scale 1 puts them on the ground. */
    private static final double CART_Y = 1.5;
    private static final double PLATE_Y = 3.1;
    private static final double HIT_RADIUS = 5;
    private static final double ESCORT_RADIUS = 14;

    private final EventParams.Caravan p;
    private final List<String> pool;
    private List<RoutePlanner.Point> route = List.of();
    private double pos;
    private double hp;
    private int ambushesSent;
    private boolean halted;
    private Mule mule;
    private Mannequin master;
    private ItemDisplay cart;
    private TextDisplay plate;

    CaravanEvent(Adv adv, EventDirector director, WorldEventDef def, Location center, String zone, long now) {
        super(adv, director, def, center, zone, now);
        this.p = def.params(EventParams.Caravan.class);
        this.pool = p.mobs().isEmpty() ? director.zoneMobs(zone) : p.mobs();
        this.hp = p.cartHp();
    }

    @Override
    public boolean start() {
        if (pool.isEmpty()) return false;
        RoutePlanner.Terrain terrain = (x, z) -> {
            Location l = ground(center.getWorld(), x + 0.5, z + 0.5);
            if (l == null || adv.zones().isSafe(l) || !zone.equals(adv.zoneId(l))) return Integer.MIN_VALUE;
            return l.getBlockY();
        };
        double heading = ThreadLocalRandom.current().nextDouble(360);
        for (int i = 0; i < 4 && route.size() < p.length() * 0.6; i++) {
            route = RoutePlanner.plan(terrain, center.getX(), center.getZ(), heading + i * 90, p.length(), 1);
        }
        if (route.size() < p.length() * 0.6) return false;
        Location at = point(0);
        mule = at.getWorld().spawn(at, Mule.class, m -> {
            Displays.own(m, owner());
            m.setAI(false);
            m.setInvulnerable(true);
            m.setSilent(true);
            m.setCarryingChest(true);
            m.setTamed(true);
            m.setCollidable(false);
        });
        keep(mule);
        Location side = at.clone().add(1.1, 0, 0);
        master = keep(Displays.mannequin(side, p.skin(), "kai", false, owner()));
        master.setGravity(false);
        cart = keep(Displays.item(at.clone().add(0, CART_Y, 0), Displays.model("adventure/caravan_cart", Material.CHEST_MINECART), 1.0f, owner()));
        cart.setTeleportDuration(4);
        plate = keep(Displays.text(at.clone().add(0, PLATE_Y, 0), plateText(), 0.9f, owner()));
        plate.setTeleportDuration(4);
        place(0);
        say(cfg().announceRadius(), "adventure.event.caravan.start", Text.ph("master", Text.mm(p.master())));
        return true;
    }

    @Override
    protected Entity markerEntity() {
        return mule;
    }

    @Override
    public Location markerLocation() {
        return mule != null && mule.isValid() ? mule.getLocation() : center.clone();
    }

    @Override
    public Component status() {
        int pct = route.isEmpty() ? 0 : (int) Math.round(pos * 100 / Math.max(1, route.size() - 1));
        return Messages.get("adventure.event.status.caravan", Text.ph("progress", pct),
                Text.ph("hp", (int) Math.ceil(hp * 100 / p.cartHp())));
    }

    private Component plateText() {
        int pct = (int) Math.ceil(hp * 100 / p.cartHp());
        int n = 10, filled = (int) Math.round(Math.clamp(hp / p.cartHp(), 0, 1) * n);
        String col = pct > 50 ? "success" : pct > 25 ? "warning" : "error";
        return Messages.get("adventure.event.caravan.plate", Text.ph("master", Text.mm(p.master())),
                Text.ph("bar", Text.mm("<c:" + col + ">" + "|".repeat(filled) + "</c:" + col + "><c:dark>" + "|".repeat(n - filled) + "</c:dark>")),
                Text.ph("halted", halted ? Messages.get("adventure.event.caravan.halted") : Component.empty()));
    }

    private Location point(double i) {
        int a = (int) Math.floor(Math.clamp(i, 0, route.size() - 1));
        int b = Math.min(route.size() - 1, a + 1);
        double f = Math.clamp(i - a, 0, 1);
        RoutePlanner.Point pa = route.get(a), pb = route.get(b);
        double y = pa.y() + (pb.y() - pa.y()) * f;
        Location l = new Location(center.getWorld(), pa.x() + (pb.x() - pa.x()) * f, y, pa.z() + (pb.z() - pa.z()) * f);
        double dx = pb.x() - pa.x(), dz = pb.z() - pa.z();
        if (dx * dx + dz * dz > 1e-4) l.setYaw((float) Math.toDegrees(Math.atan2(-dx, dz)));
        return l;
    }

    private void place(double i) {
        Location head = point(i);
        Location tail = point(i - 2.6);
        tail.setYaw(head.getYaw());
        if (mule != null && mule.isValid()) mule.teleport(head);
        if (master != null && master.isValid()) {
            double yaw = Math.toRadians(head.getYaw());
            Location side = head.clone().add(Math.cos(yaw) * 1.2, 0, Math.sin(yaw) * 1.2);
            side.setYaw(head.getYaw());
            master.teleport(side);
            master.setBodyYaw(head.getYaw());
        }
        if (cart != null && cart.isValid()) {
            Location c = tail.clone().add(0, CART_Y, 0);
            c.setYaw(tail.getYaw() + 180);
            cart.teleport(c);
        }
        if (plate != null && plate.isValid()) plate.teleport(tail.clone().add(0, PLATE_Y, 0));
    }

    private int hostilesWithin(double r) {
        Location c = cart == null ? markerLocation() : cart.getLocation();
        int n = 0;
        for (UUID id : mobs) {
            Entity e = Bukkit.getEntity(id);
            if (e instanceof LivingEntity le && !le.isDead() && e.getWorld() == c.getWorld()
                    && e.getLocation().distanceSquared(c) <= r * r) n++;
        }
        return n;
    }

    @Override
    public void fastTick(long now) {
        if (route.isEmpty()) return;
        boolean wasHalted = halted;
        halted = hostilesWithin(HALT_RADIUS) > 0;
        if (!halted) {
            pos = Math.min(route.size() - 1, pos + p.speed() * 0.2);
            place(pos);
        }
        if (wasHalted != halted && plate != null) plate.text(plateText());
    }

    @Override
    public void tick(long now) {
        pruneMobs();
        int near = hostilesWithin(HIT_RADIUS);
        if (near > 0) {
            hp -= p.cartHp() * 0.025 * near;
            Location c = cart.getLocation();
            c.getWorld().spawnParticle(Particle.BLOCK, c, 6, 0.4, 0.3, 0.4, 0, Material.OAK_PLANKS.createBlockData());
            c.getWorld().playSound(Sound.sound(org.bukkit.Sound.ENTITY_ZOMBIE_ATTACK_WOODEN_DOOR, Sound.Source.HOSTILE, 0.6f, 1.3f),
                    c.getX(), c.getY(), c.getZ());
            if (plate != null) plate.text(plateText());
        }
        if (hp <= 0) {
            finish(false, "adventure.event.end.fail.caravan_escort");
            return;
        }
        double perSecond = RewardMath.escortScore(avgMobHealth());
        Location c = cart.getLocation();
        for (Player pl : c.getWorld().getNearbyPlayers(c, ESCORT_RADIUS)) {
            if (adv.session(pl) != null && !pl.isDead()) contribution.add(pl.getUniqueId(), perSecond, now);
        }
        double frac = pos / Math.max(1, route.size() - 1);
        if (ambushesSent < p.ambushes() && frac >= (ambushesSent + 1.0) / (p.ambushes() + 1)) ambush();
        if (pos >= route.size() - 1) finish(true, "adventure.event.end.success.caravan_escort");
    }

    private void ambush() {
        ambushesSent++;
        Location ahead = point(Math.min(route.size() - 1, pos + 10));
        int size = p.ambushSize() + Math.max(0, playersNear(48).size() - 1);
        for (int i = 0; i < size; i++) spawnMob(EventDirector.pick(pool), spotNear(ahead, 3, 8), level, 1.0);
        toastNear(64, Toast.Kind.WARN, Messages.get("adventure.event.caravan.ambush"));
    }
}
