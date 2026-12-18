package gg.resona.adventure.event;

import gg.resona.adventure.Adv;
import gg.resona.adventure.AdventureConfig;
import gg.resona.adventure.data.AdventureData;
import gg.resona.adventure.fx.Displays;
import gg.resona.adventure.logic.Contribution;
import gg.resona.adventure.logic.DayClock;
import gg.resona.adventure.logic.RewardMath;
import gg.resona.adventure.model.WorldEventDef;
import gg.resona.core.economy.Currency;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.hud.MarkerKind;
import gg.resona.hud.Toast;
import gg.resona.mob.MobView;
import gg.resona.mob.SpawnOptions;
import gg.resona.profile.PlayerSession;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * One running world event. Owns its display entities and tagged mobs, its participation scores and the compass
 * markers it gave out; {@link #cleanup()} removes all of them. Ticked once a second by the {@link EventDirector}
 * ({@link #fastTick} every 4 ticks for channels and movement). Main thread only.
 */
public abstract class ActiveEvent {

    protected final Adv adv;
    protected final EventDirector director;
    public final WorldEventDef def;
    public final String instance;
    public final String tag;
    public final String zone;
    public final int level;
    protected final Location center;
    public final long startedAt;
    public final long endsAt;
    protected final Contribution contribution = new Contribution();
    protected final List<Entity> displays = new ArrayList<>();
    protected final Set<UUID> mobs = new LinkedHashSet<>();
    private final Set<UUID> marked = new HashSet<>();
    private final Map<UUID, Long> lastSeen = new HashMap<>();
    protected long lastPlayerNear;
    private boolean done;
    /** Total max health of the mobs spawned so far (average for score scaling). */
    private double mobHealthSum;
    private int mobCount;

    protected ActiveEvent(Adv adv, EventDirector director, WorldEventDef def, Location center, String zone, long now) {
        this.adv = adv;
        this.director = director;
        this.def = def;
        this.instance = Long.toString(now, 36) + Integer.toString(ThreadLocalRandom.current().nextInt(36 * 36 * 36), 36);
        this.tag = "adv:" + instance;
        this.zone = zone;
        this.center = center.clone();
        this.level = adv.levelAt(center);
        this.startedAt = now;
        this.endsAt = now + def.duration() * 1000L;
        this.lastPlayerNear = now;
    }

    // ------------------------------------------------------------------ lifecycle

    /** Spawns the opening state. False when the event cannot run here (it is then cleaned up silently). */
    public abstract boolean start();

    /** Once a second while running. */
    public abstract void tick(long now);

    /** Every 4 ticks (channels, movement). */
    public void fastTick(long now) {
    }

    public boolean done() {
        return done;
    }

    public Location center() {
        return center.clone();
    }

    /** Where the compass marker points (moving events override). */
    public Location markerLocation() {
        return center.clone();
    }

    /** Entity the marker follows, or null for a fixed marker. */
    protected Entity markerEntity() {
        return null;
    }

    /** Event title: "공명편 낙하" / the merchant's name. */
    public Component title() {
        return Messages.get("adventure.event.type." + def.type().id());
    }

    public Component zoneName() {
        return adv.zones().zone(zone).map(z -> adv.zones().displayName(z)).orElse(Component.text(zone));
    }

    public long secondsLeft(long now) {
        return Math.max(0, (endsAt - now) / 1000);
    }

    /** One-line state for the journal ("파편 4/6", "3/4번째 무리"). */
    public abstract Component status();

    // ------------------------------------------------------------------ hooks from the listener

    public void onMobDamaged(Player attacker, double amount, long now) {
        contribution.add(attacker.getUniqueId(), amount, now);
    }

    public void onMobGone(UUID mob, boolean killed, long now) {
        mobs.remove(mob);
    }

    /** Right-click on one of this event's entities. True when handled. */
    public boolean onInteract(Player p, Entity e, long now) {
        return false;
    }

    public void onPlayerDamaged(Player p) {
    }

    // ------------------------------------------------------------------ helpers for subclasses

    protected final String owner() {
        return tag;
    }

    protected <E extends Entity> E keep(E e) {
        displays.add(e);
        return e;
    }

    protected AdventureConfig cfg() {
        return adv.config;
    }

    /** Ground column top (feet location) or null when it is water, lava or unsafe. */
    public static Location ground(World w, double x, double z) {
        int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
        if (!w.isChunkLoaded(bx >> 4, bz >> 4)) return null;
        Block top = w.getHighestBlockAt(bx, bz, HeightMap.MOTION_BLOCKING_NO_LEAVES);
        if (top.isLiquid() || !top.getType().isSolid()) return null;
        String n = top.getType().name();
        if (n.contains("MAGMA") || n.contains("CACTUS") || n.contains("CAMPFIRE") || n.endsWith("_LEAVES")) return null;
        Block feet = top.getRelative(0, 1, 0), head = top.getRelative(0, 2, 0);
        if (feet.isLiquid() || head.isLiquid() || feet.getType().isSolid() || head.getType().isSolid()) return null;
        return new Location(w, bx + 0.5, top.getY() + 1, bz + 0.5);
    }

    /** A free ground spot {@code rMin..rMax} blocks from {@code around}, or null after a few tries. */
    protected Location spotNear(Location around, double rMin, double rMax) {
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        for (int i = 0; i < 10; i++) {
            double a = rng.nextDouble(Math.PI * 2), r = rMin + rng.nextDouble() * (rMax - rMin);
            Location l = ground(around.getWorld(), around.getX() + Math.cos(a) * r, around.getZ() + Math.sin(a) * r);
            if (l != null && Math.abs(l.getY() - around.getY()) < 6) return l;
        }
        return null;
    }

    /** Spawns an event mob (tagged, leashed to the event). Respects the per-event cap. */
    protected MobView spawnMob(String mobId, Location at, int mobLevel, double hpScale) {
        if (mobs.size() >= cfg().maxMobs() || at == null) return null;
        SpawnOptions opt = SpawnOptions.builder().tag(tag).zone(adv.mobs().zoneAt(at)).home(center).leash(48)
                .hpScale(hpScale).build();
        MobView v = adv.mobs().spawn(mobId, at, mobLevel, opt).orElse(null);
        if (v == null) return null;
        mobs.add(v.entity().getUniqueId());
        mobHealthSum += v.maxHealth();
        mobCount++;
        return v;
    }

    protected double avgMobHealth() {
        return mobCount == 0 ? Math.max(50, level * 30.0) : mobHealthSum / mobCount;
    }

    /** Drops tracked mobs whose entity disappeared without a kill event (unloaded, despawned). */
    protected int pruneMobs() {
        Iterator<UUID> it = mobs.iterator();
        while (it.hasNext()) {
            Entity e = Bukkit.getEntity(it.next());
            if (e == null || !e.isValid() || (e instanceof LivingEntity le && le.isDead())) it.remove();
        }
        return mobs.size();
    }

    protected List<Player> playersNear(double radius) {
        List<Player> out = new ArrayList<>();
        for (Player p : center.getWorld().getNearbyPlayers(markerLocation(), radius)) {
            if (adv.session(p) != null && !p.isDead()) out.add(p);
        }
        return out;
    }

    protected void say(double radius, String key, net.kyori.adventure.text.minimessage.tag.resolver.TagResolver... r) {
        for (Player p : playersNear(radius)) Messages.send(p, key, r);
    }

    protected void toastNear(double radius, Toast.Kind kind, Component text) {
        for (Player p : playersNear(radius)) adv.toast(p, kind, text, "adv:ev:" + instance);
    }

    // ------------------------------------------------------------------ markers

    /** Gives the compass marker to players who came into range and removes it from those who left. */
    void updateMarkers(long now) {
        double r = cfg().announceRadius();
        Set<UUID> in = new HashSet<>();
        Location at = markerLocation();
        if (!playersNear(r).isEmpty()) lastPlayerNear = now;
        for (Player p : playersNear(r)) {
            in.add(p.getUniqueId());
            lastSeen.put(p.getUniqueId(), now);
            if (marked.add(p.getUniqueId())) {
                Entity follow = markerEntity();
                if (follow != null) adv.hud().trackEntity(p, "adv:ev:" + instance, MarkerKind.EVENT, follow);
                else adv.hud().setMarker(p, "adv:ev:" + instance, MarkerKind.EVENT, at);
                adv.toast(p, Toast.Kind.QUEST, Messages.get("adventure.event.toast.nearby", Text.ph("event", title()),
                        Text.ph("zone", zoneName())), "adv:ev:" + instance);
            }
        }
        for (Iterator<UUID> it = marked.iterator(); it.hasNext(); ) {
            UUID id = it.next();
            if (in.contains(id)) continue;
            Player p = Bukkit.getPlayer(id);
            if (p != null && p.getLocation().getWorld() == at.getWorld() && p.getLocation().distanceSquared(at) < (r + 40) * (r + 40)) continue;
            if (p != null) adv.hud().removeMarker(p, "adv:ev:" + instance);
            it.remove();
        }
    }

    // ------------------------------------------------------------------ end

    /** Ends the event: rewards (if any), message, cleanup. Idempotent. */
    public final void finish(boolean success, String reasonKey) {
        if (done) return;
        done = true;
        long now = System.currentTimeMillis();
        try {
            if (def.type().rewarded()) reward(success, now);
            if (reasonKey != null) say(cfg().announceRadius(), reasonKey, Text.ph("event", title()));
        } catch (Exception ex) {
            adv.plugin.getLogger().log(java.util.logging.Level.SEVERE, "Adventure event " + def.id() + " reward failed", ex);
        }
        cleanup();
    }

    /** Removes everything this event spawned, without rewards. */
    public void cleanup() {
        done = true;
        for (Entity e : displays) Displays.remove(e);
        displays.clear();
        try {
            adv.mobs().despawnTagged(tag);
        } catch (Exception ignored) {
            // mob module stopping
        }
        mobs.clear();
        for (UUID id : marked) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) adv.hud().removeMarker(p, "adv:ev:" + instance);
        }
        marked.clear();
        onCleanup();
    }

    protected void onCleanup() {
    }

    private void reward(boolean success, long now) {
        List<UUID> eligible = contribution.eligible(cfg().minShare(), now, cfg().recentSeconds() * 1000L);
        long day = DayClock.day(now, cfg().zone());
        String type = def.type().id();
        for (UUID id : contribution.participants()) {
            Player p = Bukkit.getPlayer(id);
            PlayerSession s = adv.session(p);
            if (s == null) continue;
            AdventureData d = adv.data(s);
            if (!d.paid.add(instance)) continue;
            if (d.paid.size() > 32) d.paid.remove(d.paid.iterator().next());
            boolean ok = eligible.contains(id);
            double share = contribution.share(id);
            if (!ok) {
                Messages.send(p, "adventure.event.reward.too_little", Text.ph("event", title()));
                continue;
            }
            double f = RewardMath.factor(share);
            boolean first = success && d.bonusDay.getOrDefault(type, -1L) != day;
            long xp = RewardMath.xp(level, s.level(), def.rewards().xp(), f, first, success, cfg().failXpShare());
            long granted = adv.grantXp(s, xp);
            d.joined.merge(type, 1, Integer::sum);
            Map<String, String> ctx = new HashMap<>();
            ctx.put("event", def.id());
            ctx.put("zone", zone);
            ctx.put("result", success ? "success" : "fail");
            ctx.put("share", Integer.toString((int) Math.round(share * 100)));
            if (success) {
                d.won.merge(type, 1, Integer::sum);
                if (first) d.bonusDay.put(type, day);
                long gold = RewardMath.gold(def.rewards().goldMin(), def.rewards().goldMax(), f, ThreadLocalRandom.current().nextDouble());
                if (gold > 0) adv.wallet().deposit(s, Currency.GOLD, gold, "event:" + def.id());
                Location drop = p.getLocation().distanceSquared(center) < 48 * 48 ? p.getLocation() : p.getLocation();
                int rolls = def.rewards().loot() == null ? 0 : first ? 2 : 1;
                for (int i = 0; i < rolls; i++) adv.items().rollAndDrop(def.rewards().loot(), p, drop, level);
                if (ThreadLocalRandom.current().nextDouble() < def.rewards().mapChance() * f) director.treasureMap(p, zone);
                Messages.send(p, first ? "adventure.event.reward.success_first" : "adventure.event.reward.success",
                        Text.ph("event", title()), Text.ph("xp", granted), Text.ph("coins", gold),
                        Text.ph("share", Math.round(share * 100)));
            } else {
                Messages.send(p, "adventure.event.reward.failed", Text.ph("event", title()), Text.ph("xp", granted));
            }
            Adv.activity(p, "event:" + type, ctx);
        }
    }
}
