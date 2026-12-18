package gg.resona.adventure.data;

import java.util.HashMap;
import java.util.Map;

/** Account data {@code adventure.account}: variant hunting log shared by all characters. */
public final class AdventureAccount {
    /** Variant mob id → first kill (epoch ms). */
    public Map<String, Long> variants = new HashMap<>();
    /** Variant mob id → kills. */
    public Map<String, Integer> variantKills = new HashMap<>();
}
