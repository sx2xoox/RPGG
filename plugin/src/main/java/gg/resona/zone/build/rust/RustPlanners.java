package gg.resona.zone.build.rust;

import gg.resona.zone.build.SitePlanner;

import java.util.function.Consumer;

/** Rustwood (Lv 12–25, docs/WORLD.md §3.3): every site planner of the region except the stag statue (statues package). */
public final class RustPlanners {
    private RustPlanners() {
    }

    public static void register(Consumer<SitePlanner> add) {
        add.accept(new Cogvale());
        add.accept(new IronOak());
        add.accept(new StoppedClockwork());
        add.accept(new Rustfall());
        add.accept(new ColossusGrave());
        add.accept(new ClocaraNest());
        add.accept(new RustRift());
    }
}
