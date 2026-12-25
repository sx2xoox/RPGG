package gg.resona.zone.build.lair;

import gg.resona.zone.build.SitePlanner;
import gg.resona.zone.terrain.WorldLayout;

/** A region boss's den: a place added after the world was generated, so it brings its own site. */
abstract class Lair implements SitePlanner {
    private final WorldLayout.Site site;

    Lair(String id, String region, double x, double z) {
        site = new WorldLayout.Site(id, "lair", region, x, z, 26, "none", null, 0, true, null);
    }

    @Override
    public final String site() {
        return site.id();
    }

    @Override
    public final WorldLayout.Site own() {
        return site;
    }

    @Override
    public int version() {
        return 2;
    }

    /** After every landmark and arena. */
    @Override
    public int priority() {
        return 60;
    }
}
