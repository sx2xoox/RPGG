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

    ItemData data() {
        return data;
    }
}
