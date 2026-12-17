package gg.resona.item.model;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;

import java.util.ArrayList;
import java.util.List;

/**
 * Rolled data of a gear instance, stored as JSON in the item's PDC ({@code resona:item_data}).
 * Plain Gson POJO: add fields freely, never change a field's type. {@link #v} is the schema version.
 */
public final class ItemData {

    public static final int SCHEMA = 1;
    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();

    public int v = SCHEMA;
    public String def;
    public int ilvl = 1;
    public String rarity = "common";
    /** Base rolls before enhancement. */
    public double dmgMin;
    public double dmgMax;
    public double armor;
    public List<Affix> implicits = new ArrayList<>();
    public List<Affix> affixes = new ArrayList<>();
    /** Unique affixes of named items and the mythic bonus roll. */
    public List<Affix> uniques = new ArrayList<>();
    public int enhance;
    public int sockets;
    /** Socketed gem item ids, at most {@link #sockets} entries. */
    public List<String> gems = new ArrayList<>();
    /** Account UUID this item is bound to, or null. */
    public String bound;
    /** Crafting quality 0 (normal) .. 4 (masterwork); -1 when not crafted. */
    public int quality = -1;
    public String crafter;
    public long created;
    /** Player lock: a locked item cannot be salvaged, sold, dropped or traded. */
    public boolean locked;
    /** Index into {@link #affixes} fixed as the item's reforge slot (only it may be reforged), or -1. */
    public int reforgeIndex = -1;
    /** Number of reforges performed (cost escalation). */
    public int reforges;

    public static final class Affix {
        public String id;
        public int tier;
        public double value;

        public Affix() {
        }

        public Affix(String id, int tier, double value) {
            this.id = id;
            this.tier = tier;
            this.value = value;
        }

        public AffixRoll toRoll() {
            return new AffixRoll(id, tier, value);
        }

        public static Affix of(AffixRoll r) {
            return new Affix(r.affixId(), r.tier(), r.value());
        }
    }

    public Rarity rarityEnum() {
        Rarity r = Rarity.parseOrNull(rarity);
        return r == null ? Rarity.COMMON : r;
    }

    public String toJson() {
        return GSON.toJson(this);
    }

    /** Parses and normalizes; returns null for unreadable input. */
    public static ItemData fromJson(String json) {
        if (json == null || json.isBlank()) return null;
        try {
            ItemData d = GSON.fromJson(json, ItemData.class);
            if (d == null || d.def == null) return null;
            d.normalize();
            return d;
        } catch (JsonParseException | IllegalStateException e) {
            return null;
        }
    }

    public ItemData copy() {
        ItemData d = fromJson(toJson());
        if (d == null) throw new IllegalStateException("ItemData copy failed");
        return d;
    }

    private void normalize() {
        if (implicits == null) implicits = new ArrayList<>();
        if (affixes == null) affixes = new ArrayList<>();
        if (uniques == null) uniques = new ArrayList<>();
        if (gems == null) gems = new ArrayList<>();
        implicits.removeIf(a -> a == null || a.id == null);
        affixes.removeIf(a -> a == null || a.id == null);
        uniques.removeIf(a -> a == null || a.id == null);
        gems.removeIf(g -> g == null || g.isBlank());
        if (rarity == null) rarity = "common";
        ilvl = Math.clamp(ilvl, 1, ItemDef.MAX_ITEM_LEVEL);
        enhance = Math.clamp(enhance, 0, 15);
        sockets = Math.clamp(sockets, 0, 3);
        while (gems.size() > sockets) gems.removeLast();
        quality = Math.clamp(quality, -1, 4);
        if (reforgeIndex < -1 || reforgeIndex >= affixes.size()) reforgeIndex = -1;
        reforges = Math.max(0, reforges);
    }
}
