package gg.resona.zone.build;

import gg.resona.zone.build.fields.FieldsPlanners;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Registry of site planners by layout site id. Regions add theirs here (one line per region). */
public final class Planners {
    private static final Map<String, SitePlanner> ALL = new LinkedHashMap<>();

    static {
        FieldsPlanners.register(Planners::add);
        gg.resona.zone.build.hub.HubPlanners.register(Planners::add);
        gg.resona.zone.build.rust.RustPlanners.register(Planners::add);
        gg.resona.zone.build.statues.StatuePlanners.register(Planners::add);
        gg.resona.zone.build.dunes.DunesPlanners.register(Planners::add);
        gg.resona.zone.build.tundra.TundraPlanners.register(Planners::add);
        gg.resona.zone.build.mire.MirePlanners.register(Planners::add);
        gg.resona.zone.build.deep.DeepPlanners.register(Planners::add);
        gg.resona.zone.build.belfry.BelfryPlanners.register(Planners::add);
    }

    private Planners() {
    }

    static void add(SitePlanner p) {
        ALL.put(p.site(), p);
    }

    public static SitePlanner get(String site) {
        return ALL.get(site);
    }

    /** All planners, by priority then registration order. */
    public static List<SitePlanner> all() {
        List<SitePlanner> l = new ArrayList<>(ALL.values());
        l.sort((a, b) -> Integer.compare(a.priority(), b.priority()));
        return Collections.unmodifiableList(l);
    }
}
