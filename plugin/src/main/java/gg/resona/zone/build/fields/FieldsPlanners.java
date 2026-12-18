package gg.resona.zone.build.fields;

import gg.resona.zone.build.SitePlanner;

import java.util.function.Consumer;

/** Whispering Fields (Lv 1–12, docs/WORLD.md §3.2): every site planner of the region. */
public final class FieldsPlanners {
    private FieldsPlanners() {
    }

    public static void register(Consumer<SitePlanner> add) {
        add.accept(new ReedpipeVillage());
        add.accept(new BellowingRam());
        add.accept(new SingingStones());
        add.accept(new ScarecrowHill());
        add.accept(new OldMillRace());
        add.accept(new FirstShardfall());
        add.accept(new TollRidgeOverlook());
        add.accept(new BransQuarry());
        add.accept(new RiftScar());
        add.accept(new PilgrimArch());
    }
}
