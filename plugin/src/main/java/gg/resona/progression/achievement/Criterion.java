package gg.resona.progression.achievement;

import gg.resona.progression.common.ActivityFilter;

/**
 * What an achievement measures.
 * <ul>
 *   <li>{@code COUNT}: matching events (or, with {@code sum}, the sum of their amounts)</li>
 *   <li>{@code MAX}: highest amount of a matching event (levels, rift tier, enhance level)</li>
 *   <li>{@code DISTINCT}: different event keys seen</li>
 *   <li>{@code STATE}: a {@link StateMetric} read from the live state</li>
 * </ul>
 */
public record Criterion(Type type, ActivityFilter filter, boolean sum, StateMetric metric, String param) {

    public enum Type { COUNT, MAX, DISTINCT, STATE }

    public boolean stored() {
        return type != Type.STATE;
    }
}
