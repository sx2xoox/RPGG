package gg.resona.item;

import gg.resona.item.model.AffixRoll;
import gg.resona.item.model.BindRule;
import gg.resona.item.model.ItemData;
import gg.resona.item.model.ItemDef;
import gg.resona.item.model.Rarity;
import gg.resona.item.roll.ItemBalance;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Read-only view of a custom item stack. For gear the rolled {@link ItemData} is available; stackables
 * expose only their definition. Instances are snapshots: they do not track later changes to the stack.
 */
public final class RpgItemView {

    private final ItemDef def;
    private final ItemData data; // shared cached instance: never mutated
    private final String uid;
    private final int amount;

    RpgItemView(ItemDef def, ItemData data, String uid, int amount) {
        this.def = def;
        this.data = data;
        this.uid = uid;
        this.amount = amount;
    }

    public ItemDef def() {
        return def;
    }

    public String defId() {
        return def.id();
    }

    public boolean isGear() {
        return data != null;
    }

    public int amount() {
        return amount;
    }

    /** Unique instance id (gear only). */
    public Optional<String> uid() {
        return Optional.ofNullable(uid);
    }

    public int itemLevel() {
        return data != null ? data.ilvl : def.itemLevelMin();
    }

    public Rarity rarity() {
        if (data != null) return data.rarityEnum();
        return def.rarity() == null ? Rarity.COMMON : def.rarity();
    }

    public boolean isSetItem() {
        return def.setId() != null;
    }

    public int requiredLevel() {
        return def.requiredLevel(itemLevel());
    }

    public int enhance() {
        return data == null ? 0 : data.enhance;
    }

    public double baseDamageMin() {
        return data == null ? 0 : data.dmgMin;
    }

    public double baseDamageMax() {
        return data == null ? 0 : data.dmgMax;
    }

    public double baseArmor() {
        return data == null ? 0 : data.armor;
    }

    /** Weapon minimum damage including enhancement. */
    public double damageMin() {
        return ItemBalance.enhanced(baseDamageMin(), enhance());
    }

    public double damageMax() {
        return ItemBalance.enhanced(baseDamageMax(), enhance());
    }

    /** Armor including enhancement. */
    public double armor() {
        return ItemBalance.enhanced(baseArmor(), enhance());
    }

    public List<AffixRoll> implicits() {
        return data == null ? List.of() : data.implicits.stream().map(ItemData.Affix::toRoll).toList();
    }

    public List<AffixRoll> affixes() {
        return data == null ? List.of() : data.affixes.stream().map(ItemData.Affix::toRoll).toList();
    }

    public List<AffixRoll> uniques() {
        return data == null ? List.of() : data.uniques.stream().map(ItemData.Affix::toRoll).toList();
    }

    public int sockets() {
        return data == null ? 0 : data.sockets;
    }

    public List<String> gems() {
        return data == null ? List.of() : List.copyOf(data.gems);
    }

    public Optional<UUID> boundTo() {
        if (data == null || data.bound == null) return Optional.empty();
        try {
            return Optional.of(UUID.fromString(data.bound));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    /** Player lock (blocks salvage, selling, dropping and trading). */
    public boolean isLocked() {
        return data != null && data.locked;
    }

    /** Index of the random affix fixed as reforge slot, or -1. */
    public int reforgeIndex() {
        return data == null ? -1 : data.reforgeIndex;
    }

    /** Reforges performed on this instance. */
    public int reforges() {
        return data == null ? 0 : data.reforges;
    }

    public boolean isBound() {
        return data != null && data.bound != null;
    }

    public BindRule bindRule() {
        return BindRule.effective(def.bind(), rarity());
    }

    /** Crafting quality 0..4, or -1 when not crafted. */
    public int quality() {
        return data == null ? -1 : data.quality;
    }

    public Optional<String> crafter() {
        return Optional.ofNullable(data == null ? null : data.crafter);
    }

    /** Unit sell price. */
    public long sellValue() {
        return ItemBalance.sellValue(def, itemLevel(), rarity());
    }

    /** A private copy of the rolled data (gear only). */
    public Optional<ItemData> dataCopy() {
        return Optional.ofNullable(data == null ? null : data.copy());
    }

    ItemData data() {
        return data;
    }
}
