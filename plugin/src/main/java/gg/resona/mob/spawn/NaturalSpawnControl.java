package gg.resona.mob.spawn;

import gg.resona.core.util.Keys;
import gg.resona.mob.runtime.MobRuntime;
import org.bukkit.Bukkit;
import org.bukkit.GameRule;
import org.bukkit.GameRules;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.world.WorldLoadEvent;

import java.util.EnumSet;
import java.util.Set;
import java.util.function.BooleanSupplier;

/**
 * Keeps vanilla monsters out of RPG worlds: the 26.4 spawn game rules are switched off (passive animals stay when
 * {@code natural-spawning.allow-passive-animals}), and any hostile that still appears through a vanilla path
 * (spawners, reinforcements, jockeys, raids) is cancelled. Custom mobs spawn with reason CUSTOM and pass.
 */
public final class NaturalSpawnControl implements Listener {

    private static final Set<CreatureSpawnEvent.SpawnReason> ALLOWED = EnumSet.of(
            CreatureSpawnEvent.SpawnReason.CUSTOM, CreatureSpawnEvent.SpawnReason.COMMAND,
            CreatureSpawnEvent.SpawnReason.SPAWNER_EGG, CreatureSpawnEvent.SpawnReason.DEFAULT);

    private final MobRuntime rt;
    private final BooleanSupplier factorySpawning;

    public NaturalSpawnControl(MobRuntime rt, BooleanSupplier factorySpawning) {
        this.rt = rt;
        this.factorySpawning = factorySpawning;
    }

    public void applyAll() {
        for (World w : Bukkit.getWorlds()) apply(w);
    }

    private void apply(World w) {
        if (!rt.config.manageGamerules() || !rt.config.isRpgWorld(w.getName())) return;
        boolean animals = rt.config.allowPassiveAnimals();
        set(w, GameRules.SPAWN_MONSTERS, false);
        set(w, GameRules.SPAWN_MOBS, animals);
        set(w, GameRules.SPAWN_PATROLS, false);
        set(w, GameRules.SPAWN_PHANTOMS, false);
        set(w, GameRules.SPAWN_WARDENS, false);
        set(w, GameRules.SPAWN_WANDERING_TRADERS, false);
        set(w, GameRules.SPAWNER_BLOCKS_WORK, false);
    }

    private static <T> void set(World w, GameRule<T> rule, T value) {
        if (!value.equals(w.getGameRuleValue(rule))) w.setGameRule(rule, value);
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent e) {
        apply(e.getWorld());
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onSpawn(CreatureSpawnEvent e) {
        LivingEntity en = e.getEntity();
        if (en instanceof Player || factorySpawning.getAsBoolean()) return;
        if (!rt.config.manageGamerules() || !rt.config.isRpgWorld(en.getWorld().getName())) return;
        if (ALLOWED.contains(e.getSpawnReason())) return;
        if (en instanceof Enemy) {
            e.setCancelled(true);
            return;
        }
        // World generation animals do not pass through this event (CHUNK_GEN is no longer fired); spawn_mobs covers them.
        if (!rt.config.allowPassiveAnimals() && e.getSpawnReason() == CreatureSpawnEvent.SpawnReason.NATURAL) {
            e.setCancelled(true);
        }
    }

    /** A vanilla hostile left over from before the rules applied (saved naturally spawned monster). */
    @SuppressWarnings("deprecation") // getRemoveWhenFarAway: the only marker of naturally spawned monsters
    public boolean isStrayVanillaHostile(Entity en) {
        if (!(en instanceof Enemy) || !(en instanceof LivingEntity le)) return false;
        if (!rt.config.manageGamerules() || !rt.config.isRpgWorld(en.getWorld().getName())) return false;
        if (en.customName() != null || !le.getRemoveWhenFarAway()) return false;
        if (en.getPersistentDataContainer().has(Keys.NPC_ID)) return false;
        return en.getPersistentDataContainer().getKeys().isEmpty();
    }

    /**
     * A vanilla animal saved in the world from before {@code allow-passive-animals: false} (chunk generation or
     * natural spawning). Anything a player or the plugin owns is kept: tamed, named, leashed, ridden or tagged.
     */
    public boolean isStrayVanillaAnimal(Entity en) {
        if (rt.config.allowPassiveAnimals()) return false;
        if (!(en instanceof org.bukkit.entity.Animals || en instanceof org.bukkit.entity.Ambient
                || en instanceof org.bukkit.entity.WaterMob)) return false;
        if (!rt.config.manageGamerules() || !rt.config.isRpgWorld(en.getWorld().getName())) return false;
        if (en.customName() != null || !en.getPassengers().isEmpty() || en.getVehicle() != null) return false;
        if (en instanceof org.bukkit.entity.Tameable t && t.isTamed()) return false;
        if (en instanceof LivingEntity le && le.isLeashed()) return false;
        return en.getPersistentDataContainer().getKeys().isEmpty();
    }
}
