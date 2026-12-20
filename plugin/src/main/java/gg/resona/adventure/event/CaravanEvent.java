package gg.resona.adventure.event;

import gg.resona.adventure.Adv;
import gg.resona.adventure.fx.Channels;
import gg.resona.adventure.fx.Displays;
import gg.resona.adventure.fx.EventPlate;
import gg.resona.adventure.logic.RewardMath;
import gg.resona.adventure.logic.RoutePlanner;
import gg.resona.adventure.model.EventParams;
import gg.resona.adventure.model.EventTwist;
import gg.resona.adventure.model.WorldEventDef;
import gg.resona.core.balance.Balance.MobRank;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.hud.Toast;
import gg.resona.ui.screen.Art;
import gg.resona.ui.screen.ConfirmScreen;
import gg.resona.ui.screen.Screen;
import gg.resona.ui.world.PlateStyle;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Mule;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 상단 호위: a mule-drawn cart walks a planned route. It halts while monsters are close and loses durability to the
 * ones next to it; ambushes come at fixed points along the way. Players near the cart earn credit every second even
 * without fighting, healers and shielders earn it for keeping the guards up, so every build is paid.
 * <p>
 * Choices and twists (§2.5–2.6): at the halfway fork the master stops and asks; anyone near can talk to him and vote
 * for the shortcut (faster, one more ambush led by an elite, a quarter more gold and an extra loot roll) or the main
 * road (slower, one ambush fewer). With the {@code breakdown} twist a wheel comes off now and then and the cart waits
 * until someone holds it for a few seconds to fix it. Success when the cart reaches the end of its route.
 */
final class CaravanEvent extends ActiveEvent {

    private static final double HALT_RADIUS = 7;
    /** adventure/caravan_cart is drawn with its wheels at model y -16: offset 1.5 at scale 1 puts them on the ground. */
    private static final double CART_Y = 1.5;
    /** Plate bottom above the mule's passenger point: clears the cart's canopy (about 2.6 blocks). */
    private static final float PLATE_BASE = 1.75f;
    private static final double HIT_RADIUS = 5;
    private static final double ESCORT_RADIUS = 14;
    private static final double FORK_AT = 0.45;
    private static final long VOTE_MILLIS = 15_000;
    private static final long REPAIR_MILLIS = 2500;
    private static final TextColor OK = TextColor.color(0x8FD694);
    private static final TextColor WARN = TextColor.color(0xF2C46B);
    private static final TextColor BAD = TextColor.color(0xFF8A7A);

    private final EventParams.Caravan p;
    private final List<String> pool;
    private final Channels channels = new Channels();
    private final EventTwist breakdown;
    private List<RoutePlanner.Point> route = List.of();
    private double pos;
    private double hp;
    private int ambushesSent;
    private int ambushTotal;
    private double speedMul = 1;
    private boolean halted;
    private Mule mule;
    private Mannequin master;
    private ItemDisplay cart;
    private Interaction cartHit;
    private EventPlate plate;
    private String plateState = "";
    /** 0 before the fork, 1 voting, 2 decided. */
    private int fork;
    private long voteEndsAt;
    private final Map<UUID, Boolean> votes = new HashMap<>();
    private boolean shortcut;
    private boolean broken;
    private long nextBreakAt;

    CaravanEvent(Adv adv, EventDirector director, WorldEventDef def, Location center, String zone, long now) {
        super(adv, director, def, center, zone, now);
        this.p = def.params(EventParams.Caravan.class);
        this.pool = p.mobs().isEmpty() ? director.zoneMobs(zone) : p.mobs();
        this.hp = p.cartHp();
        this.ambushTotal = p.ambushes();
        this.breakdown = def.twist() != null && def.twist().type() == EventTwist.Type.BREAKDOWN ? def.twist() : null;
        if (breakdown != null) nextBreakAt = now + breakdown.every() * 1000L;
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
            m.setInvisible(true); // only the custom cart is drawn: no vanilla animal on screen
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
        cartHit = keep(Displays.hitbox(at, 2.2f, 2.4f, owner()));
        place(0);
        plate = EventPlate.spawn(adv.plugin, mule, owner(), new EventPlate.Spec(
                Messages.get("adventure.event.caravan.plate_name", Text.ph("master", Text.mm(p.master()))), PlateStyle.UI_TEXT,
                Messages.get("adventure.event.caravan.plate_widest"), "plate.gem.resident", "resident", null),
                plateSecond(), PLATE_BASE);
        say(cfg().announceRadius(), "adventure.event.caravan.start", Text.ph("master", Text.mm(p.master())));
        return true;
    }

    @Override
    protected boolean leashlessMobs() {
        return true; // ambushes anchor to the moving cart, not the route start: they never return home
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
    public Location heart() {
        return cart != null && cart.isValid() ? cart.getLocation().subtract(0, CART_Y, 0) : markerLocation();
    }

    @Override
    public Component status() {
        int pct = route.isEmpty() ? 0 : (int) Math.round(pos * 100 / Math.max(1, route.size() - 1));
        return Messages.get("adventure.event.status.caravan", Text.ph("progress", pct),
                Text.ph("hp", (int) Math.ceil(hp * 100 / p.cartHp())));
    }

    /** Second plate row: cart durability and what holds it up. */
    private Component plateSecond() {
        int pct = (int) Math.ceil(Math.clamp(hp / p.cartHp(), 0, 1) * 100);
        TextColor c = pct > 50 ? OK : pct > 25 ? WARN : BAD;
        Component s = Messages.get("adventure.event.caravan.plate_cart", Text.ph("hp", pct)).color(c);
        String state = state();
        if (!state.isEmpty()) s = s.append(Messages.get("adventure.event.caravan.plate_" + state));
        return s;
    }

    private String state() {
        if (fork == 1) return "fork";
        if (broken) return "broken";
        if (halted) return "halted";
        return "";
    }

    private void refreshPlate() {
        if (plate != null) plate.second(plateSecond());
        plateState = state();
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
            // the item renderer turns the model 180 degrees, so entity yaw = heading puts the shafts (model -Z) toward
            // the mule (tools/pack/art/adventure_models.py header)
            Location c = tail.clone().add(0, CART_Y, 0);
            c.setYaw(tail.getYaw());
            cart.teleport(c);
        }
        if (cartHit != null && cartHit.isValid()) cartHit.teleport(tail);
        if (plate != null) plate.follow(head);
    }

    private int hostilesWithin(double r) {
        Location c = heart();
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
        channels.tick(now);
        halted = hostilesWithin(HALT_RADIUS) > 0;
        if (!halted && !broken && fork != 1) {
            pos = Math.min(route.size() - 1, pos + p.speed() * speedMul * 0.2);
            place(pos);
        }
        if (!state().equals(plateState)) refreshPlate();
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
            refreshPlate();
        }
        if (hp <= 0) {
            finish(false, "adventure.event.end.fail.caravan_escort");
            return;
        }
        double perSecond = RewardMath.escortScore(avgMobHealth());
        Location c = heart();
        for (Player pl : c.getWorld().getNearbyPlayers(c, ESCORT_RADIUS)) {
            if (adv.session(pl) != null && !pl.isDead()) contribution.add(pl.getUniqueId(), perSecond, now);
        }
        double frac = pos / Math.max(1, route.size() - 1);
        forkTick(frac, now);
        breakdownTick(frac, now);
        if (ambushesSent < ambushTotal && frac >= (ambushesSent + 1.0) / (ambushTotal + 1)) ambush();
        if (pos >= route.size() - 1) finish(true, "adventure.event.end.success.caravan_escort");
    }

    // ------------------------------------------------------------------ the fork

    private void forkTick(double frac, long now) {
        if (fork == 0 && frac >= FORK_AT && !broken && route.size() > 40) {
            fork = 1;
            voteEndsAt = now + VOTE_MILLIS;
            refreshPlate();
            say(64, "adventure.event.caravan.fork", Text.ph("master", Text.mm(p.master())),
                    Text.ph("seconds", VOTE_MILLIS / 1000));
            toastNear(64, Toast.Kind.QUEST, Messages.get("adventure.event.caravan.fork_toast"));
        } else if (fork == 1 && now >= voteEndsAt) {
            decide();
        }
    }

    private void vote(Player pl, boolean takeShortcut) {
        if (fork != 1 || done()) return;
        votes.put(pl.getUniqueId(), takeShortcut);
        pl.closeInventory();
        Messages.send(pl, takeShortcut ? "adventure.event.caravan.voted_short" : "adventure.event.caravan.voted_road");
    }

    private void decide() {
        int yes = 0, no = 0;
        for (boolean v : votes.values()) if (v) yes++; else no++;
        fork = 2;
        shortcut = yes > no;
        int remaining = Math.max(0, ambushTotal - ambushesSent);
        if (shortcut) {
            speedMul = 1.35;
            ambushTotal = ambushesSent + remaining + 1;
            rewardScale = 1.25;
            bonusRolls = 1;
        } else {
            speedMul = 0.85;
            ambushTotal = ambushesSent + Math.max(0, remaining - 1);
        }
        refreshPlate();
        say(64, shortcut ? "adventure.event.caravan.chose_short" : "adventure.event.caravan.chose_road",
                Text.ph("master", Text.mm(p.master())), Text.ph("yes", yes), Text.ph("no", no));
    }

    private void openVote(Player pl) {
        ItemStack icon = Displays.model("adventure/caravan_cart", Material.CHEST_MINECART);
        ConfirmScreen.builder(pl)
                .frame(Screen.Frame.INVENTORY)
                .title(Messages.get("adventure.event.caravan.vote_title"))
                .icon(icon)
                .heading(Text.mm(p.master()))
                .body(Messages.get("adventure.event.caravan.vote_body"))
                .note(Messages.get("adventure.event.caravan.vote_note", Text.ph("seconds", Math.max(1, (voteEndsAt - System.currentTimeMillis()) / 1000))))
                .confirm(Messages.get("adventure.event.caravan.vote_short"), Art.Style.DANGER, who -> vote(who, true))
                .cancel(Messages.get("adventure.event.caravan.vote_road"), who -> vote(who, false))
                .build()
                .show();
    }

    // ------------------------------------------------------------------ breakdowns

    private void breakdownTick(double frac, long now) {
        if (breakdown == null || broken || fork == 1 || frac < 0.08 || frac > 0.95 || now < nextBreakAt) return;
        broken = true;
        Location c = heart();
        c.getWorld().spawnParticle(Particle.BLOCK, c.clone().add(0, 0.5, 0), 30, 0.8, 0.3, 0.8, 0, Material.SPRUCE_PLANKS.createBlockData());
        c.getWorld().playSound(Sound.sound(org.bukkit.Sound.ENTITY_ITEM_BREAK, Sound.Source.NEUTRAL, 1.2f, 0.6f), c.getX(), c.getY(), c.getZ());
        refreshPlate();
        toastNear(64, Toast.Kind.WARN, Messages.get("adventure.twist.breakdown.axle.broke"));
    }

    private void repaired(Player who) {
        if (!broken) return;
        broken = false;
        long now = System.currentTimeMillis();
        nextBreakAt = now + Math.round(breakdown.every() * 1000L * (0.8 + ThreadLocalRandom.current().nextDouble() * 0.4));
        contribution.add(who.getUniqueId(), RewardMath.escortScore(avgMobHealth()) * 15, now);
        Location c = heart();
        c.getWorld().playSound(Sound.sound(org.bukkit.Sound.BLOCK_ANVIL_USE, Sound.Source.PLAYER, 0.8f, 1.4f), c.getX(), c.getY(), c.getZ());
        refreshPlate();
        say(48, "adventure.twist.breakdown.axle.fixed", Text.ph("name", who.name()));
    }

    @Override
    public boolean onInteract(Player pl, Entity e, long now) {
        if (!e.equals(cartHit) && !e.equals(master) && !e.equals(mule)) return false;
        if (fork == 1) {
            openVote(pl);
            return true;
        }
        if (broken) {
            if (channels.busy(pl) || channels.targeted("axle")) return true;
            channels.start(pl, "axle", heart(), 4, REPAIR_MILLIS, Messages.get("adventure.twist.breakdown.axle.fixing"), this::repaired);
            pl.playSound(Sound.sound(org.bukkit.Sound.BLOCK_WOOD_HIT, Sound.Source.PLAYER, 1f, 0.8f));
            return true;
        }
        pl.sendActionBar(Messages.get("adventure.event.caravan.talk", Text.ph("master", Text.mm(p.master()))));
        return true;
    }

    @Override
    public void onPlayerDamaged(Player pl) {
        channels.cancel(pl, true);
    }

    private void ambush() {
        ambushesSent++;
        Location ahead = point(Math.min(route.size() - 1, pos + 10));
        int size = p.ambushSize() + Math.max(0, playersNear(48).size() - 1);
        spawnWave(pool, size, () -> spotNear(ahead, 3, 8), level);
        if (shortcut && ambushesSent == ambushTotal) {
            // the shortcut's extra ambush is led by an elite
            Location at = spotNear(ahead, 2, 5);
            String id = EventDirector.pick(pool);
            if (at != null && id != null && mobs.size() < cfg().maxMobs() + 2) {
                gg.resona.mob.SpawnOptions opt = gg.resona.mob.SpawnOptions.builder().tag(tag).zone(adv.mobs().zoneAt(at)).home(at)
                        .noLeash(true).rank(MobRank.ELITE).build();
                adv.mobs().spawn(id, at, level + 1, opt).ifPresent(v -> mobs.add(v.entity().getUniqueId()));
            }
        }
        toastNear(64, Toast.Kind.WARN, Messages.get("adventure.event.caravan.ambush"));
    }

    @Override
    protected void onCleanup() {
        channels.clear();
        if (plate != null) plate.remove();
        plate = null;
    }
}
