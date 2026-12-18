package gg.resona.zone.build.belfry;

import gg.resona.zone.build.SitePlanner;

import java.util.function.Consumer;

/** Fallen Belfry site planners (docs/WORLD.md §3.8). The Hushing Gargoyle lives in the statues package. */
public final class BelfryPlanners {
    private BelfryPlanners() {
    }

    public static void register(Consumer<SitePlanner> add) {
        add.accept(new LastLanding());
        add.accept(new BrokenChoir());
        add.accept(new CrownDebris());
        add.accept(new SerbansCathedral());
        add.accept(new VelkarSpire());
        add.accept(new LastBellwardenGrave());
    }
}
