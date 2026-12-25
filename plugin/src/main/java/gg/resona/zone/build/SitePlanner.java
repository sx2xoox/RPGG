package gg.resona.zone.build;

import gg.resona.zone.terrain.TerrainModel;
import gg.resona.zone.terrain.WorldLayout;
import gg.resona.zone.worldgen.BlockPlan;

/**
 * Builds the plan for one layout site. Implementations are pure (read only the {@link SiteContext}); bump
 * {@link #version()} whenever the output changes so existing worlds rebuild the structure in place.
 */
public interface SitePlanner {

    /** Layout site id this planner builds. */
    String site();

    int version();

    /** Lower runs first (towns 10, statues 20, landmarks 30, arenas 40, small markers 50). */
    default int priority() {
        return 30;
    }

    /**
     * The site itself, for places added after the world was generated: the layout file is part of every structure's
     * signature, so a new entry there would rebuild them all. Null = the layout knows it.
     */
    default WorldLayout.Site own() {
        return null;
    }

    /** The site this planner builds on, or null when neither it nor the layout knows it. */
    static WorldLayout.Site site(SitePlanner p, TerrainModel model) {
        WorldLayout.Site own = p.own();
        return own != null ? own : model.layout.site(p.site());
    }

    BlockPlan plan(SiteContext ctx);
}
