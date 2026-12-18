package gg.resona.zone.build.dunes;

import gg.resona.zone.build.SitePlanner;

import java.util.function.Consumer;

/** Glass Dunes site planners (docs/WORLD.md §3.4). The scorpion statue is owned by the statue workflow. */
public final class DunesPlanners {
    private DunesPlanners() {
    }

    public static void register(Consumer<SitePlanner> add) {
        add.accept(new OasisCaravanserai());
        add.accept(new ConsortiumWell());
        add.accept(new PrismSpires());
        add.accept(new BuriedCaravan());
        add.accept(new MirrorPalace());
        add.accept(new DunesRiftScar());
        add.accept(new SandRimOverlook());
        add.accept(new GlassLake());
    }
}
