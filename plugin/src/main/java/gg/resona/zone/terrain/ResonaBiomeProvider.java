package gg.resona.zone.terrain;

import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.block.Biome;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.generator.WorldInfo;

import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;

/**
 * Biomes of the RESONA world: the 2D raster ({@link TerrainRaster}) plus two vertical overrides — the air around
 * the sky islands is {@code fallen_belfry} (sky colour, ash/bell particles), and everything far below the crater
 * rim reads as the abyss floor. Biomes come from the bundled datapack {@code resona_world}; a missing entry falls
 * back to a vanilla biome so a broken pack never stops world generation (logged once at start).
 */
public final class ResonaBiomeProvider extends BiomeProvider {

    private final TerrainRaster raster;
    private final Biome[] biomes = new Biome[BiomeKey.values().length];
    private final List<Biome> all;
    private final int skyY;
    private final int deepY;

    public ResonaBiomeProvider(TerrainModel model, TerrainRaster raster, Logger log) {
        this.raster = raster;
        Registry<Biome> reg = RegistryAccess.registryAccess().getRegistry(RegistryKey.BIOME);
        List<String> missing = new ArrayList<>();
        java.util.LinkedHashSet<Biome> set = new java.util.LinkedHashSet<>();
        for (BiomeKey k : BiomeKey.values()) {
            Biome b = reg.get(new NamespacedKey("resona", k.key()));
            if (b == null) {
                missing.add(k.key());
                b = fallback(k);
            }
            biomes[k.ordinal()] = b;
            set.add(b);
        }
        all = List.copyOf(set);
        if (!missing.isEmpty() && log != null) {
            log.warning("[terrain] datapack resona_world is missing " + missing.size() + " biomes " + missing
                    + " — using vanilla stand-ins (check that the bootstrapper ran)");
        }
        skyY = (int) model.layout.skyMinY - 24;
        deepY = (int) model.layout.crater.floorY() + 70;
    }

    /** Whether every RESONA biome resolved from the datapack. */
    public boolean complete() {
        for (BiomeKey k : BiomeKey.values()) if (biomes[k.ordinal()] == fallback(k)) return false;
        return true;
    }

    public Biome biome(BiomeKey k) {
        return biomes[k.ordinal()];
    }

    @Override
    public Biome getBiome(WorldInfo info, int x, int y, int z) {
        BiomeKey k = raster.biome(x, z);
        if (y >= skyY && k != BiomeKey.BELFRY_ISLE && raster.sky(x, z)) return biomes[BiomeKey.FALLEN_BELFRY.ordinal()];
        if (k == BiomeKey.HOLLOW_WALL && y < deepY) return biomes[BiomeKey.ABYSS_FLOOR.ordinal()];
        return biomes[k.ordinal()];
    }

    @Override
    public List<Biome> getBiomes(WorldInfo info) {
        return all;
    }

    private static Biome fallback(BiomeKey k) {
        return switch (k) {
            case LUMEN_SEA, UNCHARTED_SEA -> Biome.OCEAN;
            case HUSHED_FJORD -> Biome.COLD_OCEAN;
            case LUMEN_COAST, GLASS_STRAND -> Biome.BEACH;
            case WHISPERING_MEADOW, TOLL_RIDGE, SONGWATER_BANKS -> Biome.MEADOW;
            case GOLDEN_DOWNS, DRY_DOWNS -> Biome.PLAINS;
            case RUSTWOOD, COG_HOLLOW, COPPERBIRCH_VERGE -> Biome.FOREST;
            case IRON_CRAGS, RUSTWATER_GORGE -> Biome.STONY_PEAKS;
            case GLASS_DUNES, MIRROR_FLATS, OASIS -> Biome.DESERT;
            case PRISM_MESA -> Biome.BADLANDS;
            case HUSHED_TUNDRA, SOUNDLESS_LAKE, FROSTSAND_STEPPE -> Biome.SNOWY_PLAINS;
            case FROZEN_PEAKS -> Biome.FROZEN_PEAKS;
            case RIME_TAIGA, RIME_RUST -> Biome.SNOWY_TAIGA;
            case ASHEN_MIRE, EMBER_BOG, THAW_PEATLAND -> Biome.SWAMP;
            case ASH_GORGE, CHARRED_WOOD -> Biome.SAVANNA;
            case HOLLOW_WALL, ABYSS_FLOOR, ABYSS_POOL -> Biome.DEEP_DARK;
            case FALLEN_BELFRY, BELFRY_ISLE -> Biome.WINDSWEPT_HILLS;
        };
    }
}
