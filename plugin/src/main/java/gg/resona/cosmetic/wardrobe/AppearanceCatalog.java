package gg.resona.cosmetic.wardrobe;

import gg.resona.item.model.ItemDef;
import gg.resona.item.model.Rarity;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Every wardrobe look, built from the item definitions. Items of one kind that share model and equipment asset
 * form one appearance. Rebuilt when content reloads; immutable.
 */
public final class AppearanceCatalog {

    public static final AppearanceCatalog EMPTY = new AppearanceCatalog(List.of());

    private final Map<String, Appearance> byId = new LinkedHashMap<>();
    private final Map<String, Appearance> byItem = new HashMap<>();
    private final Map<String, List<Appearance>> byKind = new LinkedHashMap<>();

    private AppearanceCatalog(List<Appearance> list) {
        for (Appearance a : list) {
            byId.put(a.id(), a);
            for (String i : a.items()) byItem.put(i, a);
            byKind.computeIfAbsent(a.kind(), k -> new ArrayList<>()).add(a);
        }
        byKind.replaceAll((k, v) -> List.copyOf(v));
    }

    public static AppearanceCatalog build(Collection<ItemDef> defs) {
        Map<String, List<ItemDef>> groups = new LinkedHashMap<>();
        List<ItemDef> sorted = new ArrayList<>(defs);
        sorted.sort(Comparator.comparingInt((ItemDef d) -> d.requiredLevel(d.itemLevelMin())).thenComparing(ItemDef::id));
        for (ItemDef d : sorted) {
            String kind = Kinds.of(d);
            if (kind == null) continue;
            String key = kind + "|" + d.model() + "|" + Objects.toString(d.equipmentAsset(), "");
            groups.computeIfAbsent(key, k -> new ArrayList<>()).add(d);
        }
        List<Appearance> out = new ArrayList<>();
        for (List<ItemDef> g : groups.values()) {
            ItemDef first = g.getFirst();
            Rarity best = Rarity.COMMON;
            List<String> ids = new ArrayList<>();
            for (ItemDef d : g) {
                ids.add(d.id());
                Rarity r = d.setId() != null ? Rarity.LEGENDARY : d.rarity() != null ? d.rarity() : d.minRarity();
                if (r != null && r.ordinal() > best.ordinal()) best = r;
            }
            out.add(new Appearance(first.id(), Kinds.of(first), Kinds.slot(Kinds.of(first)), first.model(), first.equipmentAsset(), first.name(),
                    best, first.requiredLevel(first.itemLevelMin()), ids));
        }
        return new AppearanceCatalog(out);
    }

    public @Nullable Appearance get(String id) {
        return id == null ? null : byId.get(id);
    }

    /** Appearance an item definition belongs to. */
    public @Nullable Appearance ofItem(String itemId) {
        return itemId == null ? null : byItem.get(itemId);
    }

    /** Every look that fits an item of this kind. */
    public List<Appearance> kind(String kind) {
        List<Appearance> own = byKind.getOrDefault(kind, List.of()), any = byKind.getOrDefault(Kinds.ANY_HELMET, List.of());
        if (any.isEmpty() || !kind.startsWith("helmet:") || kind.equals(Kinds.ANY_HELMET)) return own;
        List<Appearance> out = new ArrayList<>(own);
        out.addAll(any);
        return out;
    }

    public Collection<Appearance> all() {
        return byId.values();
    }

    public int size() {
        return byId.size();
    }
}
