package gg.resona.dungeon.world;

import org.bukkit.Bukkit;
import org.bukkit.Difficulty;
import org.bukkit.GameRules;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.WorldType;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Stream;

/**
 * The shared void world all rift instances live in. Throwaway: its folder is deleted before it is created, it never
 * autosaves and it unloads without saving, so a crash can never leave half a rift behind.
 */
public final class InstanceWorld {

    private final String name;
    private final Logger log;
    private World world;

    public InstanceWorld(String name, Logger log) {
        this.name = name;
        this.log = log;
    }

    public String name() {
        return name;
    }

    public World world() {
        return world;
    }

    public World create(int viewDistance) {
        World existing = Bukkit.getWorld(name);
        if (existing != null) {
            world = existing;
            return world;
        }
        deleteFolder();
        world = new WorldCreator(name).environment(World.Environment.NORMAL).type(WorldType.FLAT)
                .generator(new VoidGenerator()).biomeProvider(new VoidGenerator.VoidBiomes())
                .generateStructures(false).createWorld();
        if (world == null) throw new IllegalStateException("cannot create rift world " + name);
        world.setAutoSave(false);
        world.setDifficulty(Difficulty.HARD);
        world.setTime(18000);
        world.setStorm(false);
        world.setThundering(false);
        world.setViewDistance(viewDistance);
        world.setSimulationDistance(Math.min(viewDistance, 6));
        world.setGameRule(GameRules.ADVANCE_TIME, false);
        world.setGameRule(GameRules.ADVANCE_WEATHER, false);
        world.setGameRule(GameRules.SPAWN_MOBS, false);
        world.setGameRule(GameRules.SPAWN_MONSTERS, false);
        world.setGameRule(GameRules.SPAWN_PATROLS, false);
        world.setGameRule(GameRules.SPAWN_PHANTOMS, false);
        world.setGameRule(GameRules.SPAWN_WANDERING_TRADERS, false);
        world.setGameRule(GameRules.SPAWN_WARDENS, false);
        world.setGameRule(GameRules.SPAWNER_BLOCKS_WORK, false);
        world.setGameRule(GameRules.MOB_GRIEFING, false);
        world.setGameRule(GameRules.KEEP_INVENTORY, true);
        world.setGameRule(GameRules.IMMEDIATE_RESPAWN, true);
        world.setGameRule(GameRules.NATURAL_HEALTH_REGENERATION, false);
        world.setGameRule(GameRules.RANDOM_TICK_SPEED, 0);
        world.setGameRule(GameRules.FIRE_SPREAD_RADIUS_AROUND_PLAYER, 0);
        world.setGameRule(GameRules.SHOW_DEATH_MESSAGES, false);
        world.setGameRule(GameRules.LOCATOR_BAR, false);
        world.setGameRule(GameRules.FALL_DAMAGE, false);
        world.setGameRule(GameRules.BLOCK_DROPS, false);
        world.setGameRule(GameRules.MOB_DROPS, false);
        world.setGameRule(GameRules.SPREAD_VINES, false);
        world.setGameRule(GameRules.PVP, false);
        world.setGameRule(GameRules.RAIDS, false);
        world.setGameRule(GameRules.TNT_EXPLODES, false);
        world.setGameRule(GameRules.PROJECTILES_CAN_BREAK_BLOCKS, false);
        return world;
    }

    /** Unloads without saving. Players must already be gone. */
    public void unload() {
        if (world == null) return;
        if (!Bukkit.unloadWorld(world, false)) log.warning("Rift world " + name + " did not unload cleanly");
        world = null;
    }

    private void deleteFolder() {
        Path dir = Bukkit.getWorldContainer().toPath().resolve(name);
        if (!Files.exists(dir)) return;
        try (Stream<Path> s = Files.walk(dir)) {
            for (Path p : s.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(p);
        } catch (IOException e) {
            log.log(Level.WARNING, "Could not delete old rift world folder " + dir, e);
        }
    }
}
