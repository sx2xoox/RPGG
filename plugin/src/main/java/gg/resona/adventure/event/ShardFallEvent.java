package gg.resona.adventure.event;

import gg.resona.adventure.Adv;
import gg.resona.adventure.fx.Channels;
import gg.resona.adventure.fx.Displays;
import gg.resona.adventure.logic.RewardMath;
import gg.resona.adventure.model.EventParams;
import gg.resona.adventure.model.WorldEventDef;
import gg.resona.core.economy.Currency;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.hud.Toast;
import gg.resona.profile.PlayerSession;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 공명편 낙하: a warning glow, a falling crystal, then shard nodes around the crater that players harvest by holding
 * still while waves of the zone's monsters come at them. Success when every shard is taken.
 */
final class ShardFallEvent extends ActiveEvent {

    private static final Particle.DustOptions GLOW = new Particle.DustOptions(Color.fromRGB(0x7FE3E0), 1.6f);
    private static final int WARN_SECONDS = 6;
    /** adventure/shard_fall stands on model y -14: 1.65 above the ground at scale 1.2 (16 texels per block). */
    private static final double CRYSTAL_Y = 1.65;
    private static final float CRYSTAL_SCALE = 1.2f;

    private final EventParams.ShardFall p;
    private final List<String> pool;
    private final Channels channels = new Channels();
    private final List<Node> nodes = new ArrayList<>();
    private ItemDisplay crystal;
    private int phase; // 0 warn, 1 falling, 2 open
    private long phaseAt;
    private int harvested;
    private int wavesSent;

    private record Node(String id, Location at, ItemDisplay display, Interaction hitbox) {
    }

    ShardFallEvent(Adv adv, EventDirector director, WorldEventDef def, Location center, String zone, long now) {
        super(adv, director, def, center, zone, now);
        this.p = def.params(EventParams.ShardFall.class);
        this.pool = p.mobs().isEmpty() ? director.zoneMobs(zone) : p.mobs();
        this.phaseAt = now;
    }

    @Override
    public boolean start() {
        if (pool.isEmpty()) return false;
        say(cfg().announceRadius(), "adventure.event.shard_fall.warning");
        return true;
    }

    @Override
    public Component status() {
        if (phase < 2) return Messages.get("adventure.event.status.shard_fall_warn");
        return Messages.get("adventure.event.status.shard_fall", Text.ph("done", harvested), Text.ph("total", p.shards()));
    }

    @Override
    public void tick(long now) {
        if (phase == 0) {
            center.getWorld().spawnParticle(Particle.DUST, center.clone().add(0, 0.2, 0), 40, 3, 0.05, 3, 0, GLOW);
            center.getWorld().spawnParticle(Particle.END_ROD, center.clone().add(0, 30, 0), 6, 0.4, 6, 0.4, 0.01);
            if (now - phaseAt >= WARN_SECONDS * 1000L) fall(now);
            return;
        }
        if (phase == 1) {
            if (now - phaseAt >= 1200) impact(now);
            return;
        }
        for (Node n : nodes) {
            n.at.getWorld().spawnParticle(Particle.DUST, n.at.clone().add(0, 0.8, 0), 3, 0.25, 0.4, 0.25, 0, GLOW);
        }
        if (crystal != null) center.getWorld().spawnParticle(Particle.END_ROD, center.clone().add(0, 1.5, 0), 2, 0.6, 1, 0.6, 0.01);
        // the next wave comes once the previous one is mostly down and enough shards were taken
        int due = 1 + harvested * p.waves() / Math.max(1, p.shards());
        if (wavesSent < Math.min(p.waves(), due) && pruneMobs() <= 1) wave();
        if (harvested >= p.shards()) finish(true, "adventure.event.end.success.shard_fall");
    }

    @Override
    public void fastTick(long now) {
        channels.tick(now);
    }

    private void fall(long now) {
        phase = 1;
        phaseAt = now;
        crystal = keep(Displays.item(center.clone().add(0, CRYSTAL_Y, 0), Displays.model("adventure/shard_fall", Material.AMETHYST_CLUSTER), CRYSTAL_SCALE, owner()));
        crystal.setTransformation(new org.bukkit.util.Transformation(new Vector3f(0, 40, 0), new org.joml.Quaternionf(),
                new Vector3f(CRYSTAL_SCALE), new org.joml.Quaternionf()));
        crystal.setGlowing(true);
        crystal.setGlowColorOverride(Color.fromRGB(0x7FE3E0));
        crystal.setBrightness(new org.bukkit.entity.Display.Brightness(15, 15));
        adv.plugin.getServer().getScheduler().runTaskLater(adv.plugin, () -> {
            if (crystal.isValid()) Displays.animate(crystal, new Vector3f(), 25f, CRYSTAL_SCALE, 22);
        }, 2L);
        center.getWorld().playSound(net.kyori.adventure.sound.Sound.sound(org.bukkit.Sound.ITEM_TRIDENT_THUNDER,
                Sound.Source.AMBIENT, 2.5f, 1.4f), center.getX(), center.getY(), center.getZ());
    }

    private void impact(long now) {
        phase = 2;
        phaseAt = now;
        Location c = center.clone().add(0, 0.5, 0);
        c.getWorld().spawnParticle(Particle.EXPLOSION_EMITTER, c, 1);
        c.getWorld().spawnParticle(Particle.DUST, c, 120, 4, 0.6, 4, 0, GLOW);
        c.getWorld().playSound(Sound.sound(org.bukkit.Sound.BLOCK_AMETHYST_BLOCK_BREAK, Sound.Source.AMBIENT, 3f, 0.6f), c.getX(), c.getY(), c.getZ());
        c.getWorld().playSound(Sound.sound(org.bukkit.Sound.ENTITY_GENERIC_EXPLODE, Sound.Source.AMBIENT, 2f, 1.2f), c.getX(), c.getY(), c.getZ());
        for (Player pl : c.getWorld().getNearbyPlayers(c, 6)) {
            Vector push = pl.getLocation().toVector().subtract(c.toVector()).setY(0);
            if (push.lengthSquared() < 0.01) push = new Vector(1, 0, 0);
            pl.setVelocity(push.normalize().multiply(0.9).setY(0.45));
        }
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        double step = Math.PI * 2 / p.shards();
        for (int i = 0; i < p.shards(); i++) {
            Location at = null;
            for (int t = 0; t < 6 && at == null; t++) {
                double a = i * step + rng.nextDouble(-0.4, 0.4) * step, r = 3.5 + rng.nextDouble() * 5;
                at = ground(center.getWorld(), center.getX() + Math.cos(a) * r, center.getZ() + Math.sin(a) * r);
                if (at != null && Math.abs(at.getY() - center.getY()) > 4) at = null;
            }
            if (at == null) at = center.clone().add(Math.cos(i * step) * 2.5, 0, Math.sin(i * step) * 2.5);
            at.setYaw((float) rng.nextDouble(360));
            ItemDisplay d = keep(Displays.item(at.clone().add(0, 0.55, 0),
                    Displays.model("adventure/shard_node", Material.AMETHYST_CLUSTER), 1.1f, owner()));
            d.setBrightness(new org.bukkit.entity.Display.Brightness(12, 12));
            Displays.animate(d, new Vector3f(), (float) rng.nextDouble(360), 1.1f, 1);
            Interaction hit = keep(Displays.hitbox(at, 1.1f, 1.4f, owner()));
            nodes.add(new Node("n" + i, at, d, hit));
        }
        if (crystal != null) {
            Location keepAt = center.clone().add(0, CRYSTAL_Y, 0);
            crystal.teleport(keepAt);
        }
        toastNear(cfg().announceRadius() * 0.5, Toast.Kind.QUEST, Messages.get("adventure.event.shard_fall.landed"));
        wave();
    }

    private void wave() {
        wavesSent++;
        int size = p.waveSize() + Math.max(0, playersNear(48).size() - 1);
        for (int i = 0; i < size; i++) {
            spawnMob(EventDirector.pick(pool), spotNear(center, 9, 16), level, 1.0);
        }
        if (wavesSent > 1) say(64, "adventure.event.shard_fall.wave", Text.ph("wave", wavesSent));
    }

    @Override
    public boolean onInteract(Player pl, Entity e, long now) {
        if (phase < 2) return false;
        for (Node n : nodes) {
            if (!n.hitbox.equals(e)) continue;
            if (channels.busy(pl)) return true;
            if (channels.targeted(n.id)) {
                pl.sendActionBar(Messages.get("adventure.event.shard_fall.taken"));
                return true;
            }
            channels.start(pl, n.id, n.at, 3.5, Math.round(p.harvest() * 1000), Messages.get("adventure.event.shard_fall.harvest"),
                    who -> harvest(who, n));
            pl.playSound(Sound.sound(org.bukkit.Sound.BLOCK_AMETHYST_CLUSTER_HIT, Sound.Source.PLAYER, 1f, 1.2f));
            return true;
        }
        return false;
    }

    private void harvest(Player pl, Node n) {
        if (!nodes.remove(n)) return;
        Displays.remove(n.display);
        Displays.remove(n.hitbox);
        harvested++;
        long t = System.currentTimeMillis();
        contribution.add(pl.getUniqueId(), RewardMath.harvestScore(avgMobHealth()), t);
        n.at.getWorld().spawnParticle(Particle.DUST, n.at.clone().add(0, 0.8, 0), 30, 0.3, 0.5, 0.3, 0, GLOW);
        n.at.getWorld().playSound(Sound.sound(org.bukkit.Sound.BLOCK_AMETHYST_BLOCK_RESONATE, Sound.Source.PLAYER, 1f, 1.3f),
                n.at.getX(), n.at.getY(), n.at.getZ());
        PlayerSession s = adv.session(pl);
        long shards = 1 + level / 25;
        if (s != null) adv.wallet().deposit(s, Currency.SHARD, shards, "event:" + def.id());
        pl.sendActionBar(Messages.get("adventure.event.shard_fall.harvested", Text.ph("shards", shards),
                Text.ph("done", harvested), Text.ph("total", p.shards())));
        Adv.activity(pl, "shard_harvest", java.util.Map.of("zone", zone, "event", def.id()));
    }

    @Override
    public void onPlayerDamaged(Player pl) {
        channels.cancel(pl, true);
    }

    @Override
    protected void onCleanup() {
        channels.clear();
        nodes.clear();
    }
}
