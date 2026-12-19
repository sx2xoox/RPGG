package gg.resona.zone.build.statues;

import gg.resona.zone.build.SitePlanner;

import java.util.function.Consumer;

/**
 * The eight regional mascot statues, built from the user's concept drawings (docs/world/statues/README.md, PLAN.md).
 * Registered last in {@code Planners}, so a statue planner here replaces an older region planner for the same site.
 * The pilgrim and the ram stay with the hub / fields planners until the world-build work on those regions is done
 * (PLAN.md §0.1, {@code REPLACE_HUB_FIELDS}).
 */
public final class StatuePlanners {

    /** Replace hub/ListeningPilgrim and fields/BellowingRam (only once world-build has finished those regions). */
    public static final boolean REPLACE_HUB_FIELDS = false;

    private StatuePlanners() {
    }

    public static void register(Consumer<SitePlanner> add) {
        add.accept(new ScorpionStatue());
        add.accept(new StagStatue());
        add.accept(new WolfStatue());
        add.accept(new HeronStatue());
        add.accept(new MothStatue());
        add.accept(new GargoyleStatue());
    }
}
