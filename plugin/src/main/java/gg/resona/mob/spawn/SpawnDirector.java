package gg.resona.mob.spawn;

import gg.resona.core.balance.Balance.MobRank;
import gg.resona.mob.MobConfig;
import gg.resona.mob.SpawnOptions;
import gg.resona.mob.ability.Telegraphs;
import gg.resona.mob.hook.ZoneArea;
import gg.resona.mob.logic.RespawnSlots;
import gg.resona.mob.logic.SpawnBudget;
import gg.resona.mob.logic.SpawnLevels;
import gg.resona.mob.logic.SpawnRules;
import gg.resona.mob.hook.VariantHook;
import gg.resona.mob.model.MobDef;
import gg.resona.mob.model.SpawnGroupDef;
import gg.resona.mob.runtime.ActiveMob;
import gg.resona.mob.runtime.MobEngine;
import gg.resona.mob.runtime.MobRuntime;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import org.bukkit.Bukkit;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.random.RandomGenerator;

/**
 * Natural spawning of custom mobs from spawn groups. Every {@code spawner.interval-ticks} the director visits the
 * groups that have a player inside their area (round-robin so no group starves), fills open slots near those
 * players — never closer than {@code min-player-distance}, never inside anyone's view cone unless farther than
 * {@code view-distance}, only in loaded chunks on safe ground — and respects per-group, per-player, per-chunk and
 * global caps. Dead or despawned slots reopen after the group's respawn delay. Idle mobs that no player has been
 * near for {@code despawn.after-seconds} are removed (engaged mobs never).
 */
public final class SpawnDirector {

    /** Mobs one player can pull from a single group per cycle (smooths bursts after a teleport). */
    private static final int PER_PLAYER_PER_CYCLE = 2;
    private static final int SWEEP_PERIOD = 100;

    private final MobEngine engine;
    private final MobRuntime rt;
    private final Map<String, RespawnSlots> slots = new HashMap<>();
    private long nextCycle;
    private long nextSweep;
    private int cursor;

    public SpawnDirector(MobEngine engine) {
        this.engine = engine;
        this.rt = engine.rt;
    }

    public void tick(long now) {
        MobConfig cfg = rt.config;
        if (now >= nextSweep) {
            nextSweep = now + SWEEP_PERIOD;
            sweep(now, cfg);
        }
        if (!cfg.spawnerEnabled() || now < nextCycle) return;
        nextCycle = now + cfg.spawnerInterval();
        cycle(now, cfg);
    }

    /** Slot bookkeeping: a group mob left the world (death or despawn). */
    public void onRemoved(ActiveMob m) {
        if (m.group == null || m.companion || m.options.minion()) return;
        SpawnGroupDef g = rt.groups.find(m.group).orElse(null);
        long delay = g != null ? g.respawnTicks() : 600;
        slots.computeIfAbsent(m.group, k -> new RespawnSlots()).block(MobRuntime.now(), delay);
    }

    public void clear() {
        slots.clear();
    }

    // ------------------------------------------------------------------ cycle

    private void cycle(long now, MobConfig cfg) {
        List<SpawnGroupDef> groups = new ArrayList<>(rt.groups.all());
        if (groups.isEmpty() || Bukkit.getOnlinePlayers().isEmpty()) return;
        Map<UUID, List<Player>> playersByWorld = new HashMap<>();
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (engine.validTarget(p)) playersByWorld.computeIfAbsent(p.getWorld().getUID(), k -> new ArrayList<>()).add(p);
        }
        if (playersByWorld.isEmpty()) return;
        int budget = cfg.spawnsPerCycle();
        int globalAlive = rt.registry.size();
        int n = groups.size();
        cursor = Math.floorMod(cursor, n);
        RandomGenerator rng = ThreadLocalRandom.current();
        for (int k = 0; k < n && budget > 0; k++) {
            SpawnGroupDef g = groups.get((cursor + k) % n);
            World w = g.world() != null ? Bukkit.getWorld(g.world()) : rt.plugin.mainWorld();
            if (w == null) continue;
            List<Player> worldPlayers = playersByWorld.get(w.getUID());
            if (worldPlayers == null || !g.time().matches(w.getTime())) continue;
            ZoneArea area = g.region() == null && g.anchors().isEmpty() && g.zone() != null ? rt.area(g.zone(), w) : null;
            if (area != null && area.world() != null && !area.world().equals(w)) continue;
            List<Player> near = new ArrayList<>();
            for (Player p : worldPlayers) if (playerNear(g, area, p, cfg)) near.add(p);
            if (near.isEmpty()) continue;
            RespawnSlots rs = slots.computeIfAbsent(g.id(), id -> new RespawnSlots());
            int allowance = SpawnBudget.groupAllowance(g.maxAlive(), rt.registry.groupAlive(g.id()), rs.cooling(now),
                    globalAlive, cfg.globalCap(), budget);
            if (allowance <= 0) continue;
            Collections.shuffle(near);
            List<SpawnRules.Viewer> viewers = viewers(worldPlayers);
            for (Player p : near) {
                if (allowance <= 0) break;
                int nearCount = countNear(g.id(), p, cfg.activationRange());
                int take = Math.min(Math.min(allowance, PER_PLAYER_PER_CYCLE), SpawnBudget.nearPlayerAllowance(g.perPlayer(), nearCount));
                for (int i = 0; i < take; i++) {
                    Location at = findSpot(g, area, w, p, viewers, cfg, rng);
                    if (at == null) break;
                    if (spawnOne(g, at, rng) == null) break;
                    allowance--;
                    budget--;
                    globalAlive++;
                }
            }
        }
        cursor = (cursor + 1) % n;
    }

    private static boolean playerNear(SpawnGroupDef g, ZoneArea area, Player p, MobConfig cfg) {
        Location l = p.getLocation();
        if (l.getY() < g.minY() - 24 || l.getY() > g.maxY() + 24) return false;
        if (!g.anchors().isEmpty()) {
            double r = cfg.activationRange() + g.radius();
            for (SpawnGroupDef.Anchor a : g.anchors()) {
                double dx = a.x() - l.getX(), dz = a.z() - l.getZ();
                if (dx * dx + dz * dz <= r * r) return true;
            }
            return false;
        }
        if (g.region() != null) return g.region().contains(l.getX(), l.getZ());
        return area != null && area.contains(l.getX(), l.getZ());
    }

    private int countNear(String group, Player p, double radius) {
        int[] c = {0};
        Location l = p.getLocation();
        double r2 = radius * radius;
        rt.registry.forEachNear(p.getWorld().getUID(), l.getX(), l.getZ(), radius, m -> {
            if (!group.equals(m.group)) return;
            double dx = m.home.getX() - l.getX(), dz = m.home.getZ() - l.getZ();
            if (dx * dx + dz * dz <= r2) c[0]++;
        });
        return c[0];
    }

    private static List<SpawnRules.Viewer> viewers(List<Player> players) {
        List<SpawnRules.Viewer> out = new ArrayList<>(players.size());
        for (Player p : players) {
            Location e = p.getEyeLocation();
            var d = e.getDirection();
            out.add(new SpawnRules.Viewer(e.getX(), e.getY(), e.getZ(), d.getX(), d.getY(), d.getZ()));
        }
        return out;
    }

    private Location findSpot(SpawnGroupDef g, ZoneArea area, World w, Player p, List<SpawnRules.Viewer> viewers,
                              MobConfig cfg, RandomGenerator rng) {
        Location pl = p.getLocation();
        int clearance = 2;
        for (String id : g.mobs().keySet()) {
            MobDef d = rt.mobs.find(id).orElse(null);
            if (d != null) clearance = Math.max(clearance, d.clearance());
        }
        for (int attempt = 0; attempt < cfg.attempts(); attempt++) {
            double x, z, fixedY = Double.NaN;
            if (!g.anchors().isEmpty()) {
                SpawnGroupDef.Anchor a = nearestAnchor(g, pl, rng);
                double ang = rng.nextDouble() * Math.PI * 2, r = Math.sqrt(rng.nextDouble()) * g.radius();
                x = a.x() + Math.cos(ang) * r;
                z = a.z() + Math.sin(ang) * r;
                if (a.hasY()) fixedY = a.y();
            } else {
                // Behind the player most of the time: the view cone check would reject most frontal points anyway.
                double yaw = Math.toRadians(pl.getYaw());
                double back = Math.atan2(-Math.cos(yaw), Math.sin(yaw)); // look vector is (-sin yaw, cos yaw)
                double ang = rng.nextDouble() < 0.7 ? back + (rng.nextDouble() - 0.5) * Math.PI : rng.nextDouble() * Math.PI * 2;
                double min = cfg.minPlayerDistance(), max = Math.max(min + 4, cfg.activationRange() - 4);
                double r = min + rng.nextDouble() * (max - min);
                x = pl.getX() + Math.cos(ang) * r;
                z = pl.getZ() + Math.sin(ang) * r;
                if (g.region() != null ? !g.region().contains(x, z) : area == null || !area.contains(x, z)) continue;
            }
            int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
            if (!w.isChunkLoaded(bx >> 4, bz >> 4)) continue;
            if (!SpawnBudget.chunkHasRoom(rt.registry.chunkCount(w.getUID(), bx >> 4, bz >> 4), cfg.chunkCap())) continue;
            Integer y = Double.isNaN(fixedY) ? surface(w, bx, bz) : standable(w, bx, (int) Math.floor(fixedY), bz);
            if (y == null || y < g.minY() || y > g.maxY()) continue;
            if (!clear(w, bx, y, bz, clearance)) continue;
            Block feet = w.getBlockAt(bx, y, bz);
            if (g.maxBlockLight() >= 0 && feet.getLightFromBlocks() > g.maxBlockLight()) continue;
            if (!g.biomes().isEmpty() && !g.biomes().contains(w.getBiome(bx, y, bz).getKey().toString())) continue;
            if (!SpawnRules.acceptable(bx + 0.5, y, bz + 0.5, viewers, cfg.minPlayerDistance(), cfg.viewDistance(),
                    cfg.viewCos(), g.announce())) continue;
            return new Location(w, bx + 0.5, y, bz + 0.5, rng.nextFloat() * 360f - 180f, 0);
        }
        return null;
    }

    private static SpawnGroupDef.Anchor nearestAnchor(SpawnGroupDef g, Location pl, RandomGenerator rng) {
        List<SpawnGroupDef.Anchor> close = new ArrayList<>();
        double best = Double.MAX_VALUE;
        SpawnGroupDef.Anchor nearest = g.anchors().getFirst();
        for (SpawnGroupDef.Anchor a : g.anchors()) {
            double dx = a.x() - pl.getX(), dz = a.z() - pl.getZ();
            double d = dx * dx + dz * dz;
            if (d < best) {
                best = d;
                nearest = a;
            }
            if (d <= 96 * 96) close.add(a);
        }
        return close.isEmpty() ? nearest : close.get(rng.nextInt(close.size()));
    }

    /** Feet Y on the surface column, or null for water/lava/leaves/unsafe floors. */
    public static Integer surface(World w, int x, int z) {
        int top = w.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES);
        Block floor = w.getBlockAt(x, top, z);
        if (!safeFloor(floor)) return null;
        return top + 1;
    }

    /** Feet Y near a fixed anchor height (searches 4 blocks down, 2 up). */
    private static Integer standable(World w, int x, int y, int z) {
        for (int dy : new int[]{0, 1, -1, 2, -2, -3, -4}) {
            Block floor = w.getBlockAt(x, y + dy - 1, z);
            if (safeFloor(floor) && MobEngine.passable(floor.getRelative(0, 1, 0))) return y + dy;
        }
        return null;
    }

    private static boolean safeFloor(Block b) {
        if (!b.isSolid() || b.isLiquid()) return false;
        Material t = b.getType();
        return t != Material.MAGMA_BLOCK && t != Material.CACTUS && t != Material.CAMPFIRE && t != Material.SOUL_CAMPFIRE
                && t != Material.POWDER_SNOW && t != Material.SWEET_BERRY_BUSH && !t.name().endsWith("_LEAVES") && !Tag.LOGS.isTagged(t)
                && t != Material.BARRIER;
    }

    public static boolean clear(World w, int x, int y, int z, int height) {
        for (int i = 0; i < height; i++) {
            if (!MobEngine.passable(w.getBlockAt(x, y + i, z))) return false;
        }
        return true;
    }

    private ActiveMob spawnOne(SpawnGroupDef g, Location at, RandomGenerator rng) {
        // zone-wide groups without their own level follow the zone's level gradient (fixed anchors keep their range)
        int local = g.level() == null && g.anchors().isEmpty() ? rt.levelAt(at) : 0;
        MobDef def = pick(g, local, rng);
        if (def == null) return null;
        MobDef base = def;
        VariantHook variants = rt.variantHook();
        if (variants != null) {
            try {
                MobDef v = variants.substitute(def, g, rng);
                if (v != null) def = v;
            } catch (Exception ex) {
                rt.plugin.getLogger().log(java.util.logging.Level.WARNING, "Variant hook failed", ex);
            }
        }
        MobRank rank = null;
        if (def.rank() == MobRank.NORMAL) {
            double r = rng.nextDouble();
            if (r < g.championChance()) rank = MobRank.CHAMPION;
            else if (r < g.championChance() + g.eliteChance()) rank = MobRank.ELITE;
        }
        int level = g.level() != null ? g.level().roll(rng) : SpawnLevels.level(def.level(), local, rng);
        String zone = g.zone() != null ? g.zone() : rt.zoneAt(at);
        ActiveMob m = engine.spawn(def, at, level, SpawnOptions.builder().rank(rank).group(g.id()).zone(zone).home(at).build());
        if (m != null && g.announce()) announce(m);
        if (m != null && def != base && variants != null) {
            try {
                variants.spawned(m.view(false), base);
            } catch (Exception ex) {
                rt.plugin.getLogger().log(java.util.logging.Level.WARNING, "Variant hook failed", ex);
            }
        }
        return m;
    }

    /** Weighted pick among the group's monsters that fit the local level ({@code local} 0 = all); null if none fits. */
    private MobDef pick(SpawnGroupDef g, int local, RandomGenerator rng) {
        List<MobDef> defs = new ArrayList<>();
        List<Double> weights = new ArrayList<>();
        double total = 0;
        for (Map.Entry<String, Double> e : g.mobs().entrySet()) {
            MobDef d = rt.mobs.find(e.getKey()).orElse(null);
            if (d == null || !SpawnLevels.fits(d.level(), local)) continue;
            defs.add(d);
            weights.add(e.getValue());
            total += e.getValue();
        }
        if (defs.isEmpty()) return null;
        double r = rng.nextDouble() * total;
        for (int i = 0; i < defs.size(); i++) {
            r -= weights.get(i);
            if (r <= 0) return defs.get(i);
        }
        return defs.getLast();
    }

    private void announce(ActiveMob m) {
        Location at = m.entity.getLocation();
        Telegraphs.puff(Particle.SCULK_SOUL, at.clone().add(0, 0.5, 0), 40, 1.2, 0.05);
        Telegraphs.impact(at, 0, 4.5, m.def.attackElement());
        for (Player p : at.getWorld().getNearbyPlayers(at, 64)) {
            p.playSound(at, Sound.ENTITY_WARDEN_EMERGE, 0.8f, 1.1f);
            Messages.send(p, "mob.spawn.announce", Text.ph("name", m.displayName()));
        }
    }

    // ------------------------------------------------------------------ despawn

    private void sweep(long now, MobConfig cfg) {
        for (ActiveMob m : rt.registry.snapshot()) {
            if (m.removed || m.engagedSince >= 0 || m.evading || m.target != null) continue;
            if (m.options.tag() != null) continue; // owned by another system (rifts, events)
            boolean spawned = m.group != null || m.options.summoner() != null || m.companion;
            if (!spawned && m.boss == null) continue; // admin spawns stay until killed or unloaded
            long limit = m.boss != null ? cfg.bossDespawnTicks() : cfg.despawnTicks();
            long seen = Math.max(m.lastNearTick, m.spawnTick);
            if (now - seen < limit) continue;
            if (m.boss != null && m.boss.worldBoss) continue; // world bosses expire by lifetime
            if (watched(m, cfg)) continue;
            engine.despawn(m);
        }
    }

    /**
     * Whether removing the mob now could be seen: a player within the despawn range, or one whose client has it loaded
     * and who is not looking well away from it. (The time limit alone removed mobs in front of players who were
     * walking up to them from beyond the range.)
     */
    private boolean watched(ActiveMob m, MobConfig cfg) {
        if (!m.entity.isValid()) return false;
        rt.registry.reindex(m);
        Location at = m.entity.getLocation();
        double r2 = cfg.despawnRange() * cfg.despawnRange();
        java.util.Set<Player> tracking = m.entity.getTrackedBy();
        for (Player p : at.getWorld().getPlayers()) {
            Location eye = p.getEyeLocation();
            double dx = at.getX() - eye.getX(), dz = at.getZ() - eye.getZ();
            if (SpawnRules.seesRemoval(dx, dz, eye.getDirection().getX(), eye.getDirection().getZ(), r2, tracking.contains(p))) {
                m.lastNearTick = Math.max(m.lastNearTick, MobRuntime.now() - (m.boss != null ? cfg.bossDespawnTicks() : cfg.despawnTicks()) + SWEEP_PERIOD);
                return true;
            }
        }
        return false;
    }
}
