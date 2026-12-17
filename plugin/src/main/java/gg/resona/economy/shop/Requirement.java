package gg.resona.economy.shop;

import java.util.Set;

/**
 * Purchase requirement of a shop entry. {@code faction}/{@code rank} are checked through the reputation hook
 * ({@link gg.resona.economy.ShopService#setReputationHook}); without a hook such entries cannot be bought.
 */
public record Requirement(int minLevel, Set<String> classes, String faction, int rank) {

    public static final Requirement NONE = new Requirement(0, Set.of(), null, 0);

    public boolean none() {
        return minLevel <= 1 && classes.isEmpty() && faction == null;
    }
}
