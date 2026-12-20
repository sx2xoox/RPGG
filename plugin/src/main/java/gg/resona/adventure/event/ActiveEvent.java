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
    protected long endsAt;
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
    /** The zone's twist (storm, chill, hazard, boon), or null. */
    protected final Twist twist;
    private boolean twistOpen;
    /** Outcome of the players' choices (§2.6): scales XP and gold, extra loot rolls, treasure map chance. */
    protected double rewardScale = 1;
    protected int bonusRolls;
    protected double mapScale = 1;
    /** Last buff credit per (source, target) pair, so a buff spam does not farm credit. */
    private final Map<String, Long> lastBuff = new HashMap<>();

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
        this.twist = Twist.of(this, def.twist());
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

    public long endsAt() {
        return endsAt;
    }

    /** What storms shelter around and hazards gather at: the crystal, the tear, the cart. */
    public Location heart() {
        return center.clone();
    }

    /** Whether the twist runs now (shard falls start theirs at the impact). */
    protected boolean twistLive() {
        return true;
    }

    /** Once a second after {@link #tick}: opens and runs the twist. */
    void twistTick(long now) {
        if (twist == null || done || !twistLive()) return;
        if (!twistOpen) {
            twistOpen = true;
            twist.open(now);
            say(cfg().announceRadius() * 0.5, "adventure.twist." + def.twist().type().id() + "." + def.twist().kind() + ".intro");
        }
        twist.tick(now);
    }

    void twistFastTick(long now) {
        if (twist != null && twistOpen && !done) twist.fastTick(now);
    }

    /** Journal line: the event's own state, then what the twist is doing. */
    public Component statusLine() {
        Component s = status();
        Component tw = twist == null || !twistOpen ? null : twist.status();
        return tw == null ? s : s.append(Component.text(" · ")).append(tw);
    }

    /** Time ran out. Most events fail; a shard fall whose shards are all in keeps its success. */
    protected void onTimeout() {
        finish(false, "adventure.event.end.timeout." + def.type().id());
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

    /** A player took a hit from one of this event's monsters (tanks and taunts earn credit for it). */
    public void onHitTaken(Player victim, double taken, long now) {
        contribution.addSupport(victim.getUniqueId(), RewardMath.tankScore(taken), now);
    }

    /**
     * A player healed or shielded someone fighting here ({@code amount} health restored or damage absorbed), or put a
     * beneficial effect on them ({@code amount} 0). Counts only for allies who are part of the fight: they scored
     * already, or stand within the event's range.
     */
    public void onSupport(Player source, Player target, double amount, boolean buff, long now) {
        if (!contribution.has(target.getUniqueId()) && !near(target, 48)) return;
        if (buff) {
            String k = source.getUniqueId() + ">" + target.getUniqueId();
            Long last = lastBuff.get(k);
            if (last != null && now - last < RewardMath.BUFF_GAP_MS) return;
            lastBuff.put(k, now);
            contribution.addSupport(source.getUniqueId(), RewardMath.buffScore(avgMobHealth()), now);
        } else {
            contribution.addSupport(source.getUniqueId(), RewardMath.healScore(amount), now);
        }
    }

    /** Whether {@code p} is within {@code radius} of the event (its moving marker for caravans and rare monsters). */
    public boolean near(Player p, double radius) {
        Location at = markerLocation();
        return p.getWorld() == at.getWorld() && p.getLocation().distanceSquared(at) <= radius * radius;
    }

    /** Players eligible for credit right now (rare-monster kill credit uses it). */
    public List<UUID> eligibleNow(long now) {
        return contribution.eligible(cfg().minShare(), now, cfg().recentSeconds() * 1000L);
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

    /**
     * Spawns up to {@code desired} monsters from {@code pool} at {@code where} under the event's monster cap. When the
     * cap cuts the wave short (a crowd), the monsters that do spawn carry the missing health (RewardMath.wave).
     */
    protected int spawnWave(List<String> pool, int desired, java.util.function.Supplier<Location> where, int mobLevel) {
        RewardMath.Wave w = RewardMath.wave(desired, cfg().maxMobs() - pruneMobs());
        int n = 0;
        for (int i = 0; i < w.count(); i++) {
            if (spawnMob(EventDirector.pick(pool), where.get(), mobLevel, w.hpScale()) != null) n++;
        }
        return n;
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

    /**
     * Whether this event's mobs ignore leashing. Moving events (the caravan) must: their anchor travels the
     * route, so a home fixed at the start point put later ambushes outside their own leash the moment they
     * spawned and they reset invulnerable instead of fighting. The event despawns them on cleanup.
     */
    protected boolean leashlessMobs() {
        return false;
    }

    /** Spawns an event mob (tagged, leashed to the event). Respects the per-event cap. */
    protected MobView spawnMob(String mobId, Location at, int mobLevel, double hpScale) {
        if (mobs.size() >= cfg().maxMobs() || at == null) return null;
        SpawnOptions opt = SpawnOptions.builder().tag(tag).zone(adv.mobs().zoneAt(at))
                .home(leashlessMobs() ? at : center).leash(48).noLeash(leashlessMobs())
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
                Messages.send(p, "adventure.event.reward.too_little", Text.ph("event", title()),
                        Text.ph("share", Math.round(share * 100)), Text.ph("min", Math.round(cfg().minShare() * 100)));
                continue;
            }
            double f = RewardMath.factor(share);
            boolean first = success && d.bonusDay.getOrDefault(type, -1L) != day;
            long xp = Math.round(RewardMath.xp(level, s.level(), def.rewards().xp(), f, first, success, cfg().failXpShare())
                    * (success ? rewardScale : 1));
            long granted = adv.grantXp(s, xp);
            d.joined.merge(type, 1, Integer::sum);
            Map<String, String> ctx = new HashMap<>();
            ctx.put("event", def.id());
            ctx.put("zone", zone);
            ctx.put("result", success ? "success" : "fail");
            ctx.put("share", Integer.toString((int) Math.round(share * 100)));
            ctx.put("support", Integer.toString((int) Math.round(100 * contribution.supportScore(id) / Math.max(1e-9, contribution.score(id)))));
            if (success) {
                d.won.merge(type, 1, Integer::sum);
                if (first) d.bonusDay.put(type, day);
                long gold = Math.round(RewardMath.gold(def.rewards().goldMin(), def.rewards().goldMax(), f,
                        ThreadLocalRandom.current().nextDouble()) * rewardScale);
                if (gold > 0) adv.wallet().deposit(s, Currency.GOLD, gold, "event:" + def.id());
                Location drop = p.getLocation();
                int rolls = def.rewards().loot() == null ? 0 : (first ? 2 : 1) + bonusRolls;
                for (int i = 0; i < rolls; i++) adv.items().rollAndDrop(def.rewards().loot(), p, drop, level);
                if (ThreadLocalRandom.current().nextDouble() < def.rewards().mapChance() * f * mapScale) director.treasureMap(p, zone);
                long supportPct = Math.round(100 * contribution.supportScore(id) / Math.max(1e-9, contribution.score(id)));
                Messages.send(p, first ? "adventure.event.reward.success_first" : "adventure.event.reward.success",
                        Text.ph("event", title()), Text.ph("xp", granted), Text.ph("coins", gold),
                        Text.ph("share", Math.round(share * 100)),
                        Text.ph("support", supportPct >= 10 ? Messages.get("adventure.event.reward.support", Text.ph("pct", supportPct))
                                : Component.empty()));
            } else {
                Messages.send(p, "adventure.event.reward.failed", Text.ph("event", title()), Text.ph("xp", granted));
            }
            Adv.activity(p, "event:" + type, ctx);
        }
    }
}
