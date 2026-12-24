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
 * 공명편 낙하: a 20 s warning (light pillar, the impact circle on the ground), a falling crystal that hits whoever
 * stands in the circle, then shard nodes around the crater that players harvest by holding still while waves of the
 * zone's monsters come at them. When the last shard is in, the crystal hums for {@link #CHOICE_SECONDS} seconds: leave
 * it and the event ends in success, or hold it to burst it and fight the guardian that comes out for an extra loot roll
 * and a doubled map chance; if the guardian outlives the clock it scatters part of the haul (§2.6).
 */
final class ShardFallEvent extends ActiveEvent {

    private static final Particle.DustOptions GLOW = new Particle.DustOptions(Color.fromRGB(0x7FE3E0), 1.6f);
    private static final int WARN_SECONDS = 20;
    /** Radius of the impact circle drawn during the warning; standing in it at impact hurts. */
    private static final double IMPACT_RADIUS = 3.5;
    private static final double IMPACT_SHARE = 0.25;
    private static final int CHOICE_SECONDS = 20;
    private static final int GUARDIAN_SECONDS = 120;
    /** adventure/shard_fall stands on model y -14: 1.65 above the ground at scale 1.2 (16 texels per block). */
    private static final double CRYSTAL_Y = 1.65;
    private static final float CRYSTAL_SCALE = 1.2f;

    private final EventParams.ShardFall p;
    private final List<String> pool;
    private final Channels channels = new Channels();
    private final List<Node> nodes = new ArrayList<>();
    private ItemDisplay crystal;
    private int phase; // 0 warn, 1 falling, 2 open, 3 humming (choice), 4 guardian
    private Interaction crystalHit;
    private java.util.UUID guardian;
    private boolean guardianDown;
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
        if (phase == 3) return Messages.get("adventure.event.status.shard_fall_hum");
        if (phase == 4) return Messages.get("adventure.event.status.shard_fall_guardian");
        return Messages.get("adventure.event.status.shard_fall", Text.ph("done", harvested), Text.ph("total", p.shards()));
    }

    @Override
    protected boolean twistLive() {
        return phase >= 2;
    }

    @Override
    protected void onTimeout() {
        if (phase == 4) {
            // the shards are in; the guardian got away with part of them
            rewardScale = 0.75;
            finish(true, "adventure.event.shard_fall.guardian_escaped");
        } else if (phase == 3) {
            finish(true, "adventure.event.end.success.shard_fall");
        } else {
            super.onTimeout();
        }
    }

    @Override
    public void onMobGone(java.util.UUID mob, boolean killed, long now) {
        super.onMobGone(mob, killed, now);
        if (killed && mob.equals(guardian)) guardianDown = true;
    }

    @Override
    public void tick(long now) {
        if (phase == 0) {
            // the circle it will land in, and a light pillar seen from afar
            for (int i = 0; i < 28; i++) {
                double a = Math.PI * 2 * i / 28;
                center.getWorld().spawnParticle(Particle.DUST, center.getX() + Math.cos(a) * IMPACT_RADIUS, center.getY() + 0.15,
                        center.getZ() + Math.sin(a) * IMPACT_RADIUS, 1, 0, 0, 0, 0, GLOW);
            }
            center.getWorld().spawnParticle(Particle.DUST, center.clone().add(0, 0.2, 0), 20, 2, 0.05, 2, 0, GLOW);
            center.getWorld().spawnParticle(Particle.END_ROD, center.clone().add(0, 30, 0), 6, 0.4, 6, 0.4, 0.01);
            long left = WARN_SECONDS * 1000L - (now - phaseAt);
            if (left <= 5000 && left > 4000) say(48, "adventure.event.shard_fall.brace");
            if (left <= 0) fall(now);
            return;
        }
        if (phase == 3) {
            center.getWorld().spawnParticle(Particle.END_ROD, center.clone().add(0, 1.8, 0), 8, 0.5, 1, 0.5, 0.05);
            center.getWorld().playSound(Sound.sound(org.bukkit.Sound.BLOCK_AMETHYST_BLOCK_RESONATE, Sound.Source.AMBIENT, 1f, 0.5f),
                    center.getX(), center.getY(), center.getZ());
            if (now - phaseAt >= CHOICE_SECONDS * 1000L && !channels.targeted("crystal")) {
                finish(true, "adventure.event.end.success.shard_fall");
            }
            return;
        }
        if (phase == 4) {
            if (guardianDown) {
                bonusRolls = 1;
                mapScale = 2;
                finish(true, "adventure.event.shard_fall.guardian_down");
            } else if (pruneMobs() == 0 && !guardianDown) {
                // the guardian vanished without a kill (unloaded): the haul stands, no bonus
                finish(true, "adventure.event.end.success.shard_fall");
            }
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
        if (harvested >= p.shards()) hum(now);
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
            double dist = push.length();
            if (push.lengthSquared() < 0.01) push = new Vector(1, 0, 0);
            pl.setVelocity(push.normalize().multiply(0.9).setY(0.45));
            // only the marked circle hurts: anyone who ignored 20 s of warning takes a quarter of their health
            if (dist <= IMPACT_RADIUS && adv.session(pl) != null) impactHit(pl);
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

    private void impactHit(Player pl) {
        gg.resona.combat.Combatant t = adv.combat().player(pl);
        if (t == null) return;
        adv.combat().deal(gg.resona.combat.DamageRequest.builder(null, t).type(gg.resona.combat.DamageType.ENVIRONMENT)
                .element(gg.resona.combat.Element.VOID).flat(t.maxHealth() * IMPACT_SHARE).environmentCause("falling_block")
                .noThorns(true).noLifeSteal(true).build());
    }

    private void wave() {
        wavesSent++;
        int size = p.waveSize() + Math.max(0, playersNear(48).size() - 1);
        spawnWave(pool, size, () -> spotNear(center, 9, 16), level);
        if (wavesSent > 1) say(64, "adventure.event.shard_fall.wave", Text.ph("wave", wavesSent));
    }

    /** Every shard is in: the crystal hums and anyone may choose to burst it (§2.6). */
    private void hum(long now) {
        phase = 3;
        phaseAt = now;
        crystalHit = keep(Displays.hitbox(center, 1.6f, 3.2f, owner()));
        say(cfg().announceRadius() * 0.5, "adventure.event.shard_fall.hum", Text.ph("seconds", CHOICE_SECONDS));
        toastNear(64, Toast.Kind.QUEST, Messages.get("adventure.event.shard_fall.hum_toast"));
    }

    /** Someone held the crystal: it bursts and its guardian comes out. */
    private void burst(Player who, long now) {
        if (phase != 3) return;
        phase = 4;
        phaseAt = now;
        endsAt = Math.max(endsAt, now + GUARDIAN_SECONDS * 1000L);
        Displays.remove(crystalHit);
        if (crystal != null) Displays.remove(crystal);
        crystal = null;
        contribution.add(who.getUniqueId(), RewardMath.harvestScore(avgMobHealth()), now);
        Location c = center.clone().add(0, 1, 0);
        c.getWorld().spawnParticle(Particle.EXPLOSION_EMITTER, c, 1);
        c.getWorld().spawnParticle(Particle.DUST, c, 160, 3, 1.2, 3, 0, GLOW);
        c.getWorld().playSound(Sound.sound(org.bukkit.Sound.BLOCK_AMETHYST_BLOCK_BREAK, Sound.Source.HOSTILE, 3f, 0.4f), c.getX(), c.getY(), c.getZ());
        int players = Math.max(1, playersNear(48).size());
        double hp = Math.min(RewardMath.MAX_HP_SCALE + 1, 1 + 0.35 * (players - 1));
        gg.resona.mob.SpawnOptions opt = gg.resona.mob.SpawnOptions.builder().tag(tag).zone(adv.mobs().zoneAt(center)).home(center)
                .leash(32).rank(gg.resona.core.balance.Balance.MobRank.CHAMPION).hpScale(hp).build();
        String id = EventDirector.pick(pool);
        gg.resona.mob.MobView v = id == null ? null : adv.mobs().spawn(id, center, level + 1, opt).orElse(null);
        if (v == null) {
            finish(true, "adventure.event.end.success.shard_fall");
            return;
        }
        guardian = v.entity().getUniqueId();
        mobs.add(guardian);
        adv.mobs().glow(v.entity(), org.bukkit.Color.fromRGB(0xB98CFF));
        toastNear(96, Toast.Kind.WARN, Messages.get("adventure.event.shard_fall.guardian", Text.ph("name", Text.mm(v.name()))));
    }

    @Override
    public boolean onInteract(Player pl, Entity e, long now) {
        if (phase == 3 && e.equals(crystalHit)) {
            if (channels.busy(pl)) return true;
            if (channels.targeted("crystal")) {
                pl.sendActionBar(Messages.get("adventure.event.shard_fall.taken"));
                return true;
            }
            channels.start(pl, "crystal", center, 4, 3000, Messages.get("adventure.event.shard_fall.burst"), who -> burst(who, System.currentTimeMillis()));
            return true;
        }
        if (phase != 2) return false;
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
