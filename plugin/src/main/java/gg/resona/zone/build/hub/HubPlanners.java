package gg.resona.zone.build.hub;

import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.SitePlanner;
import gg.resona.zone.worldgen.BlockPlan;

import java.util.function.Consumer;

/**
 * Lumen Harbor (Lv 1–5, docs/WORLD.md §3.1): the region's site planners. The hub town itself (r <= 62 around the
 * origin) is built by {@code gg.resona.zone.worldgen.HubPlanner}; these are the structures around it.
 */
public final class HubPlanners {
    private HubPlanners() {
    }

    public static void register(Consumer<SitePlanner> add) {
        add.accept(new SitePlanner() {
            @Override
            public String site() {
                return "listening_pilgrim";
            }

            @Override
            public int version() {
                return ListeningPilgrim.VERSION;
            }

            @Override
            public int priority() {
                return 20;
            }

            @Override
            public BlockPlan plan(SiteContext ctx) {
                return ListeningPilgrim.plan(ctx.ground, ctx.site.x(), ctx.site.z(), ctx.site.facing(), ctx.layout.seaLevel);
            }
        });
        add.accept(new SitePlanner() {
            @Override
            public String site() {
                return "lumen_outskirts";
            }

            @Override
            public int version() {
                return LumenOutskirts.VERSION;
            }

            @Override
            public int priority() {
                return 50;
            }

            @Override
            public BlockPlan plan(SiteContext ctx) {
                return LumenOutskirts.plan(ctx);
            }
        });
    }
}
