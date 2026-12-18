package gg.resona.zone.build.deep;

import gg.resona.zone.build.SitePlanner;

import java.util.function.Consumer;

/**
 * Hollow Deep site planners (docs/WORLD.md §3.7, §23). The Lantern Moth statue is {@code statues/MothStatue}
 * (registered by {@code StatuePlanners}); every plan here keeps out of its r 32.
 */
public final class DeepPlanners {
    private DeepPlanners() {
    }

    public static void register(Consumer<SitePlanner> add) {
        add.accept(new HangingVillage());
        add.accept(new PriestsStair());
        add.accept(new TheClapper());
        add.accept(new ChainsideStair());
        add.accept(new EdgeOfQuiet());
        add.accept(new EntrancedMine());
        add.accept(new DeepRiftScar());
    }
}
