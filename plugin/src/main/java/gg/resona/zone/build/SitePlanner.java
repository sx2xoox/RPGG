package gg.resona.zone.build;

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

    BlockPlan plan(SiteContext ctx);
}
