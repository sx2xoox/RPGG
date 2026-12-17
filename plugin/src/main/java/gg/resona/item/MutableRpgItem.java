package gg.resona.item;

import gg.resona.item.model.AffixDef;
import gg.resona.item.model.AffixKind;
import gg.resona.item.model.AffixRoll;
import gg.resona.item.model.ItemData;
import gg.resona.item.model.ItemDef;
import gg.resona.item.model.Rarity;
import gg.resona.item.roll.AffixRoller;
import gg.resona.item.roll.ItemBalance;
import gg.resona.item.roll.ItemGenerator;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.random.RandomGenerator;

/**
 * Mutable access to a gear instance's rolled data inside {@link ItemService#edit}. All setters validate and
 * clamp; the stack is re-rendered after the edit completes.
 */
public final class MutableRpgItem {

    private final ItemDef def;
    private final ItemData data;
    private final ItemGenerator generator;
    private final java.util.function.Function<String, AffixDef> affixes;
    private final java.util.function.Function<String, ItemDef> items;

    MutableRpgItem(ItemDef def, ItemData data, ItemGenerator generator,
                   java.util.function.Function<String, AffixDef> affixes, java.util.function.Function<String, ItemDef> items) {
        this.def = def;
        this.data = data;
        this.generator = generator;
        this.affixes = affixes;
        this.items = items;
    }

    public ItemDef def() {
        return def;
    }

    public int itemLevel() {
        return data.ilvl;
    }

    public Rarity rarity() {
        return data.rarityEnum();
    }

    public int enhance() {
        return data.enhance;
    }

    public void enhance(int level) {
        data.enhance = Math.clamp(level, 0, ItemBalance.MAX_ENHANCE);
    }

    public int sockets() {
        return data.sockets;
    }

    /** Sets the socket count (0..max sockets of the definition). Gems beyond the new count are removed. */
    public void sockets(int count) {
        data.sockets = Math.clamp(count, 0, Math.min(ItemBalance.MAX_SOCKETS, def.maxSockets()));
        while (data.gems.size() > data.sockets) data.gems.removeLast();
    }

    public List<String> gems() {
        return List.copyOf(data.gems);
    }

    /** Inserts a gem item id into a free socket. Returns false if there is no free socket or it is not a gem. */
    public boolean addGem(String gemItemId) {
        ItemDef gem = items.apply(gemItemId);
        if (gem == null || gem.socketStats().isEmpty() || data.gems.size() >= data.sockets) return false;
        data.gems.add(gemItemId);
        return true;
    }

    /** Removes and returns the gem at {@code index}. */
    public Optional<String> removeGem(int index) {
        if (index < 0 || index >= data.gems.size()) return Optional.empty();
        return Optional.of(data.gems.remove(index));
    }

    public Optional<UUID> boundTo() {
        try {
            return Optional.ofNullable(data.bound == null ? null : UUID.fromString(data.bound));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    public void bind(UUID account) {
        data.bound = account == null ? null : account.toString();
    }

    public void unbind() {
        data.bound = null;
    }

    public int quality() {
        return data.quality;
    }

    /** Crafting quality 0 (normal) .. 4 (masterwork); -1 clears. */
    public void quality(int quality) {
        data.quality = Math.clamp(quality, -1, 4);
    }

    public void crafter(String name) {
        data.crafter = name == null || name.isBlank() ? null : name.substring(0, Math.min(32, name.length()));
    }

    public List<AffixRoll> affixes() {
        return data.affixes.stream().map(ItemData.Affix::toRoll).toList();
    }

    /**
     * Rerolls the random affix at {@code index} into a different affix of the same kind (reforging).
     * Returns false if the index is invalid or no alternative is available.
     */
    public boolean rerollAffix(int index, RandomGenerator rng) {
        if (index < 0 || index >= data.affixes.size()) return false;
        AffixDef current = affixes.apply(data.affixes.get(index).id);
        if (current == null || !current.kind().isRandom()) return false;
        AffixRoll roll = AffixRoller.reroll(def, data.ilvl, data.rarityEnum(), generator.pool(), current,
                generator.groupsExcept(data, index), rng);
        if (roll == null) return false;
        data.affixes.set(index, ItemData.Affix.of(roll));
        return true;
    }

    /** Rerolls only the value of the affix at {@code index} within its current tier. */
    public boolean rerollAffixValue(int index, RandomGenerator rng) {
        if (index < 0 || index >= data.affixes.size()) return false;
        ItemData.Affix a = data.affixes.get(index);
        AffixDef def = affixes.apply(a.id);
        if (def == null || def.tier(a.tier) == null) return false;
        a.value = AffixRoller.rollValue(def, def.tier(a.tier), data.ilvl, rng);
        return true;
    }

    /**
     * Adds an extra random affix of the given kind (e.g. masterwork crafting). Respects exclusivity groups.
     * Returns false when no compatible affix exists.
     */
    public boolean addRandomAffix(AffixKind kind, RandomGenerator rng) {
        if (!kind.isRandom()) return false;
        AffixDef pick = AffixRoller.pickOfKind(def, data.ilvl, generator.pool(), kind, generator.groupsExcept(data, -1), rng);
        if (pick == null) return false;
        data.affixes.add(ItemData.Affix.of(AffixRoller.rollTiered(pick, data.ilvl, data.rarityEnum(), rng)));
        return true;
    }

    // ------------------------------------------------------------------ forge

    public boolean locked() {
        return data.locked;
    }

    /** Player lock (blocks salvage, selling, dropping and trading). */
    public void locked(boolean locked) {
        data.locked = locked;
    }

    /** Index of the random affix fixed as this item's reforge slot, or -1 when none was chosen yet. */
    public int reforgeIndex() {
        return data.reforgeIndex;
    }

    public int reforges() {
        return data.reforges;
    }

    /**
     * Records a reforge of the random affix at {@code index}: fixes it as the item's reforge slot and counts the
     * reforge (cost escalation). Returns false when the index is not a random affix or another slot is fixed.
     */
    public boolean markReforged(int index) {
        if (index < 0 || index >= data.affixes.size()) return false;
        if (data.reforgeIndex >= 0 && data.reforgeIndex != index) return false;
        AffixDef current = affixes.apply(data.affixes.get(index).id);
        if (current == null || !current.kind().isRandom()) return false;
        data.reforgeIndex = index;
        data.reforges++;
        return true;
    }

    /**
     * Replaces the random affix at {@code index} (the item's reforge slot, or any random affix when none is fixed)
     * with {@code roll}. The roll is validated against the content: same kind as the replaced affix, a positive
     * weight for this item, a tier available at the item level, a value inside the tier range (ascended scaling
     * and display rounding included) and an exclusivity group no other affix on the item uses. Returns false and
     * changes nothing when any check fails.
     */
    public boolean replaceAffix(int index, AffixRoll roll) {
        if (index < 0 || index >= data.affixes.size() || roll == null) return false;
        if (data.reforgeIndex >= 0 && data.reforgeIndex != index) return false;
        AffixDef current = affixes.apply(data.affixes.get(index).id);
        AffixDef next = affixes.apply(roll.affixId());
        if (current == null || next == null || next.kind() != current.kind() || !next.kind().isRandom()) return false;
        if (next.weightFor(def) <= 0) return false;
        var tier = next.tier(roll.tier());
        if (tier == null || tier.minItemLevel() > data.ilvl) return false;
        double scale = ItemBalance.ascendedScale(data.ilvl);
        double lo = Math.min(tier.min(), tier.max()) * scale, hi = Math.max(tier.min(), tier.max()) * scale;
        double eps = switch (next.stat().format()) { // rounding to display precision (ItemBalance.roundStat)
            case FLAT -> 0.5 + 1e-9;
            case DECIMAL -> 0.05 + 1e-9;
            case PERCENT -> 0.0005 + 1e-9;
        };
        if (roll.value() < lo - eps || roll.value() > hi + eps) return false;
        if (generator.groupsExcept(data, index).contains(next.group())) return false;
        data.affixes.set(index, ItemData.Affix.of(roll));
        return true;
    }

    ItemData data() {
        return data;
    }
}
