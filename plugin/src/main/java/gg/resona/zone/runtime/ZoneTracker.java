package gg.resona.zone.runtime;

import gg.resona.ResonaPlugin;
import gg.resona.core.event.Activity;
import gg.resona.core.event.CharacterLoadEvent;
import gg.resona.core.event.CharacterUnloadEvent;
import gg.resona.core.event.RpgActivityEvent;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.profile.LevelService;
import gg.resona.profile.PlayerSession;
import gg.resona.zone.ZoneService;
import gg.resona.zone.data.ZoneCharacterData;
import gg.resona.zone.event.ZoneEnterEvent;
import gg.resona.zone.event.ZoneLeaveEvent;
import gg.resona.zone.logic.DangerLevel;
import gg.resona.zone.logic.DiscoveryReward;
import gg.resona.zone.model.PoiDef;
import gg.resona.zone.model.SoundCue;
import gg.resona.zone.model.TitleStyle;
import gg.resona.zone.model.ZoneDef;
import gg.resona.zone.model.ZoneRules;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.WeatherType;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.scheduler.BukkitTask;

import java.time.Duration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Tracks which zone and points of interest each player with a loaded character is in. Movement is checked when the
 * player changes block, throttled per player except in chunks next to a zone players may not enter. Zone changes
 * apply the zone rules, fire {@link ZoneLeaveEvent}/{@link ZoneEnterEvent} and {@code REACH}, show the entry title,
 * and reward first visits. A one-second sweep covers vehicles, ambient sound loops and rule drift.
 */
public final class ZoneTracker implements Listener {

    private static final Set<PlayerTeleportEvent.TeleportCause> PLAYER_TELEPORTS = Set.of(
            PlayerTeleportEvent.TeleportCause.ENDER_PEARL, PlayerTeleportEvent.TeleportCause.CONSUMABLE_EFFECT,
            PlayerTeleportEvent.TeleportCause.END_GATEWAY, PlayerTeleportEvent.TeleportCause.NETHER_PORTAL,
            PlayerTeleportEvent.TeleportCause.END_PORTAL);

    private static final Key ENTER_SOUND = Key.key("minecraft:block.amethyst_block.chime");
    private static final Key DISCOVER_SOUND = Key.key("minecraft:block.bell.resonate");
    private static final Key POI_SOUND = Key.key("minecraft:block.amethyst_block.resonate");
    private static final Key BORDER_SOUND = Key.key("minecraft:block.note_block.bass");

    /** Per-player tracking state; lives from character load to unload. */
    static final class Track {
        final long character;
        ZoneDef zone;
        long lastCheck;
        Location safe;
        final Set<String> pois = new HashSet<>();
        final Map<String, Long> shown = new HashMap<>();
        long borderNotice;
        SoundCue ambient;
        long ambientNext;
        boolean weather;
        boolean time;

        Track(long character) {
            this.character = character;
        }
    }

    private final ResonaPlugin plugin;
    private final ZoneService zones;
    private final Map<UUID, Track> tracks = new LinkedHashMap<>();
    private BukkitTask sweep;

    public ZoneTracker(ResonaPlugin plugin, ZoneService zones) {
        this.plugin = plugin;
        this.zones = zones;
    }

    public void start() {
        sweep = plugin.getServer().getScheduler().runTaskTimer(plugin, this::sweep, 20L, 20L);
        for (PlayerSession s : plugin.sessions().all()) {
            if (s.hasCharacter() && s.isOnline()) begin(s);
        }
    }

    public void stop() {
        if (sweep != null) sweep.cancel();
        for (Map.Entry<UUID, Track> e : tracks.entrySet()) {
            Player p = plugin.getServer().getPlayer(e.getKey());
            if (p != null) resetClientState(p, e.getValue());
        }
        tracks.clear();
    }

    public ZoneDef current(Player p) {
        Track t = tracks.get(p.getUniqueId());
        return t == null ? null : t.zone;
    }

    /** Re-resolves every tracked player after a content reload (zone objects are replaced). */
    public void refreshAll() {
        for (Map.Entry<UUID, Track> e : tracks.entrySet()) {
            Player p = plugin.getServer().getPlayer(e.getKey());
            if (p == null) continue;
            Track t = e.getValue();
            if (t.zone != null) t.zone = zones.zone(t.zone.id()).orElse(null);
            check(p, t, true);
        }
    }

    // ------------------------------------------------------------------ lifecycle events

    @EventHandler(priority = EventPriority.MONITOR)
    public void onCharacterLoad(CharacterLoadEvent e) {
        begin(e.session());
    }

    private void begin(PlayerSession s) {
        Player p = s.player();
        Track t = new Track(s.character().id());
        tracks.put(p.getUniqueId(), t);
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (tracks.get(p.getUniqueId()) == t && p.isOnline()) check(p, t, true);
        });
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onCharacterUnload(CharacterUnloadEvent e) {
        end(e.session().player());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent e) {
        end(e.getPlayer());
    }

    private void end(Player p) {
        Track t = tracks.remove(p.getUniqueId());
        if (t == null) return;
        if (t.zone != null) plugin.getServer().getPluginManager().callEvent(new ZoneLeaveEvent(p, t.zone, null));
        resetClientState(p, t);
    }

    private void resetClientState(Player p, Track t) {
        if (t.weather) p.resetPlayerWeather();
        if (t.time) p.resetPlayerTime();
        if (t.ambient != null) p.stopSound(t.ambient.key(), category(t.ambient));
    }

    // ------------------------------------------------------------------ movement

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent e) {
        if (!e.hasChangedBlock()) return;
        Player p = e.getPlayer();
        Track t = tracks.get(p.getUniqueId());
        if (t == null) return;
        Location to = e.getTo();
        World w = to.getWorld();
        long now = System.currentTimeMillis();
        boolean border = zones.nearBorder(w, to.getBlockX() >> 4, to.getBlockZ() >> 4);
        if (!border && now - t.lastCheck < zones.config().moveThrottleMillis()) return;
        t.lastCheck = now;
        ZoneDef z = zones.zoneAt(to);
        if (z != null && !z.rules().enterable() && !p.hasPermission("resona.zone.bypass")) {
            Location back = t.safe != null && t.safe.getWorld() == w ? t.safe.clone() : e.getFrom().clone();
            back.setYaw(to.getYaw());
            back.setPitch(to.getPitch());
            e.setTo(back);
            borderNotice(p, t, z);
            return;
        }
        t.safe = to.clone();
        update(p, t, z, false);
        pois(p, t, to);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent e) {
        Player p = e.getPlayer();
        Track t = tracks.get(p.getUniqueId());
        if (t == null) return;
        if (PLAYER_TELEPORTS.contains(e.getCause()) && !zones.canEnter(e.getTo()) && !p.hasPermission("resona.zone.bypass")) {
            e.setCancelled(true);
            ZoneDef z = zones.zoneAt(e.getTo());
            if (z != null) borderNotice(p, t, z);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleported(PlayerTeleportEvent e) {
        recheckNextTick(e.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRespawn(PlayerRespawnEvent e) {
        recheckNextTick(e.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onWorldChange(PlayerChangedWorldEvent e) {
        recheckNextTick(e.getPlayer());
    }

    private void recheckNextTick(Player p) {
        Track t = tracks.get(p.getUniqueId());
        if (t == null) return;
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (tracks.get(p.getUniqueId()) == t && p.isOnline()) check(p, t, false);
        });
    }

    private void sweep() {
        long now = System.currentTimeMillis();
        Iterator<Map.Entry<UUID, Track>> it = tracks.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Track> e = it.next();
            Player p = plugin.getServer().getPlayer(e.getKey());
            if (p == null) {
                it.remove();
                continue;
            }
            Track t = e.getValue();
            if (p.isInsideVehicle() || p.isGliding() || p.isRiptiding() || now - t.lastCheck > 2000) check(p, t, false);
            enforce(p, t);
            ambient(p, t, now);
        }
    }

    /** Full re-evaluation at the player's current position. */
    private void check(Player p, Track t, boolean force) {
        Location loc = p.getLocation();
        t.lastCheck = System.currentTimeMillis();
        ZoneDef z = zones.zoneAt(loc);
        if (z != null && !z.rules().enterable() && !p.hasPermission("resona.zone.bypass")) {
            if (p.isInsideVehicle()) p.leaveVehicle();
            Location back = t.safe != null && t.safe.getWorld() == loc.getWorld() ? t.safe.clone() : plugin.spawnLocation();
            p.teleportAsync(back);
            borderNotice(p, t, z);
            return;
        }
        t.safe = loc;
        update(p, t, z, force);
        pois(p, t, loc);
    }

    private void borderNotice(Player p, Track t, ZoneDef z) {
        long now = System.currentTimeMillis();
        if (now - t.borderNotice < zones.config().borderMessageCooldownSeconds() * 1000L) return;
        t.borderNotice = now;
        p.sendActionBar(Messages.get("zone.border.blocked", Text.ph("zone", zones.displayName(z))));
        p.playSound(Sound.sound(BORDER_SOUND, Sound.Source.PLAYER, 0.6f, 0.6f));
    }

    // ------------------------------------------------------------------ zone changes

    private void update(Player p, Track t, ZoneDef z, boolean force) {
        ZoneDef prev = t.zone;
        boolean changed = prev == null ? z != null : z == null || !prev.id().equals(z.id());
        if (!changed) {
            t.zone = z;
            if (force) apply(p, t, z);
            return;
        }
        PlayerSession s = plugin.sessions().active(p);
        if (s == null || s.character().id() != t.character) return;
        if (prev != null) plugin.getServer().getPluginManager().callEvent(new ZoneLeaveEvent(p, prev, z));
        t.zone = z;
        apply(p, t, z);
        if (z == null) return;
        ZoneCharacterData data = s.character().get(ZoneService.DATA);
        // Closed zones (soft border) are only reachable with the bypass permission: never a discovery.
        boolean first = z.rules().enterable() && data.zones.add(z.id());
        plugin.getServer().getPluginManager().callEvent(new ZoneEnterEvent(p, z, prev, first));
        RpgActivityEvent.fire(p, Activity.REACH, z.id(), 1, Map.of("first", Boolean.toString(first), "type", z.type().id()));
        present(p, s, t, z, first);
        if (first) discover(p, s, z);
    }

    /** Applies the zone's rules to the player (game mode, flight, weather, time, ambient loop). */
    private void apply(Player p, Track t, ZoneDef z) {
        ZoneRules r = z == null ? ZoneRules.DEFAULT : z.rules();
        boolean rpg = zones.isRpgWorld(p.getWorld());
        enforce(p, t);
        if (r.weather() == ZoneRules.Weather.CLEAR) {
            p.setPlayerWeather(WeatherType.CLEAR);
            t.weather = true;
        } else if (r.weather() == ZoneRules.Weather.RAIN) {
            p.setPlayerWeather(WeatherType.DOWNFALL);
            t.weather = true;
        } else if (t.weather) {
            p.resetPlayerWeather();
            t.weather = false;
        }
        if (r.locksTime() && rpg) {
            p.setPlayerTime(r.time(), false);
            t.time = true;
        } else if (t.time) {
            p.resetPlayerTime();
            t.time = false;
        }
        SoundCue next = rpg ? r.ambient() : null;
        if (t.ambient != null && (next == null || !t.ambient.key().equals(next.key()))) {
            p.stopSound(t.ambient.key(), category(t.ambient));
        }
        if (next == null) {
            t.ambient = null;
        } else if (t.ambient == null || !t.ambient.key().equals(next.key())) {
            t.ambient = next;
            t.ambientNext = 0;
        }
    }

    /** Game mode and flight, re-applied every sweep so other plugins or commands cannot drift them. */
    private void enforce(Player p, Track t) {
        if (!zones.config().worldRules() || !zones.isRpgWorld(p.getWorld())) return;
        if (p.hasPermission("resona.zone.bypass")) return;
        GameMode gm = p.getGameMode();
        if (gm != GameMode.SURVIVAL && gm != GameMode.ADVENTURE) return;
        ZoneRules r = t.zone == null ? ZoneRules.DEFAULT : t.zone.rules();
        if (zones.config().adventureMode()) {
            GameMode want = r.build() ? GameMode.SURVIVAL : GameMode.ADVENTURE;
            if (gm != want) p.setGameMode(want);
        }
        if (!r.flight() && p.getAllowFlight()) {
            p.setFlying(false);
            p.setAllowFlight(false);
        }
    }

    private void ambient(Player p, Track t, long now) {
        SoundCue a = t.ambient;
        if (a == null || now < t.ambientNext) return;
        p.playSound(Sound.sound(Key.key(a.key()), source(a), a.volume(), a.pitch()));
        t.ambientNext = a.interval() > 0 ? now + a.interval() * 1000L : Long.MAX_VALUE;
    }

    private static Sound.Source source(SoundCue c) {
        try {
            return Sound.Source.valueOf(c.category().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return Sound.Source.AMBIENT;
        }
    }

    private static org.bukkit.SoundCategory category(SoundCue c) {
        try {
            return org.bukkit.SoundCategory.valueOf(c.category().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return org.bukkit.SoundCategory.AMBIENT;
        }
    }

    // ------------------------------------------------------------------ presentation

    /** Level range text colored by how dangerous it is for the player; empty when the zone has no levels. */
    public Component levelText(ZoneDef z, int playerLevel) {
        if (!z.hasLevel()) return Component.empty();
        DangerLevel d = zones.danger(playerLevel, z);
        return Messages.get("zone.level", Text.ph("min", z.levelMin()), Text.ph("max", z.levelMax()))
                .color(Text.color(d.color()));
    }

    private void present(Player p, PlayerSession s, Track t, ZoneDef z, boolean first) {
        TitleStyle style = z.title();
        long now = System.currentTimeMillis();
        Long last = t.shown.get(z.id());
        long cooldown = zones.config().presentationCooldownSeconds() * 1000L;
        if (!first && last != null && now - last < cooldown) return;
        t.shown.put(z.id(), now);
        Component name = zones.displayName(z);
        Component level = levelText(z, s.level());
        Component sub = z.subtitle() == null || z.subtitle().isEmpty() ? Component.empty() : Text.mm(z.subtitle());
        TitleStyle.Mode mode = first && style.mode() == TitleStyle.Mode.NONE ? TitleStyle.Mode.SUBTLE : style.mode();
        if (mode == TitleStyle.Mode.NONE) return;
        if (mode == TitleStyle.Mode.SUBTLE) {
            p.sendActionBar(Messages.get(z.hasLevel() ? "zone.enter.bar_level" : "zone.enter.bar",
                    Text.ph("zone", name), Text.ph("level", level)));
        } else {
            String subKey = first ? (z.hasLevel() ? "zone.enter.discover_level" : "zone.enter.discover")
                    : (z.hasLevel() ? "zone.enter.subtitle_level" : "zone.enter.subtitle");
            Component subtitle = Messages.get(subKey, Text.ph("subtitle", sub), Text.ph("level", level));
            Title.Times times = Title.Times.times(Duration.ofMillis(style.fadeIn() * 50L), Duration.ofMillis(style.stay() * 50L),
                    Duration.ofMillis(style.fadeOut() * 50L));
            p.showTitle(Title.title(Messages.get("zone.enter.title", Text.ph("zone", name)), subtitle, times));
        }
        SoundCue cue = style.sound();
        if (first) p.playSound(Sound.sound(DISCOVER_SOUND, Sound.Source.MASTER, 0.7f, 1.15f));
        else if (cue != null) p.playSound(Sound.sound(Key.key(cue.key()), source(cue), cue.volume(), cue.pitch()));
        else if (mode == TitleStyle.Mode.FULL) p.playSound(Sound.sound(ENTER_SOUND, Sound.Source.MASTER, 0.5f, 0.8f));
    }

    private void discover(Player p, PlayerSession s, ZoneDef z) {
        long xp = DiscoveryReward.xp(z.discoveryXp(), z.levelMin(), s.level());
        long granted = xp > 0 ? plugin.levels().grant(s, xp, LevelService.Source.EVENT) : 0;
        Component name = zones.displayName(z);
        if (granted > 0) Messages.send(p, "zone.discover.chat_xp", Text.ph("zone", name), Text.ph("xp", granted));
        else Messages.send(p, "zone.discover.chat", Text.ph("zone", name));
    }

    // ------------------------------------------------------------------ points of interest

    private void pois(Player p, Track t, Location loc) {
        var near = zones.poisNear(loc);
        if (near.isEmpty() && t.pois.isEmpty()) return;
        String world = loc.getWorld().getName();
        String main = plugin.mainWorld().getName();
        Set<String> inside = new HashSet<>();
        for (PoiDef poi : near) {
            String pw = poi.world() == null ? main : poi.world();
            if (pw.equals(world) && poi.inRange(loc.getX(), loc.getY(), loc.getZ())) inside.add(poi.id());
        }
        for (String id : inside) {
            if (t.pois.contains(id)) continue;
            PoiDef poi = zones.poi(id).orElse(null);
            if (poi != null) enterPoi(p, poi);
        }
        t.pois.clear();
        t.pois.addAll(inside);
    }

    private void enterPoi(Player p, PoiDef poi) {
        PlayerSession s = plugin.sessions().active(p);
        if (s == null) return;
        ZoneCharacterData data = s.character().get(ZoneService.DATA);
        boolean first = data.pois.add(poi.id());
        Map<String, String> ctx = new HashMap<>();
        ctx.put("first", Boolean.toString(first));
        if (poi.zone() != null) ctx.put("zone", poi.zone());
        if (poi.codex() != null) ctx.put("codex", poi.codex());
        RpgActivityEvent.fire(p, Activity.REACH, "poi:" + poi.id(), 1, ctx);
        if (!first) return;
        int min = poi.zone() == null ? 0 : zones.zone(poi.zone()).map(ZoneDef::levelMin).orElse(0);
        long xp = DiscoveryReward.xp(poi.discoveryXp(), min, s.level());
        long granted = xp > 0 ? plugin.levels().grant(s, xp, LevelService.Source.EVENT) : 0;
        Component name = Text.mm(poi.name());
        p.sendActionBar(Messages.get("zone.poi.bar", Text.ph("poi", name)));
        if (granted > 0) Messages.send(p, "zone.poi.chat_xp", Text.ph("poi", name), Text.ph("xp", granted));
        else Messages.send(p, "zone.poi.chat", Text.ph("poi", name));
        p.playSound(Sound.sound(POI_SOUND, Sound.Source.MASTER, 0.8f, 1.3f));
        p.spawnParticle(Particle.END_ROD, p.getLocation().add(0, 1.2, 0), 14, 0.4, 0.6, 0.4, 0.02);
    }
}
