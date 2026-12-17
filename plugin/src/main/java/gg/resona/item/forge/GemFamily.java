package gg.resona.item.forge;

import java.util.List;

/**
 * A gem family ({@code content/gems/*.yml}): its rank items in ascending order. Stats live on the gem items
 * ({@code socket_stats}); the family defines identity and the combine ladder.
 *
 * @param color palette tag used for the family name in menus
 * @param ranks gem item ids, index 0 = rank 1
 */
public record GemFamily(String id, String name, String color, List<String> ranks) {

    /** Rank (1-based) of a gem item in this family, or 0. */
    public int rankOf(String itemId) {
        int i = ranks.indexOf(itemId);
        return i < 0 ? 0 : i + 1;
    }

    /** Item id of rank {@code rank} (1-based), or null. */
    public String item(int rank) {
        return rank < 1 || rank > ranks.size() ? null : ranks.get(rank - 1);
    }

    public int maxRank() {
        return ranks.size();
    }
}
