package gg.resona.adventure.model;

import java.util.List;

/**
 * A world event ({@code content/world_events/*.yml}).
 *
 * @param zones      zone module ids where it can happen
 * @param weight     weight among the eligible events of a zone
 * @param duration   seconds (including the warning phase)
 * @param cooldown   seconds before the same event can open again in the same zone
 * @param minPlayers players in the zone required
 * @param twist      the zone's twist on the event, or null (docs/modules/diversity_world.md §2.5)
 */
public record WorldEventDef(String id, EventType type, List<String> zones, double weight, int duration, int cooldown,
                            int minPlayers, RewardSpec rewards, EventParams params, EventTwist twist) {
    public WorldEventDef {
        zones = List.copyOf(zones);
    }

    @SuppressWarnings("unchecked")
    public <P extends EventParams> P params(Class<P> type) {
        return type.isInstance(params) ? (P) params : null;
    }
}
