package gg.resona.adventure.event;

import gg.resona.adventure.Adv;
import gg.resona.adventure.fx.Displays;
import gg.resona.adventure.model.EventParams;
import gg.resona.adventure.model.WorldEventDef;
import gg.resona.core.balance.Balance.MobRank;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.hud.Toast;
import gg.resona.mob.MobView;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.joml.Vector3f;

import java.util.List;

/**
 * 불협의 습격: a tear opens and the zone's monsters pour out in waves; the last wave brings a lieutenant. Success when
 * the last wave is down, which closes the tear. Between waves anyone may choose to stitch the tear shut by holding it
 * for {@link #SEAL_MILLIS} (a hit breaks it): the invasion ends at once as a success, but at
 * {@link #SEALED_SCALE} of the XP and gold and without the lieutenant (§2.6). Once the lieutenant is out, the tear
 * cannot be stitched.
 */
final class InvasionEvent extends ActiveEvent {

    private static final Particle.DustOptions RIFT = new Particle.DustOptions(Color.fromRGB(0xB04ADF), 1.8f);
    private static final Particle.DustOptions RIFT_DARK = new Particle.DustOptions(Color.fromRGB(0x2A0F3A), 2.2f);
    /** adventure/rift_tear spans model y -14..30: 2.4 above the ground at scale 1.6 floats it just off the ground. */
    private static final double TEAR_Y = 2.4;
    private static final float TEAR_SCALE = 1.6f;

    private static final long SEAL_MILLIS = 6000;
    private static final double SEALED_SCALE = 0.7;

    private final EventParams.Invasion p;
    private final gg.resona.adventure.fx.Channels channels = new gg.resona.adventure.fx.Channels();
    private org.bukkit.entity.Interaction tearHit;
    private boolean sealHinted;
    private final List<String> pool;
    private ItemDisplay tear;
    private int wave;
    private long nextWaveAt;
    private boolean lastSent;

    InvasionEvent(Adv adv, EventDirector director, WorldEventDef def, Location center, String zone, long now) {
        super(adv, director, def, center, zone, now);
        this.p = def.params(EventParams.Invasion.class);
        this.pool = p.mobs().isEmpty() ? director.zoneMobs(zone) : p.mobs();
        this.nextWaveAt = now + 5000;
    }

    @Override
    public boolean start() {
        if (pool.isEmpty()) return false;
        tear = keep(Displays.item(center.clone().add(0, TEAR_Y, 0), Displays.model("adventure/rift_tear", Material.END_GATEWAY), TEAR_SCALE, owner()));
        tear.setBillboard(Display.Billboard.VERTICAL);
        tear.setBrightness(new Display.Brightness(15, 15));
        tear.setGlowing(true);
        tear.setGlowColorOverride(Color.fromRGB(0xB04ADF));
        tearHit = keep(Displays.hitbox(center.clone().add(0, 0.6, 0), 1.6f, 3.4f, owner()));
        center.getWorld().playSound(Sound.sound(org.bukkit.Sound.BLOCK_END_PORTAL_SPAWN, Sound.Source.HOSTILE, 1.6f, 0.7f),
                center.getX(), center.getY(), center.getZ());
        return true;
    }

    @Override
    public Component status() {
        if (wave == 0) return Messages.get("adventure.event.status.invasion_open");
        return Messages.get("adventure.event.status.invasion", Text.ph("wave", wave), Text.ph("total", p.waves()),
                Text.ph("alive", mobs.size()));
    }

    @Override
    public void tick(long now) {
        Location c = center.clone().add(0, TEAR_Y, 0);
        c.getWorld().spawnParticle(Particle.DUST, c, 24, 0.5, 1.4, 0.5, 0, RIFT);
        c.getWorld().spawnParticle(Particle.DUST, c, 10, 0.3, 1.0, 0.3, 0, RIFT_DARK);
        c.getWorld().spawnParticle(Particle.REVERSE_PORTAL, c, 12, 0.6, 1.4, 0.6, 0.02);
        if (tear != null) Displays.animate(tear, new Vector3f(), 0, TEAR_SCALE + (float) Math.sin(now / 400.0) * 0.08f, 20);
        int alive = pruneMobs();
        if (lastSent) {
            if (alive == 0) {
                c.getWorld().spawnParticle(Particle.END_ROD, c, 60, 0.4, 1.2, 0.4, 0.25);
                c.getWorld().playSound(Sound.sound(org.bukkit.Sound.BLOCK_BEACON_DEACTIVATE, Sound.Source.HOSTILE, 2f, 0.8f),
                        c.getX(), c.getY(), c.getZ());
                finish(true, "adventure.event.end.success.discord_invasion");
            }
            return;
        }
        if (now >= nextWaveAt && alive <= 1) {
            sendWave();
            nextWaveAt = now + 8000;
            if (wave == 1 && !sealHinted && p.waves() > 1) {
                sealHinted = true;
                say(96, "adventure.event.invasion.seal_hint", Text.ph("pct", Math.round(SEALED_SCALE * 100)));
            }
        }
    }

    @Override
    public void fastTick(long now) {
        channels.tick(now);
    }

    @Override
    public boolean onInteract(org.bukkit.entity.Player pl, org.bukkit.entity.Entity e, long now) {
        if (!e.equals(tearHit)) return false;
        if (lastSent) {
            pl.sendActionBar(Messages.get("adventure.event.invasion.seal_too_late"));
            return true;
        }
        if (wave == 0) {
            pl.sendActionBar(Messages.get("adventure.event.invasion.seal_not_yet"));
            return true;
        }
        if (channels.busy(pl) || channels.targeted("tear")) return true;
        channels.start(pl, "tear", center, 4, SEAL_MILLIS, Messages.get("adventure.event.invasion.sealing"), this::seal);
        pl.playSound(Sound.sound(org.bukkit.Sound.BLOCK_RESPAWN_ANCHOR_CHARGE, Sound.Source.PLAYER, 1f, 0.6f));
        return true;
    }

    /** The tear is stitched shut before the lieutenant: success at a reduced reward. */
    private void seal(org.bukkit.entity.Player who) {
        if (done() || lastSent) return;
        long now = System.currentTimeMillis();
        contribution.add(who.getUniqueId(), gg.resona.adventure.logic.RewardMath.harvestScore(avgMobHealth()) * 2, now);
        rewardScale = SEALED_SCALE;
        Location c = center.clone().add(0, TEAR_Y, 0);
        c.getWorld().spawnParticle(Particle.END_ROD, c, 80, 0.3, 1.2, 0.3, 0.2);
        c.getWorld().playSound(Sound.sound(org.bukkit.Sound.BLOCK_RESPAWN_ANCHOR_DEPLETE, Sound.Source.HOSTILE, 2f, 0.7f),
                c.getX(), c.getY(), c.getZ());
        finish(true, "adventure.event.invasion.sealed");
    }

    @Override
    public void onPlayerDamaged(org.bukkit.entity.Player pl) {
        channels.cancel(pl, true);
    }

    @Override
    protected void onCleanup() {
        channels.clear();
    }

    private void sendWave() {
        wave++;
        boolean last = wave >= p.waves();
        int players = Math.max(1, playersNear(64).size());
        int size = p.waveSize() + (players - 1) + (wave - 1);
        Location c = center.clone().add(0, 0.2, 0);
        spawnWave(pool, size, () -> spotNear(center, 2, 6), level);
        if (last) {
            lastSent = true;
            String lt = p.lieutenant() != null ? p.lieutenant() : EventDirector.pick(pool);
            MobView v = spawnMobRanked(lt, spotNear(center, 1, 3));
            toastNear(96, Toast.Kind.WARN, Messages.get("adventure.event.invasion.lieutenant",
                    Text.ph("name", v == null ? Component.empty() : Text.mm(v.name()))));
        } else {
            say(96, "adventure.event.invasion.wave", Text.ph("wave", wave), Text.ph("total", p.waves()));
        }
        c.getWorld().playSound(Sound.sound(org.bukkit.Sound.ENTITY_EVOKER_PREPARE_SUMMON, Sound.Source.HOSTILE, 1.4f, 0.6f),
                c.getX(), c.getY(), c.getZ());
    }

    private MobView spawnMobRanked(String mobId, Location at) {
        if (at == null || mobId == null) return null;
        int players = Math.max(1, playersNear(64).size());
        double hp = Math.min(gg.resona.adventure.logic.RewardMath.MAX_HP_SCALE + 1, 1 + 0.3 * (players - 1));
        gg.resona.mob.SpawnOptions opt = gg.resona.mob.SpawnOptions.builder().tag(tag).zone(adv.mobs().zoneAt(at)).home(center)
                .leash(48).rank(MobRank.CHAMPION).hpScale(hp).build();
        MobView v = adv.mobs().spawn(mobId, at, level + 1, opt).orElse(null);
        if (v != null) mobs.add(v.entity().getUniqueId());
        return v;
    }
}
