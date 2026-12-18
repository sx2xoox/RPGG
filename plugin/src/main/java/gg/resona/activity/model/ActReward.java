package gg.resona.activity.model;

import java.util.List;
import java.util.Map;

/**
 * What an activity pays. {@code xp} is in "same-level normal mobs" ({@code Balance.mobXp(level, NORMAL) × xp}), so
 * every reward scales with the level it is paid at (docs/modules/diversity_activities.md §0.3).
 *
 * @param xp         normal-mob equivalents of character experience
 * @param goldMin    gold, rolled in [goldMin, goldMax]
 * @param seals      artisan seals
 * @param reputation faction id → amount
 * @param titles     title ids (account-wide, granted once)
 * @param items      item id → amount
 */
public record ActReward(double xp, long goldMin, long goldMax, long seals, Map<String, Integer> reputation,
                        List<String> titles, Map<String, Integer> items) {

    public static final ActReward NONE = new ActReward(0, 0, 0, 0, Map.of(), List.of(), Map.of());

    public ActReward {
        reputation = Map.copyOf(reputation);
        titles = List.copyOf(titles);
        items = Map.copyOf(items);
        if (goldMax < goldMin) goldMax = goldMin;
    }

    public boolean isEmpty() {
        return xp <= 0 && goldMax <= 0 && seals <= 0 && reputation.isEmpty() && titles.isEmpty() && items.isEmpty();
    }

    /** Every amount multiplied (titles and items stay as they are). */
    public ActReward scaled(double f) {
        if (f == 1) return this;
        java.util.Map<String, Integer> rep = new java.util.LinkedHashMap<>();
        reputation.forEach((k, v) -> rep.put(k, (int) Math.round(v * f)));
        return new ActReward(xp * f, Math.round(goldMin * f), Math.round(goldMax * f), Math.round(seals * f), rep, titles, items);
    }
}
