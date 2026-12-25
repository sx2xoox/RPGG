package gg.resona.zone.build.lair;

import gg.resona.zone.build.SitePlanner;

import java.util.function.Consumer;

/** The dens of the seven region bosses (docs/modules/region_bosses.md). */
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
    }
}
