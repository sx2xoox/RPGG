package gg.resona.zone.build.mire;

import gg.resona.zone.build.SitePlanner;

import java.util.function.Consumer;

/** Ashen Mire site planners (docs/WORLD.md §3.6). */
public final class MirePlanners {
    private MirePlanners() {
    }

    public static void register(Consumer<SitePlanner> add) {
        add.accept(new EmberFerry());
    }
}
