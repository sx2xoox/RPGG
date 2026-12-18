package gg.resona.activity.arena;

import org.bukkit.Bukkit;
import org.bukkit.GameRules;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.WorldType;
import org.bukkit.block.Biome;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.generator.WorldInfo;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Stream;

/**
 * The throwaway void world of the arena: deleted and recreated at every start, never saved. Pads are rebuilt from
 * code before every match, so nothing on disk matters (docs/modules/diversity_activities.md §5).
 */
public final class ArenaWorld {

    public static final int PAD_SPACING = 256;
    public static final int FLOOR_Y = 63;
    public static final int R = 12;

    private final String name;
    private final Logger log;
    private @Nullable World world;

    public ArenaWorld(String name, Logger log) {
        this.name = name;
        this.log = log;
    }

    public String name() {
        return name;
    }

    public @Nullable World world() {
        return world;
    }

    public void create() {
        deleteFolder();
        world = new WorldCreator(name).environment(World.Environment.NORMAL).type(WorldType.FLAT)
                .generator(new Empty()).biomeProvider(new VoidBiomes()).generateStructures(false).createWorld();
        if (world == null) return;
        world.setAutoSave(false);
        world.setTime(18000);
        world.setGameRule(GameRules.ADVANCE_TIME, false);
        world.setGameRule(GameRules.ADVANCE_WEATHER, false);
        world.setGameRule(GameRules.SPAWN_MOBS, false);
        world.setGameRule(GameRules.SPAWN_MONSTERS, false);
        world.setGameRule(GameRules.SPAWN_PATROLS, false);
        world.setGameRule(GameRules.SPAWN_PHANTOMS, false);
        world.setGameRule(GameRules.SPAWN_WANDERING_TRADERS, false);
        world.setGameRule(GameRules.MOB_GRIEFING, false);
        world.setGameRule(GameRules.KEEP_INVENTORY, true);
        world.setGameRule(GameRules.IMMEDIATE_RESPAWN, true);
        world.setGameRule(GameRules.NATURAL_HEALTH_REGENERATION, false);
        world.setGameRule(GameRules.RANDOM_TICK_SPEED, 0);
        world.setGameRule(GameRules.SHOW_DEATH_MESSAGES, false);
        world.setGameRule(GameRules.LOCATOR_BAR, false);
        world.setGameRule(GameRules.FALL_DAMAGE, false);
        world.setGameRule(GameRules.BLOCK_DROPS, false);
        world.setGameRule(GameRules.PVP, false);
        world.setGameRule(GameRules.TNT_EXPLODES, false);
    }

    public void destroy() {
        if (world == null) return;
        for (var p : world.getPlayers()) p.teleport(Bukkit.getWorlds().getFirst().getSpawnLocation());
        if (!Bukkit.unloadWorld(world, false)) log.warning("Arena world " + name + " did not unload cleanly");
        world = null;
        deleteFolder();
    }

    private void deleteFolder() {
        Path dir = Bukkit.getWorldContainer().toPath().resolve(name);
        if (!Files.exists(dir)) return;
        try (Stream<Path> s = Files.walk(dir)) {
            for (Path p : s.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(p);
        } catch (IOException e) {
            log.log(Level.WARNING, "Could not delete old arena world folder " + dir, e);
        }
    }

    public Location center(int pad) {
        return new Location(world, pad * PAD_SPACING + 0.5, FLOOR_Y + 1, 0.5);
    }

    /** Spawn of a team member: team 0 west facing east, team 1 east facing west. */
    public Location spawn(int pad, int team, int slot, int teamSize) {
        double x = pad * PAD_SPACING + 0.5 + (team == 0 ? -8 : 8);
        double z = 0.5 + (teamSize == 1 ? 0 : (slot == 0 ? -2.5 : 2.5));
        return new Location(world, x, FLOOR_Y + 1, z, team == 0 ? -90 : 90, 0);
    }

    /** Builds (or rebuilds) pad {@code pad}: floor, trim, low wall, invisible cage and the centre divider. */
    public void build(int pad) {
        if (world == null) return;
        int cx = pad * PAD_SPACING, cz = 0;
        for (int dx = -R - 2; dx <= R + 2; dx++) {
            for (int dz = -R - 2; dz <= R + 2; dz++) {
                int x = cx + dx, z = cz + dz;
                double d = Math.sqrt(dx * dx + dz * dz);
                for (int y = FLOOR_Y + 1; y <= FLOOR_Y + 14; y++) world.getBlockAt(x, y, z).setType(Material.AIR, false);
                if (d > R + 1.5) {
                    world.getBlockAt(x, FLOOR_Y, z).setType(Material.AIR, false);
                    world.getBlockAt(x, FLOOR_Y - 1, z).setType(Material.AIR, false);
                    continue;
                }
                Material floor;
                if (d > R + 0.5) floor = Material.POLISHED_BLACKSTONE_BRICKS;
                else if (d > R - 0.5) floor = Material.GILDED_BLACKSTONE;
                else if (Math.abs(d - 6) < 0.5) floor = Material.CUT_COPPER;
                else if (dx == 0 || dz == 0) floor = Math.abs(dx) + Math.abs(dz) <= 1 ? Material.CHISELED_POLISHED_BLACKSTONE : Material.POLISHED_BLACKSTONE;
                else floor = ((dx + dz) & 1) == 0 ? Material.POLISHED_DEEPSLATE : Material.DEEPSLATE_TILES;
                world.getBlockAt(x, FLOOR_Y, z).setType(floor, false);
                world.getBlockAt(x, FLOOR_Y - 1, z).setType((dx % 4 == 0 && dz % 4 == 0) ? Material.SEA_LANTERN : Material.DEEPSLATE, false);
                if (d > R + 0.5) {
                    world.getBlockAt(x, FLOOR_Y + 1, z).setType(Material.POLISHED_BLACKSTONE_BRICK_WALL, false);
                    boolean post = (Math.abs(dx) == Math.abs(dz)) || dx == 0 || dz == 0;
                    if (post) {
                        world.getBlockAt(x, FLOOR_Y + 1, z).setType(Material.POLISHED_BLACKSTONE_BRICKS, false);
                        world.getBlockAt(x, FLOOR_Y + 2, z).setType(Material.POLISHED_BLACKSTONE_BRICK_WALL, false);
                        world.getBlockAt(x, FLOOR_Y + 3, z).setType(Material.LANTERN, false);
                    }
                    for (int y = FLOOR_Y + (post ? 4 : 2); y <= FLOOR_Y + 14; y++) world.getBlockAt(x, y, z).setType(Material.BARRIER, false);
                }
            }
        }
        // ceiling so nothing leaves the pad from above
        for (int dx = -R - 1; dx <= R + 1; dx++) for (int dz = -R - 1; dz <= R + 1; dz++) {
            world.getBlockAt(cx + dx, FLOOR_Y + 15, cz + dz).setType(Material.BARRIER, false);
        }
        divider(pad, true);
    }

    /** The prep divider: a glass line across the middle. */
    public void divider(int pad, boolean up) {
        if (world == null) return;
        int cx = pad * PAD_SPACING;
        for (int dz = -R; dz <= R; dz++) {
            for (int y = FLOOR_Y + 1; y <= FLOOR_Y + 14; y++) {
                Material m = !up ? Material.AIR : (y <= FLOOR_Y + 4 ? Material.RED_STAINED_GLASS : Material.BARRIER);
                world.getBlockAt(cx, y, dz).setType(m, false);
            }
        }
    }

    /** Whether a location is inside pad {@code pad}'s ring (used to pull back escapees). */
    public boolean inside(int pad, Location at) {
        double dx = at.getX() - (pad * PAD_SPACING + 0.5), dz = at.getZ() - 0.5;
        return at.getWorld() == world && dx * dx + dz * dz <= (R + 1) * (R + 1) && at.getY() > FLOOR_Y - 2;
    }

    static final class Empty extends ChunkGenerator {
        @Override
        public boolean shouldGenerateNoise() {
            return false;
        }

        @Override
        public boolean shouldGenerateSurface() {
            return false;
        }

        @Override
        @SuppressWarnings("deprecation")
        public boolean shouldGenerateBedrock() {
            return false;
        }

        @Override
        public boolean shouldGenerateCaves() {
            return false;
        }

        @Override
        public boolean shouldGenerateDecorations() {
            return false;
        }

        @Override
        public boolean shouldGenerateMobs() {
            return false;
        }

        @Override
        public boolean shouldGenerateStructures() {
            return false;
        }

        @Override
        public boolean canSpawn(World world, int x, int z) {
            return true;
        }

        @Override
        public Location getFixedSpawnLocation(World world, java.util.Random random) {
            return new Location(world, 0.5, FLOOR_Y + 1, 0.5);
        }

        @Override
        public BiomeProvider getDefaultBiomeProvider(WorldInfo info) {
            return new VoidBiomes();
        }
    }

    static final class VoidBiomes extends BiomeProvider {
        @Override
        public Biome getBiome(WorldInfo info, int x, int y, int z) {
            return Biome.THE_VOID;
        }

        @Override
        public List<Biome> getBiomes(WorldInfo info) {
            return List.of(Biome.THE_VOID);
        }
    }
}
