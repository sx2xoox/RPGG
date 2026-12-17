package gg.resona.item.forge;

import gg.resona.item.model.ItemDef;
import gg.resona.item.model.Rarity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Index of the forge's content roles, rebuilt after every content load. Roles are item tags:
 * {@value #TAG_PROTECTION}, {@value #TAG_BLESSING}, {@value #TAG_DRILL} (one item each) and {@value #TAG_REFORGE}
 * (reforge stones; each stone's {@code item_level} range is the gear level band it reforges).
 * Missing roles leave the matching feature unavailable (the validator reports them).
 */
public record ForgeCatalog(String protection, String blessing, String drill, List<ItemDef> reforgeStones,
                           Map<String, GemFamily> families, Map<String, GemFamily> byGem, Map<Rarity, SalvageRule> salvage) {

    public static final String TAG_PROTECTION = "forge_protection";
    public static final String TAG_BLESSING = "forge_blessing";
    public static final String TAG_DRILL = "forge_drill";
    public static final String TAG_REFORGE = "forge_reforge";

    public static final ForgeCatalog EMPTY = new ForgeCatalog(null, null, null, List.of(), Map.of(), Map.of(), Map.of());

    public static ForgeCatalog build(Map<String, ItemDef> items, Map<String, GemFamily> gems, Map<String, SalvageRule> salvage) {
        List<ItemDef> stones = new ArrayList<>();
        for (ItemDef d : items.values()) if (!d.isGear() && d.hasTag(TAG_REFORGE)) stones.add(d);
        stones.sort(Comparator.comparingInt(ItemDef::itemLevelMin).thenComparing(ItemDef::id));
        Map<String, GemFamily> byGem = new HashMap<>();
        for (GemFamily f : gems.values()) for (String g : f.ranks()) byGem.putIfAbsent(g, f);
        Map<Rarity, SalvageRule> byRarity = new EnumMap<>(Rarity.class);
        for (SalvageRule r : salvage.values()) byRarity.putIfAbsent(r.rarity(), r);
        return new ForgeCatalog(role(items, TAG_PROTECTION), role(items, TAG_BLESSING), role(items, TAG_DRILL),
                List.copyOf(stones), Map.copyOf(gems), Map.copyOf(byGem), Map.copyOf(byRarity));
    }

    /** First (by id) non-gear item with the tag, or null. */
    static String role(Map<String, ItemDef> items, String tag) {
        return items.values().stream().filter(d -> !d.isGear() && d.hasTag(tag)).map(ItemDef::id).sorted().findFirst().orElse(null);
    }

    /** Reforge stone whose level band contains {@code itemLevel}, or null. */
    public String reforgeStoneFor(int itemLevel) {
        for (ItemDef d : reforgeStones) {
            if (itemLevel >= d.itemLevelMin() && itemLevel <= d.itemLevelMax()) return d.id();
        }
        return null;
    }

    public GemFamily familyOf(String gemId) {
        return gemId == null ? null : byGem.get(gemId);
    }

    /** Rank of a gem item (1-based), or 0 when it belongs to no family. */
    public int rankOf(String gemId) {
        GemFamily f = familyOf(gemId);
        return f == null ? 0 : f.rankOf(gemId);
    }

    public SalvageRule salvageRule(Rarity rarity) {
        return salvage.get(rarity);
    }
}
