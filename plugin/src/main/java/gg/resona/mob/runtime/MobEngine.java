package gg.resona.mob.runtime;

import gg.resona.combat.Combatant;
import gg.resona.combat.CombatantResolver;
import gg.resona.combat.Contributions;
import gg.resona.core.balance.Balance.MobRank;
import gg.resona.mob.SpawnOptions;
import gg.resona.mob.ability.AbilityRunner;
import gg.resona.mob.ability.Hazards;
import gg.resona.mob.ability.Projectiles;
import gg.resona.mob.affix.AffixEngine;
import gg.resona.mob.boss.BossManager;
import gg.resona.mob.boss.WorldBossScheduler;
import gg.resona.mob.display.Nameplates;
import gg.resona.mob.model.MobDef;
import gg.resona.mob.model.SoundSpec;
import gg.resona.mob.spawn.SpawnDirector;
import gg.resona.profile.SessionRegistry;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;

/**
 * Hub of the mob runtime: owns the subsystems, runs the single scheduler task and is the combat resolver for every
 * custom mob. All methods run on the main thread.
 */
public final class MobEngine implements CombatantResolver {

    public final MobRuntime rt;
    public final MobFactory factory;
    public final Nameplates plates;
    public final Projectiles projectiles;
    public final Hazards hazards;
    public final AbilityRunner abilities;
    public final MobBrain brain;
    public final Locomotion locomotion;
    public final AffixEngine affixes;
    public final BossManager bosses;
    /** Timed blows and stage props of the bosses' own rules. */
    public final gg.resona.mob.rule.Blows blows;
    public final gg.resona.mob.rule.Props props;
    public final SpawnDirector spawner;
    public final WorldBossScheduler worldBosses;
    public final gg.resona.mob.boss.RegionBosses regionBosses;
    /** Original display bodies (docs/modules/mob_bodies.md). */
    public final gg.resona.mob.body.BodyRigs bodies;
    private final SessionRegistry sessions;
    private BukkitTask task;
    private final Set<String> failedSystems = new HashSet<>();

    public MobEngine(MobRuntime rt) {
        this.rt = rt;
        this.sessions = rt.plugin.sessions();
        this.factory = new MobFactory(rt);
        this.plates = new Nameplates(rt);
        this.projectiles = new Projectiles(rt, factory);
        this.hazards = new Hazards(rt);
        this.abilities = new AbilityRunner(this);
        this.brain = new MobBrain(this);
        this.locomotion = new Locomotion(this);
        this.affixes = new AffixEngine(this);
        this.bosses = new BossManager(this);
        this.blows = new gg.resona.mob.rule.Blows(this);
        this.props = new gg.resona.mob.rule.Props(this);
        this.spawner = new SpawnDirector(this);
        this.worldBosses = new WorldBossScheduler(this);
        this.regionBosses = new gg.resona.mob.boss.RegionBosses(this);
        this.bodies = new gg.resona.mob.body.BodyRigs(rt.models, () -> 1.0f);
        factory.onCreated(this::init);
    }

    private void init(ActiveMob m) {
        long now = MobRuntime.now();
        if ((m.rank == MobRank.BOSS || m.rank == MobRank.WORLD_BOSS) && m.def.boss() != null) bosses.init(m, now);
        abilities.rebuild(m, now);
        affixes.init(m, now);
        bodies.attach(m); // before the plate: plate_lift
        plates.create(m);
        brain.wake(m, now);
    }

    // ------------------------------------------------------------------ lifecycle

    public void start() {
        if (task != null) return;
        task = Bukkit.getScheduler().runTaskTimer(rt.plugin, this::tick, 1L, 1L);
    }

    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        for (ActiveMob m : rt.registry.snapshot()) despawn(m);
        projectiles.clear();
        hazards.clear();
        blows.clear();
        props.clear();
        gg.resona.mob.ability.Omens.clear();
        bosses.clear();
        worldBosses.clear();
        regionBosses.clear();
        bodies.clear();
        rt.registry.clear();
    }

    private void tick() {
        long now = MobRuntime.now();
        run("projectiles", projectiles::tick);
        run("hazards", () -> hazards.tick(now));
        run("abilities", () -> abilities.tick(now));
        run("blows", () -> blows.tick(now));
        run("props", () -> props.tick(now));
        run("rules", () -> bosses.rules(now));
        run("omens", gg.resona.mob.ability.Omens::tick);
        if (now % MobBrain.PERIOD == 0) run("brain", () -> brain.tick(now));
        if (now % 4 == 0) run("bosses", () -> bosses.tick(now));
        run("locomotion", () -> locomotion.tick(brain.awake(), now));
        run("spawner", () -> spawner.tick(now));
        if (now % 20 == 10) run("world bosses", worldBosses::tick);
        if (now % 10 == 5) run("region bosses", regionBosses::tick);
        run("nameplates", () -> plates.tick(brain.awake(), now));
        run("bodies", () -> bodies.tick(brain.awake()));
    }

    private void run(String system, Runnable r) {
        try {
            r.run();
        } catch (Exception ex) {
            // Log each failing subsystem once per enable; the others keep running.
            if (failedSystems.add(system)) {
                rt.plugin.getLogger().log(Level.SEVERE, "Mob " + system + " tick failed", ex);
            }
        }
    }

    // ------------------------------------------------------------------ targets & placement

    /** Players mobs may target and hurt: online, alive, survival/adventure, with a loaded character. */
    public boolean validTarget(Player p) {
        if (p == null || !p.isOnline() || p.isDead() || !p.isValid()) return false;
        GameMode gm = p.getGameMode();
        if (gm != GameMode.SURVIVAL && gm != GameMode.ADVENTURE) return false;
        return sessions.active(p) != null;
    }

    /**
     * A standing spot near column (x, z) within a few blocks of {@code ref}'s height: solid floor and two free
     * blocks above. Null when the column is unloaded or blocked.
     */
    public Location safeSpot(Location ref, double x, double z) {
        World w = ref.getWorld();
        if (w == null) return null;
        int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
        if (!w.isChunkLoaded(bx >> 4, bz >> 4)) return null;
        int y0 = ref.getBlockY();
        for (int dy : new int[]{0, 1, -1, 2, -2, 3, -3, -4}) {
            int y = y0 + dy;
            if (y <= w.getMinHeight() || y + 2 >= w.getMaxHeight()) continue;
            Block floor = w.getBlockAt(bx, y - 1, bz);
            if (!floor.isSolid()) continue;
            Block feet = floor.getRelative(0, 1, 0), head = floor.getRelative(0, 2, 0);
            if (!passable(feet) || !passable(head)) continue;
            return new Location(w, bx + 0.5, y, bz + 0.5, ref.getYaw(), 0);
        }
        return null;
    }

    public static boolean passable(Block b) {
        return b.isPassable() && !b.isLiquid() && b.getType() != Material.POWDER_SNOW && b.getType() != Material.COBWEB;
    }

    @SuppressWarnings("removal") // explicit flag kept: older 26.x builds still drop riders without it
    public void teleport(ActiveMob m, Location dest) {
        m.entity.getPathfinder().stopPathfinding();
        // Rig parts and the nameplate ride as passengers; without RETAIN_PASSENGERS Paper refuses the teleport.
        if (!m.entity.teleport(dest, io.papermc.paper.entity.TeleportFlag.EntityState.RETAIN_PASSENGERS)) return;
        m.entity.setFallDistance(0);
        bodies.teleported(m);
        rt.registry.reindex(m);
    }

    // ------------------------------------------------------------------ spawning

    public ActiveMob spawn(MobDef def, Location at, int level, SpawnOptions opt) {
        return factory.spawn(def, at, level, opt);
    }

    /**
     * Spawns a summon/add/split of {@code owner}. {@code mobId} null makes a smaller, weaker copy of the owner
     * without abilities or affixes.
     *
     * @param key ability/affix key the summon is counted under, or null when it is not tracked (splits)
     */
    public ActiveMob spawnMinion(ActiveMob owner, String mobId, Location at, String key) {
        return spawnMinion(owner, mobId, at, key, 0.35, 0.75);
    }

    public ActiveMob spawnMinion(ActiveMob owner, String mobId, Location at, String key, double copyHp, double copyScale) {
        boolean copy = mobId == null;
        MobDef def = copy ? owner.def : rt.mobs.find(mobId).orElse(null);
        if (def == null) return null;
        // Boss adds stay leashed to the arena; other summons anchor where they were summoned (their owner may
        // be fighting far from its own home, and anchoring there reset them the moment they engaged).
        // Leashless owners (caravan ambushes) pass noLeash through toBuilder.
        SpawnOptions opt = owner.options.toBuilder()
                .rank(MobRank.NORMAL).affixes(List.of()).minion(true).noLoot(true).summoner(owner.uuid)
                .zone(owner.zone).home(owner.boss != null ? owner.home : at).leash(Math.max(owner.leash, 24)).group(null)
                .hpScale(copy ? owner.options.hpScale() * copyHp : owner.options.hpScale())
                .damageScale(copy ? owner.options.damageScale() * 0.6 : owner.options.damageScale())
                .scaleMult(copy ? copyScale : 1)
                .build();
        ActiveMob m = factory.spawn(def, at, owner.level, opt);
        if (m == null) return null;
        if (copy) abilities.strip(m);
        if (key != null) owner.summons.computeIfAbsent(key, k -> new HashSet<>()).add(m.uuid);
        return m;
    }

    /** Removes a mob without death or rewards. */
    public void despawn(ActiveMob m) {
        if (m.entity.isValid()) m.entity.remove();
        if (!m.removed) cleanup(m);
    }

    /** Despawns every summon of a mob (death, leash reset). */
    public void despawnSummons(ActiveMob m) {
        if (m.summons.isEmpty()) return;
        List<UUID> ids = new ArrayList<>();
        for (Set<UUID> s : m.summons.values()) ids.addAll(s);
        m.summons.clear();
        m.shieldAdds.clear();
        for (UUID id : ids) {
            ActiveMob s = rt.registry.get(id);
            if (s != null) despawn(s);
        }
    }

    /** Despawns mobs within {@code radius} of {@code center} (radius ≤ 0 = every mob everywhere). */
    public int killAll(Location center, double radius) {
        List<ActiveMob> victims = radius <= 0 || center == null ? rt.registry.snapshot() : rt.registry.near(center, radius);
        for (ActiveMob m : victims) despawn(m);
        return victims.size();
    }

    // ------------------------------------------------------------------ CombatantResolver

    @Override
    public Combatant resolve(LivingEntity entity) {
        ActiveMob m = rt.registry.get(entity.getUniqueId());
        return m == null || m.removed ? null : m;
    }

    @Override
    public void onDeath(Combatant victim, Player killer, Contributions contributions) {
        if (!(victim instanceof ActiveMob m)) return;
        Location at = m.entity.getLocation();
        abilities.forget(m);
        brain.forget(m);
        hazards.clearOwner(m.uuid);
        plates.remove(m);
        bodies.die(m);
        bosses.onDeath(m);
        affixes.onDeath(m, killer, at);
        despawnSummons(m);
        sound(m, m.def.death(), true, at);
        MobFactory.spawnFx(m.def.spawnParticles(), at.clone().add(0, m.entity.getHeight() / 2, 0));
    }

    @Override
    public void onRemove(LivingEntity entity) {
        ActiveMob m = rt.registry.get(entity.getUniqueId());
        if (m != null) cleanup(m);
    }

    @Override
    public int priority() {
        return 100;
    }

    private void cleanup(ActiveMob m) {
        if (m.removed) return;
        m.removed = true;
        rt.registry.remove(m.uuid);
        abilities.forget(m);
        brain.forget(m);
        plates.remove(m);
        bodies.remove(m);
        hazards.clearOwner(m.uuid);
        bosses.remove(m);
        despawnSummons(m);
        spawner.onRemoved(m);
        if (m.options.summoner() != null) {
            ActiveMob owner = rt.registry.get(m.options.summoner());
            if (owner != null) {
                for (Set<UUID> s : owner.summons.values()) s.remove(m.uuid);
                if (owner.shieldAdds.remove(m.uuid)) {
                    owner.plateDirty = true;
                    if (owner.shieldAdds.isEmpty()) bosses.shieldBroken(owner);
                }
            }
        }
    }

    // ------------------------------------------------------------------ sounds

    /**
     * Plays a definition sound. No vanilla fallback: the base entity is silenced and its voice must
     * never leak (a missing slot is silence by design, e.g. the silent king has no ambient).
     */
    public void sound(ActiveMob m, SoundSpec spec, boolean death, Location at) {
        if (spec == null || m.def.silent()) return;
        at.getWorld().playSound(net.kyori.adventure.sound.Sound.sound(spec.key(), net.kyori.adventure.sound.Sound.Source.HOSTILE,
                spec.volume(), spec.pitch()), at.getX(), at.getY(), at.getZ());
    }

    public boolean isCustom(Entity e) {
        return rt.registry.get(e.getUniqueId()) != null;
    }
}
