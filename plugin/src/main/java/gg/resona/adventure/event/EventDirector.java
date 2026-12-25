package gg.resona.adventure.event;

import gg.resona.adventure.Adv;
import gg.resona.adventure.AdventureConfig;
import gg.resona.adventure.fx.Displays;
import gg.resona.adventure.logic.EventPicker;
import gg.resona.adventure.model.EventType;
import gg.resona.adventure.model.WorldEventDef;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.mob.model.MobDef;
import gg.resona.mob.model.SpawnGroupDef;
import gg.resona.zone.model.ZoneDef;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.BiConsumer;

/**
 * Starts, ticks and ends world events. Every {@code check-seconds} it looks at the zones that have players in them,
 * and for each open zone (global cap, zone cap, gap since the zone's last event) rolls {@code start-chance} and picks
 * a weighted event off cooldown, placed {@code place-min..place-max} blocks from a random player of that zone.
 * Nothing is persisted: a restart drops running events and the boot sweep removes their entities.
 */
public final class EventDirector {

    private final Adv adv;
    private final Map<String, ActiveEvent> active = new LinkedHashMap<>();
    /** zone → event id → last end (ms; while running, its start so the same event cannot open twice). */
    private final Map<String, Map<String, Long>> lastStart = new HashMap<>();
    /** zone → when its last event ended (ms); the zone gap and the per-event cooldowns run from the end (§2.3). */
    private final Map<String, Long> lastZoneEnd = new HashMap<>();
    private final long bootAt = System.currentTimeMillis();
    private long nextCheck;
    private BiConsumer<Player, String> mapGiver = (p, z) -> { };

    public EventDirector(Adv adv) {
        this.adv = adv;
        this.nextCheck = bootAt + adv.config.bootDelaySeconds() * 1000L;
    }

    public void mapGiver(BiConsumer<Player, String> giver) {
        this.mapGiver = giver;
    }

    void treasureMap(Player p, String zone) {
        mapGiver.accept(p, zone);
    }

    public Collection<ActiveEvent> active() {
        return Collections.unmodifiableCollection(active.values());
    }

    public Optional<ActiveEvent> byInstance(String instance) {
        return Optional.ofNullable(active.get(instance));
    }

    /** Event owning a tag ({@code adv:<instance>}), or null. */
    public @Nullable ActiveEvent byTag(String tag) {
        if (tag == null || !tag.startsWith("adv:")) return null;
        return active.get(tag.substring(4));
    }

    /** Event owning a display/hitbox/NPC entity, or null. */
    public @Nullable ActiveEvent byEntity(Entity e) {
        if (!Displays.isOurs(e)) return null;
        return byTag(Displays.owner(e));
    }

    // ------------------------------------------------------------------ ticking

    /** Once a second. */
    public void tick() {
        long now = System.currentTimeMillis();
        for (ActiveEvent ev : List.copyOf(active.values())) {
            if (!ev.done()) {
                try {
                    ev.updateMarkers(now);
                    ev.tick(now);
                    ev.twistTick(now);
                    if (!ev.done() && now >= ev.endsAt()) ev.onTimeout();
                    else if (!ev.done() && now - ev.lastPlayerNear > adv.config.abandonSeconds() * 1000L) {
                        ev.finish(false, null);
                    }
                } catch (Exception ex) {
                    adv.plugin.getLogger().log(java.util.logging.Level.SEVERE, "Adventure event " + ev.def.id() + " failed; removing", ex);
                    ev.cleanup();
                }
            }
            if (ev.done()) ended(ev, now);
        }
        if (now >= nextCheck) {
            nextCheck = now + adv.config.checkSeconds() * 1000L;
            if (adv.config.eventsEnabled()) {
                try {
                    roll(now);
                } catch (Exception ex) {
                    adv.plugin.getLogger().log(java.util.logging.Level.WARNING, "Adventure event roll failed", ex);
                }
            }
        }
    }

    /** Every 4 ticks. */
    public void fastTick() {
        long now = System.currentTimeMillis();
        for (ActiveEvent ev : List.copyOf(active.values())) {
            if (ev.done()) continue;
            try {
                ev.fastTick(now);
                ev.twistFastTick(now);
            } catch (Exception ex) {
                adv.plugin.getLogger().log(java.util.logging.Level.SEVERE, "Adventure event " + ev.def.id() + " failed; removing", ex);
                ev.cleanup();
            }
        }
    }

    private void roll(long now) {
        AdventureConfig c = adv.config;
        Map<String, List<Player>> byZone = new HashMap<>();
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (adv.session(p) == null || p.isDead() || !adv.zones().isRpgWorld(p.getWorld())) continue;
            if (adv.zones().isSafe(p.getLocation())) continue;
            String z = adv.zoneId(p.getLocation());
            var den = z == null ? null : gg.resona.zone.build.Planners.get(z);
            if (den != null && den.own() != null) continue;      // a boss's den or a duel ring: nothing else happens there
            if (z != null) byZone.computeIfAbsent(z, k -> new ArrayList<>()).add(p);
        }
        List<String> zones = new ArrayList<>(byZone.keySet());
        Collections.shuffle(zones);
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        for (String zone : zones) {
            // a crowded zone may carry a second event at once (§2.3), so a busy evening is not one fight for thirty
            int zoneCap = EventPicker.zoneCap(c.zoneCap(), c.busyZoneCap(), c.busyPlayers(), byZone.get(zone).size());
            EventPicker.Limits limits = new EventPicker.Limits(c.globalCap(), zoneCap, c.zoneGapSeconds() * 1000L);
            if (!EventPicker.zoneOpen(limits, active.size(), zoneCount(zone), lastZoneEnd.getOrDefault(zone, 0L), now)) continue;
            if (rng.nextDouble() >= c.startChance()) continue;
            List<Player> here = byZone.get(zone);
            WorldEventDef def = EventPicker.pick(List.copyOf(adv.events.all()), zone, here.size(),
                    lastStart.getOrDefault(zone, Map.of()), now, rng);
            if (def == null) continue;
            Player anchor = here.get(rng.nextInt(here.size()));
            Location at = place(anchor.getLocation(), zone, c.placeMin(), c.placeMax());
            if (at != null) start(def, at, zone);
        }
    }

    private int zoneCount(String zone) {
        int n = 0;
        for (ActiveEvent e : active.values()) if (e.zone.equals(zone)) n++;
        return n;
    }

    /** A dry, unsafe-free ground spot of the same zone near {@code around}, away from other events. */
    public @Nullable Location place(Location around, String zone, double rMin, double rMax) {
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        for (int i = 0; i < 16; i++) {
            double a = rng.nextDouble(Math.PI * 2), r = rMin + rng.nextDouble() * Math.max(1, rMax - rMin);
            Location l = ActiveEvent.ground(around.getWorld(), around.getX() + Math.cos(a) * r, around.getZ() + Math.sin(a) * r);
            if (l == null || adv.zones().isSafe(l) || !zone.equals(adv.zoneId(l))) continue;
            if (Math.abs(l.getY() - around.getY()) > 24 || !gentle(l)) continue;
            boolean clear = true;
            for (ActiveEvent e : active.values()) {
                if (e.center.getWorld() == l.getWorld() && e.center.distanceSquared(l) < 64 * 64) clear = false;
            }
            if (clear) return l;
        }
        return null;
    }

    /** Starts an event at {@code at}; null when the event refused the spot. */
    public @Nullable ActiveEvent start(WorldEventDef def, Location at, String zone) {
        long now = System.currentTimeMillis();
        ActiveEvent ev = switch (def.type()) {
            case SHARD_FALL -> new ShardFallEvent(adv, this, def, at, zone, now);
            case DISCORD_INVASION -> new InvasionEvent(adv, this, def, at, zone, now);
            case CARAVAN_ESCORT -> new CaravanEvent(adv, this, def, at, zone, now);
            case RARE_MONSTER -> new RareMonsterEvent(adv, this, def, at, zone, now);
            case WANDERING_MERCHANT -> new MerchantEvent(adv, this, def, at, zone, now);
        };
        boolean ok;
        try {
            ok = ev.start();
        } catch (Exception ex) {
            adv.plugin.getLogger().log(java.util.logging.Level.SEVERE, "Adventure event " + def.id() + " failed to start", ex);
            ok = false;
        }
        if (!ok) {
            ev.cleanup();
            return null;
        }
        active.put(ev.instance, ev);
        lastStart.computeIfAbsent(zone, k -> new HashMap<>()).put(def.id(), now);
        lastZoneEnd.put(zone, now);
        if (def.type() == EventType.RARE_MONSTER || def.type() == EventType.DISCORD_INVASION) {
            // only people within the announce radius hear of it (§2.3); a rare monster is quiet news
            double r = def.type() == EventType.RARE_MONSTER ? adv.config.announceRadius() * 0.5 : adv.config.announceRadius();
            for (Player p : at.getWorld().getNearbyPlayers(at, r)) {
                if (adv.session(p) == null) continue;
                Messages.send(p, "adventure.event.announce." + def.type().id(), Text.ph("event", ev.title()),
                        Text.ph("zone", ev.zoneName()));
            }
        }
        ev.updateMarkers(now);
        return ev;
    }

    /** Ends one event now (admin). */
    public boolean stop(String instance, boolean success) {
        ActiveEvent ev = active.get(instance);
        if (ev == null) return false;
        ev.finish(success, success ? "adventure.event.end.forced" : null);
        ended(ev, System.currentTimeMillis());
        return true;
    }

    /** Forgets a finished event; its zone's gap and its own cooldown count from now. */
    private void ended(ActiveEvent ev, long now) {
        if (active.remove(ev.instance) == null) return;
        lastStart.computeIfAbsent(ev.zone, k -> new HashMap<>()).put(ev.def.id(), now);
        lastZoneEnd.put(ev.zone, now);
    }

    /** No more than 2 blocks up or down to the ground 3 blocks away in each direction (§2.3: slope ≤ 2). */
    private static boolean gentle(Location l) {
        int[][] around = {{3, 0}, {-3, 0}, {0, 3}, {0, -3}};
        for (int[] d : around) {
            Location g = ActiveEvent.ground(l.getWorld(), l.getX() + d[0], l.getZ() + d[1]);
            if (g == null || Math.abs(g.getY() - l.getY()) > 2) return false;
        }
        return true;
    }

    /** Removes every running event without rewards (reload / disable). */
    public void stopAll() {
        for (ActiveEvent ev : List.copyOf(active.values())) ev.cleanup();
        active.clear();
    }

    // ------------------------------------------------------------------ mob pools

    /** Mob ids of a zone's spawn groups (normal and elite rank defs only, no world bosses or variants). */
    public List<String> zoneMobs(String zone) {
        ZoneDef z = adv.zones().zone(zone).orElse(null);
        List<String> keys = new ArrayList<>();
        keys.add(zone);
        if (z != null) keys.addAll(z.aliases());
        List<String> out = new ArrayList<>();
        for (SpawnGroupDef g : adv.mobs().groups()) {
            if (!keys.contains(g.zone())) continue;
            for (String id : g.mobs().keySet()) {
                MobDef d = adv.mobs().def(id).orElse(null);
                if (d == null || d.isBoss() || d.rank() == gg.resona.core.balance.Balance.MobRank.WORLD_BOSS || d.tags().contains("variant") || d.tags().contains("rare")) continue;
                if (!out.contains(id)) out.add(id);
            }
        }
        return out;
    }

    public static String pick(List<String> ids) {
        return ids.isEmpty() ? null : ids.get(ThreadLocalRandom.current().nextInt(ids.size()));
    }

    /** Players taking part in any running event (for the journal). */
    public List<ActiveEvent> near(Player p, double radius) {
        List<ActiveEvent> out = new ArrayList<>();
        for (ActiveEvent e : active.values()) {
            Location l = e.markerLocation();
            if (l.getWorld() == p.getWorld() && l.distanceSquared(p.getLocation()) <= radius * radius) out.add(e);
        }
        return out;
    }
}
