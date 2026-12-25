package gg.resona.mob;

import gg.resona.mob.boss.WorldBossScheduler;
import gg.resona.mob.hook.BossBarHook;
import gg.resona.mob.hook.RewardPolicy;
import gg.resona.mob.hook.ZoneLookup;
import gg.resona.mob.model.MobAffixDef;
import gg.resona.mob.model.MobDef;
import gg.resona.mob.model.SpawnGroupDef;
import gg.resona.mob.runtime.ActiveMob;
import gg.resona.mob.runtime.MobEngine;
import gg.resona.mob.runtime.MobRuntime;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Public API of the mob module (main thread only). Obtain with {@code plugin.services().get(MobService.class)}.
 *
 * <ul>
 *   <li>Content lookups: {@link #def}, {@link #defs}, {@link #affix}, {@link #group}.</li>
 *   <li>Spawning: {@link #spawn} with {@link SpawnOptions} (rank override, fixed affixes, health/damage scale for
 *       rifts and dungeons, no-loot, owner tag).</li>
 *   <li>Queries: {@link #mob(Entity)}, {@link #near}, {@link #isCustom}.</li>
 *   <li>Hooks: {@link #zoneLookup(ZoneLookup)} (zone module), {@link #bossBarHook(BossBarHook)} (HUD),
 *       {@link #rewardPolicy(RewardPolicy)} (party XP sharing).</li>
 * </ul>
 */
public final class MobService {

    private final MobEngine engine;
    private final MobRuntime rt;

    public MobService(MobEngine engine) {
        this.engine = engine;
        this.rt = engine.rt;
    }

    // ------------------------------------------------------------------ content

    public Optional<MobDef> def(String id) {
        return rt.mobs.find(id);
    }

    public Collection<MobDef> defs() {
        return rt.mobs.all();
    }

    public Optional<MobAffixDef> affix(String id) {
        return rt.affixes.find(id);
    }

    public Collection<MobAffixDef> affixes() {
        return rt.affixes.all();
    }

    public Optional<SpawnGroupDef> group(String id) {
        return rt.groups.find(id);
    }

    public Collection<SpawnGroupDef> groups() {
        return rt.groups.all();
    }

    // ------------------------------------------------------------------ spawning

    /**
     * Spawns a custom mob. Empty when the id is unknown, the chunk is not loaded or the spawn was cancelled.
     *
     * @param level mob level (clamped to 1..200)
     */
    public Optional<MobView> spawn(String id, Location at, int level, SpawnOptions options) {
        MobDef def = rt.mobs.find(id).orElse(null);
        if (def == null || at == null || at.getWorld() == null) return Optional.empty();
        ActiveMob m = engine.spawn(def, at, level, options == null ? SpawnOptions.DEFAULT : options);
        return m == null ? Optional.empty() : Optional.of(m.view(false));
    }

    /** Spawns a configured world boss now (same as {@code /rpgmob boss start}). */
    public boolean startWorldBoss(String mobId) {
        return engine.worldBosses.start(mobId);
    }

    /** World bosses alive now or announced with their place, for maps and trackers. */
    public List<WorldBossScheduler.Sighting> worldBosses() {
        return engine.worldBosses.sightings();
    }

    /** Removes a custom mob without rewards. False for foreign entities. */
    public boolean despawn(Entity entity) {
        ActiveMob m = rt.registry.get(entity.getUniqueId());
        if (m == null) return false;
        engine.despawn(m);
        return true;
    }

    /** Despawns custom mobs within {@code radius} of {@code center} (radius ≤ 0: all). Returns the count. */
    public int killAll(Location center, double radius) {
        return engine.killAll(center, radius);
    }

    /** Despawns every live mob spawned with the given owner tag (rift/dungeon cleanup). */
    public int despawnTagged(String tag) {
        int n = 0;
        for (ActiveMob m : rt.registry.snapshot()) {
            if (tag.equals(m.options.tag())) {
                engine.despawn(m);
                n++;
            }
        }
        return n;
    }

    // ------------------------------------------------------------------ targeting

    /**
     * Class taunt: turns {@code mob} on {@code caster}. A custom mob is engaged on its own brain, so its next think
     * keeps the caster. False when the mob cannot be taunted (a resetting boss, dead) or the caster is not a
     * valid target.
     */
    public boolean taunt(Entity entity, Player caster) {
        if (entity == null || caster == null || !engine.validTarget(caster)) return false;
        ActiveMob m = rt.registry.get(entity.getUniqueId());
        if (m != null && !m.removed) {
            if ((m.evading && m.boss != null && m.leash > 0) || !m.isAlive()) return false; // taunting a returning mob turns it back
            engine.brain.engage(m, caster, MobRuntime.now());
            return true;
        }
        if (entity instanceof Mob mob) {
            if (mob.getTarget() != caster) mob.setTarget(caster);
            return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ looks

    /**
     * Outlines a custom mob in {@code colour} (null = off). Always use this instead of {@link Entity#setGlowing}: that
     * would outline the invisible carrier's vanilla shape. Entities without a drawn body glow themselves.
     */
    public void glow(Entity e, org.bukkit.Color colour) {
        if (e == null) return;
        ActiveMob m = rt.registry.get(e.getUniqueId());
        if (m == null || !engine.bodies.glow(m, colour)) e.setGlowing(colour != null);
    }

    // ------------------------------------------------------------------ queries

    public boolean isCustom(Entity e) {
        return e != null && engine.isCustom(e);
    }

    public Optional<MobView> mob(Entity e) {
        if (e == null) return Optional.empty();
        ActiveMob m = rt.registry.get(e.getUniqueId());
        return m == null || m.removed ? Optional.empty() : Optional.of(m.view(m.target != null));
    }

    public List<MobView> near(Location at, double radius) {
        List<MobView> out = new ArrayList<>();
        for (ActiveMob m : rt.registry.near(at, radius)) if (!m.removed) out.add(m.view(m.target != null));
        return out;
    }

    public int aliveCount() {
        return rt.registry.size();
    }

    public Map<String, Integer> aliveByGroup() {
        return Map.copyOf(rt.registry.groupCounts());
    }

    /** Zone id at a location (zone module or ring layout), or null. */
    public String zoneAt(Location at) {
        return rt.zoneAt(at);
    }

    // ------------------------------------------------------------------ hooks

    /** Zone module integration; null restores the ring layout from {@code modules/mob.yml}. */
    public void zoneLookup(ZoneLookup lookup) {
        rt.zoneLookup(lookup);
    }

    /** Replaces the default Adventure boss bar; null restores it. */
    public void bossBarHook(BossBarHook hook) {
        BossBarHook old = rt.bossBars();
        rt.bossBars(hook);
        engine.bosses.hookChanged(old);
    }

    /** Natural-spawn variant substitution (adventure module); null removes it. */
    public void variantHook(gg.resona.mob.hook.VariantHook hook) {
        rt.variantHook(hook);
    }

    /**
     * Leash-free areas (adventure module: around an escorted cart). A mob fighting a player inside one never
     * gives up and walks home; null removes the hook.
     */
    public void leashFreeHook(java.util.function.Predicate<Location> hook) {
        rt.leashFreeHook(hook);
    }

    /** Kill credit/XP sharing policy (party module); null restores the default. */
    public void rewardPolicy(RewardPolicy policy) {
        rt.rewardPolicy(policy);
    }
}
