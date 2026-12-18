package gg.resona.zone.build.mire;

import gg.resona.zone.build.SitePlanner;

import java.util.function.Consumer;

/** Ashen Mire site planners (docs/WORLD.md §3.6). */
public final class MirePlanners {
    private MirePlanners() {
    }

    public static void register(Consumer<SitePlanner> add) {
        add.accept(new EmberFerry());
        add.accept(new DrownedChapel());
        add.accept(new MireRiftScar());
        add.accept(new SunkenBelltower());
        add.accept(new AshHeap());
        add.accept(new BurntAbbey());
        add.accept(new AshgorgeBridge());
        add.accept(new HessasBrood());
    }
}
