package gg.resona.zone.build.lair;

import gg.resona.zone.build.SitePlanner;

import java.util.function.Consumer;

/** The dens of the seven region bosses and the rings of the six duelists (docs/modules/region_bosses.md). */
public final class LairPlanners {
    private LairPlanners() {
    }

    public static void register(Consumer<SitePlanner> add) {
        add.accept(new BadgerSett());
        add.accept(new NailessSmithy());
        add.accept(new GlassDen());
        add.accept(new BellBurrow());
        add.accept(new CinderDen());
        add.accept(new SpareShelf());
        add.accept(new WetHollow());
        String[] grass = {"GRASS_BLOCK", "GRASS_BLOCK", "COARSE_DIRT"}, sand = {"SAND", "SAND", "SANDSTONE"};
        add.accept(new DuelRing("gudrun", "hushed_tundra", -478, -2084, "COBBLED_DEEPSLATE",
                new String[]{"SNOW_BLOCK", "CALCITE", "SNOW_BLOCK", "GRAVEL"}, new String[]{"SNOW_BLOCK"}));
        add.accept(new DuelRing("rinomaren", "whispering_fields", 333, -36, "GRAVEL",
                new String[]{"COARSE_DIRT", "DIRT_PATH", "GRASS_BLOCK", "ROOTED_DIRT"}, grass));
        add.accept(new DuelRing("isolde", "glass_dunes", 1351, -1082, "WHITE_CONCRETE",
                new String[]{"SMOOTH_SANDSTONE", "SANDSTONE", "SAND", "CUT_SANDSTONE"}, sand));
        add.accept(new DuelRing("ottma", "ashen_mire", -1350, -554, "MOSSY_COBBLESTONE",
                new String[]{"PACKED_MUD", "COARSE_DIRT", "MUD", "PACKED_MUD"}, new String[]{"COARSE_DIRT", "MUD", "PODZOL"}));
        add.accept(new DuelRing("camillo", "ashen_mire", -995, -71, "BLACKSTONE",
                new String[]{"DARK_OAK_PLANKS", "PACKED_MUD", "SPRUCE_PLANKS", "COARSE_DIRT"}, new String[]{"COARSE_DIRT", "MUD", "GRAVEL"}));
        add.accept(new DuelRing("ransha", "glass_dunes", 605, -1248, "ORANGE_TERRACOTTA",
                new String[]{"SMOOTH_RED_SANDSTONE", "RED_SAND", "RED_SANDSTONE", "SAND"}, new String[]{"SAND", "RED_SAND"}));
        add.accept(new DuelRing("fire", "whispering_fields", 64, -132, "COBBLESTONE",
                new String[]{"COARSE_DIRT", "DIRT_PATH", "GRASS_BLOCK"}, grass));
    }
}
