package gg.resona.mob.boss;

import gg.resona.activity.logic.Days;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Keys;
import gg.resona.mob.MobConfig;
import gg.resona.mob.SpawnOptions;
import gg.resona.mob.ability.Telegraphs;
import gg.resona.mob.logic.WorldBossMath;
import gg.resona.mob.body.BodySpec;
import gg.resona.mob.model.MobDef;
import gg.resona.mob.runtime.ActiveMob;
import gg.resona.mob.runtime.MobEngine;
import gg.resona.mob.runtime.MobRuntime;
import gg.resona.profile.DataKey;
import gg.resona.profile.PlayerSession;
import gg.resona.zone.ZoneService;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The region bosses (docs/modules/region_bosses.md): one old beast per region, at home in its den. It is there when
 * someone comes near, wakes when they step inside, and is back half an hour after it was killed. Each character gets its
 * full reward once a day; after that only the material.
 */
public final class RegionBosses {

    /** Owner tag of a den's boss: this and the mob id (the same mob spawned by an admin is no region boss). */
    public static final String TAG = "region:";
    /** Suffix of the loot table for a second kill on the same day. */
    public static final String AGAIN = "_again";
    static final DataKey<Claims> CLAIMS = DataKey.character("mob.region_bosses", Claims.class, Claims::new);

    /** How near a player must be for the beast to be at home, and how far above or below its floor still counts as inside. */
    private static final double NEAR = 48, LEVEL = 9;
    /** Blocks between the arena's edge and the room's wall. */
    private static final double RIM = 5;

    /** Day of the last full reward by mob id. */
    public static final class Claims {
        public Map<String, String> day = new HashMap<>();
        public Map<String, Integer> kills = new HashMap<>();
    }

    private static final class Den {
        UUID alive;
        long back;
        final Set<UUID> told = new HashSet<>();
        /** Spare Leg only: what looks like a second bridge. */
        final List<ItemDisplay> decoy = new ArrayList<>();
    }

    private final MobEngine engine;
    private final MobRuntime rt;
    private final Map<String, Den> dens = new HashMap<>();

    public RegionBosses(MobEngine engine) {
        this.engine = engine;
        this.rt = engine.rt;
    }

    public static String today(MobRuntime rt) {
        return Days.day(System.currentTimeMillis(), rt.config.worldBoss().timezone());
    }

    /** Takes the day's full reward of this boss; false when it was already taken today. */
    public static boolean claim(PlayerSession s, String mob, String day) {
        return claim(s.character().get(CLAIMS), mob, day);
    }

    static boolean claim(Claims c, String mob, String day) {
        c.kills.merge(mob, 1, Integer::sum);
        return !day.equals(c.day.put(mob, day));
    }

    /** Killed for good: it stays away for a while. */
    public void killed(ActiveMob m) {
        Den d = dens.get(m.def.id());
        if (d == null || !of(m)) return;
        d.alive = null;
        d.back = System.currentTimeMillis() + rt.config.regionBoss().respawnMinutes() * 60_000L;
        for (Player p : engine.bosses.viewers(m)) d.told.add(p.getUniqueId());   // they know why the den is empty
    }

    /** Whether this mob is the beast of a den. */
    public static boolean of(ActiveMob m) {
        return (TAG + m.def.id()).equals(m.options.tag());
    }

    /** Lets a killed boss come back at once (admin). */
    public boolean back(String mob) {
        Den d = dens.get(mob);
        if (d == null) return false;
        d.back = 0;
        return true;
    }

    public void clear() {
        for (Den d : dens.values()) fold(d);
        dens.clear();
    }

    /** Twice a second. */
    public void tick() {
        ZoneService zones = rt.plugin.services().find(ZoneService.class).orElse(null);
        if (zones == null) return;
        for (MobConfig.RegionBossEntry e : rt.config.regionBoss().bosses()) {
            MobDef def = rt.mobs.find(e.mob()).orElse(null);
            Location home = zones.anchor(e.site() + ".boss").orElse(null);
            if (def == null || def.boss() == null || home == null || home.getWorld() == null) continue;
            tick(e, def, dens.computeIfAbsent(e.mob(), k -> new Den()), home, zones.anchor(e.site() + ".decoy").orElse(null));
        }
    }

    private void tick(MobConfig.RegionBossEntry e, MobDef def, Den d, Location home, Location decoy) {
        World w = home.getWorld();
        if (!w.isChunkLoaded(home.getBlockX() >> 4, home.getBlockZ() >> 4)) {
            d.decoy.clear();                                               // gone with the chunk
            return;
        }
        double room = def.boss().arenaRadius() - RIM;
        List<Player> near = new ArrayList<>(), inside = new ArrayList<>();
        for (Player p : w.getPlayers()) {
            double dist = flat(p.getLocation(), home);
            if (dist > NEAR || !engine.validTarget(p)) continue;
            near.add(p);
            if (dist < room && Math.abs(p.getY() - home.getY()) < LEVEL) inside.add(p);
        }
        d.told.removeIf(id -> near.stream().noneMatch(p -> p.getUniqueId().equals(id)));
        ActiveMob m = d.alive == null ? null : rt.registry.get(d.alive);
        if (m == null || m.removed) {
            d.alive = null;
            if (near.isEmpty()) {
                fold(d);
                return;
            }
            long left = d.back - System.currentTimeMillis();
            if (left > 0) {
                fold(d);
                for (Player p : inside) if (d.told.add(p.getUniqueId())) empty(p, def, left);
                return;
            }
            Player first = inside.isEmpty() ? null : inside.getFirst();
            if (decoy != null) {
                for (Player p : near) if (first == null && onto(p, decoy, home)) first = p;
                if (first == null) {
                    if (d.decoy.isEmpty()) unfold(d, def, decoy);
                    return;
                }
            }
            m = spawn(e, def, home, decoy == null || inside.contains(first) ? home : decoy);
            if (m == null) return;
            d.alive = m.uuid;
            fold(d);
            if (decoy != null) wake(m, decoy, first);
        }
        if (m.engagedSince < 0 && !m.evading && !inside.isEmpty()) engine.brain.engage(m, inside.getFirst(), MobRuntime.now());
        if (m.engagedSince >= 0) {
            var set = rt.config.regionBoss();
            double scale = WorldBossMath.healthScale(Math.min(set.maxPlayers(), inside.size()), set.healthPerPlayer(),
                    1 + set.healthPerPlayer() * (set.maxPlayers() - 1));
            if (scale > m.healthScale() + 1e-6) m.healthScale(scale);
        }
    }

    private ActiveMob spawn(MobConfig.RegionBossEntry e, MobDef def, Location home, Location at) {
        return engine.spawn(def, at, def.level().max(), SpawnOptions.builder().tag(TAG + e.mob()).home(home).build());
    }

    private static void empty(Player p, MobDef def, long left) {
        Messages.send(p, "mob.region.empty", Text.ph("name", Text.mm("<c:legendary>" + Text.escape(def.name()) + "</c:legendary>")),
                Text.ph("time", WorldBossScheduler.time(Math.max(1, left / 1000))));
    }

    private static double flat(Location a, Location b) {
        return Math.hypot(a.getX() - b.getX(), a.getZ() - b.getZ());
    }

    // ------------------------------------------------------------------ a bridge that is none

    /** Blocks from the shelf to the far posts, and the drawn length of one link. */
    static final double SPAN = 10.5, LINK = 1.95;

    /** Whether someone has set foot on the false bridge or stands at its far end about to. */
    static boolean onto(double x, double z, double fromX, double fromZ, double outX, double outZ) {
        double vx = x - fromX, vz = z - fromZ, along = vx * outX + vz * outZ, side = Math.abs(vx * outZ - vz * outX);
        return along > -1 && along < SPAN + 1.6 && side < 2.6;
    }

    private static boolean onto(Player p, Location decoy, Location home) {
        Vector out = decoy.getDirection();
        return Math.abs(p.getY() - home.getY()) < 5 && onto(p.getX(), p.getZ(), decoy.getX(), decoy.getZ(), out.getX(), out.getZ());
    }

    private void unfold(Den d, MobDef def, Location decoy) {
        MobDef seg = rt.mobs.find(def.id() + "_seg").orElse(null);
        if (seg == null || !engine.bodies.drawable(seg.body())) return;
        Vector out = decoy.getDirection();
        double yaw = Math.atan2(-out.getX(), out.getZ());
        for (double r = 0.8; r < SPAN + 0.6; r += LINK) {
            double sag = Math.sin(Math.PI * r / SPAN) * 0.7;
            Location at = decoy.clone().add(out.getX() * r, -1.55 - sag, out.getZ() * r);
            at.setYaw(0);
            at.setPitch(0);
            for (BodySpec.Part p : seg.body().parts()) d.decoy.add(part(p, at, (float) yaw));
        }
    }

    private ItemDisplay part(BodySpec.Part p, Location at, float yaw) {
        return at.getWorld().spawn(at, ItemDisplay.class, e -> {
            e.setPersistent(false);
            e.getPersistentDataContainer().set(Keys.TRANSIENT, PersistentDataType.BYTE, (byte) 1);
            e.setItemStack(gg.resona.core.util.ItemBuilder.of(Material.PAPER).model(p.model()).build());
            e.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            e.setBillboard(Display.Billboard.FIXED);
            e.setViewRange(1);
            Transformation t = gg.resona.mob.body.BodyMath.transform(p, 1, (float) Math.toDegrees(yaw), 0, 0, 0, 0, 1);
            e.setTransformation(new Transformation(new Vector3f(t.getTranslation()), new Quaternionf(t.getLeftRotation()),
                    new Vector3f(t.getScale()), new Quaternionf(t.getRightRotation())));
        });
    }

    private static void fold(Den d) {
        for (ItemDisplay e : d.decoy) if (e.isValid()) e.remove();
        d.decoy.clear();
    }

    /** The bridge lifts its head. */
    private void wake(ActiveMob m, Location decoy, Player first) {
        Telegraphs.puff(Particle.CLOUD, decoy, 24, 1.2, 0.05);
        decoy.getWorld().playSound(decoy, Sound.BLOCK_CHAIN_BREAK, 2f, 0.5f);
        if (first != null) engine.brain.engage(m, first, MobRuntime.now());
    }
}
