package gg.resona.progression.common;

import gg.resona.core.event.Activity;

import java.util.Map;

/**
 * Matches {@link gg.resona.core.event.RpgActivityEvent}s: activity type, optional key matcher, and conditions on context
 * entries. A condition name is looked up first in the event context, then in derived attributes the engine adds for
 * the key ({@code mob_category}, {@code mob_rank}, {@code item_category}, {@code item_rarity}, {@code zone_type}).
 * Shared by achievements and season objectives. Pure.
 */
public record ActivityFilter(Activity activity, ValueMatcher key, Map<String, ValueMatcher> where) {

    public ActivityFilter {
        where = where == null ? Map.of() : Map.copyOf(where);
    }

    public boolean matches(Activity a, String eventKey, Map<String, String> context, Map<String, String> attributes) {
        if (a != activity) return false;
        if (key != null && !key.test(eventKey)) return false;
        for (Map.Entry<String, ValueMatcher> e : where.entrySet()) {
            String v = context.get(e.getKey());
            if (v == null && attributes != null) v = attributes.get(e.getKey());
            if (!e.getValue().test(v)) return false;
        }
        return true;
    }
}
