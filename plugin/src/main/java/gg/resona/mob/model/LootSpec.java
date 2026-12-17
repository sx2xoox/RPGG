package gg.resona.mob.model;

import gg.resona.core.balance.Balance.MobRank;

import java.util.EnumMap;
import java.util.Map;

/**
 * Loot tables (item module ids) per rank. A mob promoted above the ranks it lists uses the highest listed table
 * with extra rolls, so a normal mob turned champion still drops more than its normal version.
 */
public record LootSpec(Map<MobRank, String> tables) {

    public static final LootSpec NONE = new LootSpec(Map.of());

    public LootSpec {
        tables = Map.copyOf(tables.isEmpty() ? Map.of() : new EnumMap<>(tables));
    }

    public record Roll(String table, int rolls) {
    }

    /** The table and number of rolls for a mob of {@code rank}, or null when it drops nothing. */
    public Roll forRank(MobRank rank) {
        String exact = tables.get(rank);
        if (exact != null) return new Roll(exact, 1);
        MobRank best = null;
        for (MobRank r : MobRank.values()) {
            if (r.ordinal() <= rank.ordinal() && tables.containsKey(r)) best = r;
        }
        if (best == null) return null;
        return new Roll(tables.get(best), 1 + (rank.ordinal() - best.ordinal()));
    }

    public boolean isEmpty() {
        return tables.isEmpty();
    }
}
