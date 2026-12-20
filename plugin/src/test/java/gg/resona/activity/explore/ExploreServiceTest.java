package gg.resona.activity.explore;

import gg.resona.zone.model.ZoneDef;
import gg.resona.zone.model.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

/** Exploration milestones count explored places, not opt-in PvP areas (docs/modules/diversity_activities.md §4). */
class ExploreServiceTest {

    private static ZoneDef zone(String id, ZoneType type) {
        return new ZoneDef(id, id, "", type, 0, 0, null, 0, null, type.defaults(), null, 0, "text",
                List.of(), null, List.of());
    }

    @Test
    void arenaCountsNeitherInTotalNorInFound() {
        List<ZoneDef> all = List.of(
                zone("lumen_harbor", ZoneType.SAFE_TOWN),
                zone("whispering_fields", ZoneType.FIELD),
                zone("arena", ZoneType.PVP));
        assertArrayEquals(new int[]{1, 2},
                ExploreService.countZones(all, Set.of("whispering_fields", "arena")));
        assertArrayEquals(new int[]{0, 2}, ExploreService.countZones(all, Set.of("arena")));
        assertArrayEquals(new int[]{2, 2},
                ExploreService.countZones(all, Set.of("lumen_harbor", "whispering_fields", "arena")));
    }
}
