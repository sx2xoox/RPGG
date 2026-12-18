package gg.resona.zone.build.tundra;

import gg.resona.zone.build.SitePlanner;

import java.util.function.Consumer;

/** Hushed Tundra site planners (docs/WORLD.md §3.5). The Last Howl statue is owned by the statue workflow. */
public final class TundraPlanners {
    private TundraPlanners() {
    }

    public static void register(Consumer<SitePlanner> add) {
        add.accept(new BellwardenCamp());
        add.accept(new FrozenBellPost());
        add.accept(new WolfPass());
        add.accept(new FrozenChoir());
        add.accept(new SoundlessLake());
        add.accept(new OrvinsIceThrone());
        add.accept(new TundraRiftScar());
    }
}
