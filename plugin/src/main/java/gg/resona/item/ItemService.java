package gg.resona.item;

import gg.resona.ResonaPlugin;
import gg.resona.core.content.ContentRegistry;
import gg.resona.core.text.Messages;
import gg.resona.core.util.Keys;
import gg.resona.item.equip.AccessorySlot;
import gg.resona.item.equip.EquipmentManager;
import gg.resona.item.equip.TooltipRefresher;
import gg.resona.item.equip.UseCheck;
import gg.resona.item.drop.GroundDrops;
import gg.resona.item.loot.LootContext;
import gg.resona.item.loot.LootDrop;
import gg.resona.item.loot.LootOutcome;
import gg.resona.item.loot.LootRoller;
import gg.resona.item.loot.LootTable;
import gg.resona.item.model.AffixDef;
import gg.resona.item.model.BindRule;
import gg.resona.item.model.ItemCategory;
import gg.resona.item.model.ItemData;
import gg.resona.item.model.ItemDef;
import gg.resona.item.model.ItemSetDef;
import gg.resona.item.model.Rarity;
import gg.resona.item.render.ItemStacks;
import gg.resona.item.render.Look;
import gg.resona.item.render.LookSource;
import gg.resona.item.render.TooltipContext;
import gg.resona.item.render.Tooltips;
import gg.resona.item.roll.GearPicker;
import gg.resona.item.roll.ItemGenerator;
import gg.resona.item.roll.RarityRoller;
import gg.resona.profile.PlayerSession;
import gg.resona.stat.Stat;
import gg.resona.stat.StatAccumulator;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import java.util.random.RandomGenerator;
import java.util.zip.CRC32;

/**
 * Public API of the item module. Main thread only.
 *
 * <p>Custom stacks carry {@code resona:item_id}; gear additionally carries {@code resona:item_uid} (random UUID
 * per instance, anti-dupe) and {@code resona:item_data} (rolled {@link ItemData} as JSON). Names, lore and
 * components are always derived from data by {@link #render}, so content and language changes reach existing
 * items on the next refresh.
 */
public final class ItemService {

    /** Hash of the inputs a stack was last rendered with; skips redundant re-renders. */
    public static final NamespacedKey RENDER_SIG = Keys.of("item_rsig");

    private final ResonaPlugin plugin;
    private final ContentRegistry<ItemDef> items;
    private final ContentRegistry<AffixDef> affixes;
    private final ContentRegistry<ItemSetDef> sets;
    private final ContentRegistry<LootTable> tables;
    private final ItemDataCache cache = new ItemDataCache(4096);
    private final LootRoller loot;
    private final Tooltips tooltips;
    private final Set<String> warned = new HashSet<>();
    private volatile LookSource lookSource;
    private volatile ItemGenerator generator = new ItemGenerator(Map.of());
    private volatile List<ItemDef> randomBases = List.of();
    private volatile ItemDef bowAmmo;
    private long renderEpoch;
    private ItemOverflowHandler overflowHandler;
    private LootOwnershipHook ownershipHook;
    private EquipmentManager equipment;
    private GroundDrops drops;
    private TooltipRefresher refresher;

    ItemService(ResonaPlugin plugin, ContentRegistry<ItemDef> items, ContentRegistry<AffixDef> affixes,
                ContentRegistry<ItemSetDef> sets, ContentRegistry<LootTable> tables) {
        this.plugin = plugin;
        this.items = items;
        this.affixes = affixes;
        this.sets = sets;
        this.tables = tables;
        this.loot = new LootRoller(id -> tables.find(id).orElse(null));
        this.tooltips = new Tooltips(this::itemDef, this::affixDef, this::setDef);
    }

    void attach(EquipmentManager equipment, GroundDrops drops, TooltipRefresher refresher) {
        this.equipment = equipment;
        this.drops = drops;
        this.refresher = refresher;
    }

    /** Rebuilds derived indexes after a content (re)load. */
    void onContentLoaded() {
        generator = new ItemGenerator(Map.copyOf(affixes.asMap()));
        List<ItemDef> bases = new ArrayList<>();
        for (ItemDef d : items.all()) if (d.isGear() && d.randomDrop()) bases.add(d);
        randomBases = List.copyOf(bases);
        bowAmmo = items.all().stream().filter(d -> d.category() == ItemCategory.AMMO && d.hasTag("bow_ammo"))
                .min(java.util.Comparator.comparing(ItemDef::id)).orElse(null);
        cache.clear();
        warned.clear();
        renderEpoch = computeEpoch();
    }

    private long computeEpoch() {
        CRC32 crc = new CRC32();
        for (ItemDef d : items.all()) {
            crc.update(d.toString().getBytes(StandardCharsets.UTF_8));
            crc.update(gg.resona.item.render.ItemModels.usable(d.model()) ? 1 : 0); // re-render when the pack gains a model
            crc.update(gg.resona.item.render.ItemModels.isHeadModel(d.model()) ? 1 : 0); // or a 3D head model
        }
        for (AffixDef a : affixes.all()) crc.update(a.toString().getBytes(StandardCharsets.UTF_8));
        for (ItemSetDef s : sets.all()) crc.update(s.toString().getBytes(StandardCharsets.UTF_8));
        try (var in = plugin.getResource("lang/ko_kr/item.yml")) {
            if (in != null) {
                YamlConfiguration y = YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
                for (String k : y.getKeys(true)) {
                    if (!y.isConfigurationSection(k)) crc.update(Messages.raw(k).getBytes(StandardCharsets.UTF_8));
                }
                for (Stat s : Stat.VALUES) crc.update(Messages.raw(s.langKey()).getBytes(StandardCharsets.UTF_8));
            }
        } catch (java.io.IOException ignored) {
        }
        return crc.getValue();
    }

    // ------------------------------------------------------------------ content access

    public Optional<ItemDef> def(String id) {
        return items.find(id);
    }

    public Collection<ItemDef> defs() {
        return items.all();
    }

    public Optional<AffixDef> affix(String id) {
        return affixes.find(id);
    }

    public Optional<ItemSetDef> set(String id) {
        return sets.find(id);
    }

    public boolean hasLootTable(String id) {
        return tables.contains(id);
    }

    public Collection<String> lootTableIds() {
        return tables.asMap().keySet();
    }

    /** The never-consumed ammunition custom bows draw (first {@code ammo} item tagged {@code bow_ammo}). */
    public Optional<ItemDef> bowAmmo() {
        return Optional.ofNullable(bowAmmo);
    }

    ItemDef itemDef(String id) {
        return items.find(id).orElse(null);
    }

    AffixDef affixDef(String id) {
        return affixes.find(id).orElse(null);
    }

    ItemSetDef setDef(String id) {
        return sets.find(id).orElse(null);
    }

    // ------------------------------------------------------------------ creation

    /**
     * Creates a stack of a definition. Stackables get {@code amount} (clamped to the stack size); gear is
     * generated at its minimum item level with a rolled rarity (amount ignored).
     *
     * @throws IllegalArgumentException for an unknown id
     */
    public ItemStack create(String defId, int amount) {
        ItemDef def = items.get(defId);
        if (def.isGear()) return generate(def, def.itemLevelMin(), null, 0, 0, ThreadLocalRandom.current());
        ItemStack s = ItemStacks.base(def, amount);
        s.editPersistentDataContainer(pdc -> pdc.set(Keys.ITEM_ID, PersistentDataType.STRING, def.id()));
        renderStack(s, def, null, null, TooltipContext.GENERIC);
        return s;
    }

    /**
     * Generates a gear instance. Non-gear definitions return {@link #create(String, int)} with amount 1.
     *
     * @param rarity explicit rarity or null to roll (a fixed definition rarity always wins)
     */
    public ItemStack generate(String defId, int itemLevel, Rarity rarity, RandomGenerator rng) {
        ItemDef def = items.get(defId);
        if (!def.isGear()) return create(defId, 1);
        return generate(def, itemLevel, rarity, 0, 0, rng);
    }

    private ItemStack generate(ItemDef def, int itemLevel, Rarity rarity, double bias, double itemFind, RandomGenerator rng) {
        ItemData data = generator.generate(def, itemLevel, rarity, bias, itemFind, rng, System.currentTimeMillis());
        return build(def, data);
    }

    /** Random gear for the item level; {@code classFilter} restricts bases to a class (null = any). */
    public Optional<ItemStack> generateRandomGear(int itemLevel, double rarityBias, String classFilter, RandomGenerator rng) {
        return generateRandomGear(itemLevel, rarityBias, 0, null, classFilter, null, null, rng);
    }

    /** Random gear of an exact rarity (a fixed base rarity still wins). */
    public Optional<ItemStack> generateRandomGear(int itemLevel, Rarity rarity, String classFilter, RandomGenerator rng) {
        int ilvl = Math.clamp(itemLevel, 1, ItemDef.MAX_ITEM_LEVEL);
        ItemDef base = GearPicker.pick(randomBases, ilvl, new GearPicker.Filter(classFilter, null, null), rng);
        if (base == null) return Optional.empty();
        return Optional.of(generate(base, ilvl, rarity, 0, 0, rng));
    }

    /** Full form used by loot: minimum rarity and category/slot filters are optional (null). */
    public Optional<ItemStack> generateRandomGear(int itemLevel, double rarityBias, double itemFind, Rarity minRarity,
                                                  String classFilter, ItemCategory category,
                                                  gg.resona.item.model.EquipSlot slot, RandomGenerator rng) {
        int ilvl = Math.clamp(itemLevel, 1, ItemDef.MAX_ITEM_LEVEL);
        ItemDef base = GearPicker.pick(randomBases, ilvl, new GearPicker.Filter(classFilter, category, slot), rng);
        if (base == null && classFilter != null) {
            base = GearPicker.pick(randomBases, ilvl, new GearPicker.Filter(null, category, slot), rng);
        }
        if (base == null) return Optional.empty();
        Rarity rarity = null;
        if (base.rarity() == null) {
            Rarity min = base.minRarity();
            if (minRarity != null && (min == null || minRarity.atLeast(min))) min = minRarity;
            rarity = RarityRoller.roll(rarityBias, itemFind, min, null, ilvl, rng);
        }
        return Optional.of(generate(base, ilvl, rarity, rarityBias, itemFind, rng));
    }

    private ItemStack build(ItemDef def, ItemData data) {
        ItemStack s = ItemStacks.base(def, 1);
        String json = data.toJson();
        String uid = UUID.randomUUID().toString();
        s.editPersistentDataContainer(pdc -> {
            pdc.set(Keys.ITEM_ID, PersistentDataType.STRING, def.id());
            pdc.set(Keys.ITEM_UID, PersistentDataType.STRING, uid);
            pdc.set(Keys.ITEM_DATA, PersistentDataType.STRING, json);
        });
        renderStack(s, def, data, json, TooltipContext.GENERIC);
        return s;
    }

    // ------------------------------------------------------------------ reading

    public boolean isCustom(ItemStack stack) {
        return stack != null && !stack.isEmpty() && stack.getPersistentDataContainer().has(Keys.ITEM_ID, PersistentDataType.STRING);
    }

    public Optional<String> defId(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return Optional.empty();
        return Optional.ofNullable(stack.getPersistentDataContainer().get(Keys.ITEM_ID, PersistentDataType.STRING));
    }

    /** Unique instance id of a gear stack. */
    public Optional<String> uid(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return Optional.empty();
        return Optional.ofNullable(stack.getPersistentDataContainer().get(Keys.ITEM_UID, PersistentDataType.STRING));
    }

    public Optional<RpgItemView> read(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return Optional.empty();
        var pdc = stack.getPersistentDataContainer();
        String id = pdc.get(Keys.ITEM_ID, PersistentDataType.STRING);
        if (id == null) return Optional.empty();
        ItemDef def = items.find(id).orElse(null);
        if (def == null) {
            warnOnce("unknown:" + id, "Item stack references unknown item definition '" + id + "'");
            return Optional.empty();
        }
        if (!def.isGear()) return Optional.of(new RpgItemView(def, null, null, stack.getAmount()));
        String json = pdc.get(Keys.ITEM_DATA, PersistentDataType.STRING);
        ItemData data = cache.get(json);
        String uid = pdc.get(Keys.ITEM_UID, PersistentDataType.STRING);
        if (data == null || !id.equals(data.def)) {
            warnOnce("corrupt:" + uid, "Gear stack " + id + " (uid " + uid + ") has unreadable data");
            return Optional.empty();
        }
        return Optional.of(new RpgItemView(def, data, uid, stack.getAmount()));
    }

    private void warnOnce(String key, String msg) {
        if (warned.add(key)) plugin.getLogger().warning(msg);
    }

    // ------------------------------------------------------------------ editing / rendering

    /** Edits gear data in place and re-renders generically. Returns false for non-gear or unreadable stacks. */
    public boolean edit(ItemStack stack, Consumer<MutableRpgItem> editor) {
        return edit(stack, null, editor);
    }

    /** Edits gear data in place and re-renders for {@code holder} (null = generic). */
    public boolean edit(ItemStack stack, Player holder, Consumer<MutableRpgItem> editor) {
        if (stack == null || stack.isEmpty()) return false;
        var view = stack.getPersistentDataContainer();
        String id = view.get(Keys.ITEM_ID, PersistentDataType.STRING);
        ItemDef def = id == null ? null : items.find(id).orElse(null);
        if (def == null || !def.isGear()) return false;
        ItemData data = ItemData.fromJson(view.get(Keys.ITEM_DATA, PersistentDataType.STRING));
        if (data == null) return false;
        editor.accept(new MutableRpgItem(def, data, generator, this::affixDef, this::itemDef));
        String json = data.toJson();
        stack.editPersistentDataContainer(pdc -> pdc.set(Keys.ITEM_DATA, PersistentDataType.STRING, json));
        renderStack(stack, def, data, json, holder == null ? TooltipContext.GENERIC : context(holder));
        return true;
    }

    /** Rebuilds name, lore and components from data (generic context). */
    public void render(ItemStack stack) {
        render(stack, TooltipContext.GENERIC, true);
    }

    /** Rebuilds name, lore and components for a holder (requirements, bind state and set pieces). */
    public void render(ItemStack stack, Player holder) {
        render(stack, holder == null ? TooltipContext.GENERIC : context(holder), true);
    }

    /**
     * Re-renders if the stack's render signature differs from the one for {@code ctx}.
     * Returns true if the stack changed.
     */
    public boolean render(ItemStack stack, TooltipContext ctx, boolean force) {
        if (stack == null || stack.isEmpty()) return false;
        var pdc = stack.getPersistentDataContainer();
        String id = pdc.get(Keys.ITEM_ID, PersistentDataType.STRING);
        if (id == null) return false;
        ItemDef def = items.find(id).orElse(null);
        if (def == null) return false;
        String json = null;
        ItemData data = null;
        if (def.isGear()) {
            json = pdc.get(Keys.ITEM_DATA, PersistentDataType.STRING);
            data = cache.get(json);
            if (data == null) return false;
        }
        TooltipContext effective = def.isGear() ? ctx : TooltipContext.GENERIC;
        if (!force) {
            Integer sig = pdc.get(RENDER_SIG, PersistentDataType.INTEGER);
            if (sig != null && sig == signature(def, data, json, effective, lookOf(pdc, data, effective))) return false;
        }
        renderStack(stack, def, data, json, effective);
        return true;
    }

    private void renderStack(ItemStack s, ItemDef def, ItemData data, String json, TooltipContext ctx) {
        Tooltips.Rendered r = tooltips.render(def, data, ctx);
        Rarity rarity = data != null ? data.rarityEnum() : (def.rarity() == null ? Rarity.COMMON : def.rarity());
        Look look = lookOf(s.getPersistentDataContainer(), data, ctx);
        List<net.kyori.adventure.text.Component> lore = r.lore();
        if (look != null && look.note() != null) {
            lore = new ArrayList<>(lore);
            lore.add(net.kyori.adventure.text.Component.empty());
            lore.add(look.note());
        }
        ItemStacks.apply(s, def, rarity, data == null ? 0 : data.enhance, r.name(), lore, ctx.classId());
        if (data != null) ItemStacks.applyLook(s, def, look);
        int sig = signature(def, data, json, ctx, look);
        s.editPersistentDataContainer(pdc -> pdc.set(RENDER_SIG, PersistentDataType.INTEGER, sig));
    }

    private static Look lookOf(io.papermc.paper.persistence.PersistentDataContainerView pdc, ItemData data, TooltipContext ctx) {
        if (data == null || ctx.looks().isEmpty()) return null;
        return ctx.look(pdc.get(Keys.ITEM_UID, PersistentDataType.STRING));
    }

    private int signature(ItemDef def, ItemData data, String json, TooltipContext ctx, Look look) {
        int h = Long.hashCode(renderEpoch);
        if (data == null) return h;
        h = 31 * h + json.hashCode();
        if (!ctx.known()) return 31 * h + 7;
        // cosmetic look of this very stack (wardrobe): part of the signature so taking it off re-renders the real look
        if (look != null) h = 31 * h + look.signature() + 1;
        if (def.slot() != null && def.slot().isArmor()) {
            // class variants of the model / equipment asset (pack lookups; unchanged for most items)
            h = 31 * h + java.util.Objects.hash(ItemStacks.model(def, ctx.classId()),
                    ItemStacks.equipmentAsset(def, ctx.classId()));
        }
        h = 31 * h + (ctx.level() >= def.requiredLevel(data.ilvl) ? 1 : 2);
        h = 31 * h + (def.allowsClass(ctx.classId()) ? 1 : 2);
        h = 31 * h + (Tooltips.boundToOther(data, ctx.account()) ? 1 : 2);
        if (def.setId() != null) {
            ItemSetDef set = sets.find(def.setId()).orElse(null);
            h = 31 * h + ctx.pieces(def.setId());
            if (set != null) for (String p : set.pieces()) h = 31 * h + (ctx.equippedDefs().contains(p) ? 1 : 0);
        }
        return h;
    }

    private volatile java.util.function.Function<Player, String> potionBan = p -> null;

    /** Where potions are refused (a duel): message key for the player, null = allowed. */
    public void setPotionBan(java.util.function.Function<Player, String> rule) {
        potionBan = rule == null ? p -> null : rule;
    }

    public @org.jetbrains.annotations.Nullable String potionBan(Player p) {
        return potionBan.apply(p);
    }

    /** Registers the cosmetic look provider (wardrobe). Null removes it. */
    public void setLookSource(LookSource source) {
        this.lookSource = source;
    }

    /** Cosmetic looks of a character's equipped views by item uid (empty without a provider). */
    public Map<String, Look> looks(PlayerSession s, List<RpgItemView> equipped) {
        LookSource src = lookSource;
        if (src == null || equipped.isEmpty()) return Map.of();
        try {
            Map<String, Look> m = src.looks(s, equipped);
            return m == null || m.isEmpty() ? Map.of() : Map.copyOf(m);
        } catch (RuntimeException ex) {
            warnOnce("looks", "Look provider failed: " + ex);
            return Map.of();
        }
    }

    /** Tooltip context of a player (generic if they have no active character). */
    public TooltipContext context(Player player) {
        PlayerSession s = plugin.sessions().active(player);
        return s == null ? TooltipContext.GENERIC : equipment.tooltipContext(s);
    }

    /** Queues a re-render of every custom item in the player's inventory for their context. */
    public void refreshTooltips(Player player) {
        refresher.queue(player);
    }

    /** Binds a gear stack to the account if its effective rule matches {@code trigger}. Returns true if bound now. */
    public boolean bindIfNeeded(ItemStack stack, UUID account, BindRule trigger, Player holder) {
        Optional<RpgItemView> v = read(stack);
        if (v.isEmpty() || !v.get().isGear() || v.get().isBound()) return false;
        BindRule rule = v.get().bindRule();
        if (rule == BindRule.NONE) return false;
        if (rule == BindRule.ON_EQUIP && trigger == BindRule.ON_PICKUP) return false;
        return edit(stack, holder, m -> m.bind(account));
    }

    // ------------------------------------------------------------------ stats

    /** Adds the stats of one gear item (base, affixes, gems) to an accumulator. */
    public void contributeStats(RpgItemView view, StatAccumulator acc) {
        if (view.data() == null) return;
        ItemStatCalculator.addItem(view.def(), view.data(), this::affixDef, this::itemDef, acc);
    }

    public void contributeSetBonuses(Map<String, Integer> pieceCounts, StatAccumulator acc) {
        ItemStatCalculator.addSetBonuses(pieceCounts, this::setDef, acc);
    }

    // ------------------------------------------------------------------ inventory

    /**
     * Adds items to a player's inventory (rendered for them). Overflow goes to the registered
     * {@link ItemOverflowHandler} (mail) or, failing that, is dropped at their feet owned by them.
     */
    public void give(Player player, ItemStack... stacks) {
        List<ItemStack> overflow = new ArrayList<>();
        TooltipContext ctx = context(player);
        for (ItemStack s : stacks) {
            if (s == null || s.isEmpty()) continue;
            ItemStack copy = s.clone();
            render(copy, ctx, false);
            overflow.addAll(player.getInventory().addItem(copy).values());
        }
        refresher.queue(player);  // applies bind-on-pickup and the holder's tooltip context
        if (overflow.isEmpty()) return;
        if (overflowHandler != null) {
            try {
                if (overflowHandler.deliver(player, List.copyOf(overflow))) {
                    Messages.send(player, "item.msg.overflow_mailed", gg.resona.core.text.Text.ph("count", overflow.size()));
                    return;
                }
            } catch (RuntimeException e) {
                plugin.getLogger().log(java.util.logging.Level.SEVERE, "Item overflow handler failed", e);
            }
        }
        for (ItemStack s : overflow) drops.dropOverflow(player, s);
        Messages.send(player, "item.msg.overflow_dropped", gg.resona.core.text.Text.ph("count", overflow.size()));
    }

    public void openEquipment(Player player) {
        equipment.open(player);
    }

    /** Opens the equipment window with a back button (null = close button) at slot 45. */
    public void openEquipment(Player player, Runnable back) {
        equipment.open(player, back);
    }

    /** Active equipped gear (weapon only if usable, armor, accessories) of a player. */
    public List<RpgItemView> equipped(Player player) {
        PlayerSession s = plugin.sessions().active(player);
        return s == null ? List.of() : equipment.equippedViews(s);
    }

    /** Copy of the item in an accessory slot. */
    public Optional<ItemStack> accessory(Player player, AccessorySlot slot) {
        PlayerSession s = plugin.sessions().active(player);
        return s == null ? Optional.empty() : Optional.ofNullable(equipment.accessory(s, slot));
    }

    public int setPieces(Player player, String setId) {
        PlayerSession s = plugin.sessions().active(player);
        return s == null ? 0 : equipment.setCounts(equipment.equippedViews(s)).getOrDefault(setId, 0);
    }

    /** Whether the player can equip/benefit from the item right now. */
    public UseCheck canUse(Player player, RpgItemView view) {
        PlayerSession s = plugin.sessions().active(player);
        return equipment.check(s, view);
    }

    /** Bound, locked and quest items cannot be traded, mailed to others or listed on the market. */
    public boolean isTradeable(ItemStack stack) {
        Optional<RpgItemView> v = read(stack);
        if (v.isEmpty()) return !isCustom(stack);
        return !v.get().isBound() && !v.get().isLocked() && v.get().def().category() != ItemCategory.QUEST;
    }

    /** Whether a vendor may buy the stack: it has a sell value and is not player-locked. */
    public boolean isSellable(ItemStack stack) {
        Optional<RpgItemView> v = read(stack);
        return v.isPresent() && !v.get().isLocked() && v.get().sellValue() > 0;
    }

    /** Player lock of a gear stack (locked items cannot be salvaged, sold, dropped or traded). */
    public boolean isLocked(ItemStack stack) {
        return read(stack).map(RpgItemView::isLocked).orElse(false);
    }

    /** Sets the player lock of a gear stack in place. Returns false for non-gear or unreadable stacks. */
    public boolean setLocked(ItemStack stack, Player holder, boolean locked) {
        return edit(stack, holder, m -> m.locked(locked));
    }

    /**
     * Notifies the item module that a player's inventory changed outside of a vanilla inventory event (forge
     * edits, scripted rewards): re-evaluates the held weapon for stats/binding and re-renders tooltips.
     */
    public void inventoryChanged(Player player) {
        equipment.handChanged(player);
        refresher.queue(player);
    }

    /**
     * Rolls a reforge candidate for the random affix at {@code index} without changing the stack: a different
     * affix of the same kind from the item-level pool whose exclusivity group is free on the item. Empty when
     * the stack is not gear, the index is not a random affix, another slot is already fixed as the reforge slot
     * or no alternative exists.
     */
    public Optional<gg.resona.item.model.AffixRoll> reforgeCandidate(ItemStack stack, int index, RandomGenerator rng) {
        Optional<RpgItemView> v = read(stack);
        if (v.isEmpty() || v.get().data() == null) return Optional.empty();
        return Optional.ofNullable(gg.resona.item.forge.ReforgeRules.candidate(v.get().def(), v.get().data(), generator,
                this::affixDef, index, rng));
    }

    /** A random-affix tooltip line (forge menus); null when the affix is unknown. */
    public net.kyori.adventure.text.Component affixLine(gg.resona.item.model.AffixRoll roll, boolean reforged) {
        return tooltips.affixLine(roll, reforged);
    }

    /** Unit sell price (0 = cannot be sold to vendors). */
    public long sellValue(ItemStack stack) {
        return read(stack).map(RpgItemView::sellValue).orElse(0L);
    }

    // ------------------------------------------------------------------ loot

    public List<LootDrop> roll(String tableId, LootContext ctx) {
        List<LootDrop> out = new ArrayList<>();
        for (LootOutcome o : loot.roll(tableId, ctx)) materialize(o, ctx, out);
        return out;
    }

    /** Loot context for a player: their item find stat and class. */
    public LootContext lootContext(Player looter, int level) {
        PlayerSession s = plugin.sessions().active(looter);
        double find = s == null ? 0 : s.stat(Stat.ITEM_FIND);
        return new LootContext(level, find, s == null ? null : s.classId(), ThreadLocalRandom.current());
    }

    /** Rolls a table for a looter and spawns the result at {@code where} owned by them. */
    public List<LootDrop> rollAndDrop(String tableId, Player looter, Location where, int level) {
        List<LootDrop> result = roll(tableId, lootContext(looter, level));
        dropLoot(looter, where, result);
        return result;
    }

    /** Spawns rolled loot as owned ground drops (items and currency piles). */
    public void dropLoot(Player looter, Location where, List<LootDrop> result) {
        drops.spawnLoot(looter, where, result);
    }

    private void materialize(LootOutcome o, LootContext ctx, List<LootDrop> out) {
        switch (o) {
            case LootOutcome.ItemOutcome io -> {
                ItemDef def = items.find(io.itemId()).orElse(null);
                if (def == null) return;
                if (def.isGear()) {
                    for (int i = 0; i < io.amount(); i++) {
                        out.add(new LootDrop.ItemDrop(generate(def, io.itemLevel(), io.rarity(), 0, ctx.itemFind(), ctx.rng())));
                    }
                } else {
                    int left = io.amount();
                    while (left > 0) {
                        int n = Math.min(left, def.stackSize());
                        out.add(new LootDrop.ItemDrop(create(def.id(), n)));
                        left -= n;
                    }
                }
            }
            case LootOutcome.GearOutcome g -> generateRandomGear(g.itemLevel(), g.rarityBias(), ctx.itemFind(), g.minRarity(),
                    g.classFilter(), g.category(), g.slot(), ctx.rng()).ifPresent(s -> out.add(new LootDrop.ItemDrop(s)));
            case LootOutcome.CurrencyOutcome c -> out.add(new LootDrop.CurrencyDrop(c.currency(), c.amount()));
        }
    }

    /** Raw roll results without materializing (statistics / admin simulation). */
    public List<LootOutcome> rollOutcomes(String tableId, LootContext ctx) {
        return loot.roll(tableId, ctx);
    }

    // ------------------------------------------------------------------ hooks

    public void setOverflowHandler(ItemOverflowHandler handler) {
        this.overflowHandler = handler;
    }

    public void setLootOwnershipHook(LootOwnershipHook hook) {
        this.ownershipHook = hook;
    }

    public LootOwnershipHook lootOwnershipHook() {
        return ownershipHook;
    }

    /** Debug dump of a stack's stored data (admin inspect). */
    public Map<String, String> debugData(ItemStack stack) {
        Map<String, String> m = new HashMap<>();
        if (stack == null || stack.isEmpty()) return m;
        var pdc = stack.getPersistentDataContainer();
        for (NamespacedKey k : new NamespacedKey[]{Keys.ITEM_ID, Keys.ITEM_UID, Keys.ITEM_DATA}) {
            String v = pdc.get(k, PersistentDataType.STRING);
            if (v != null) m.put(k.getKey(), v);
        }
        Integer sig = pdc.get(RENDER_SIG, PersistentDataType.INTEGER);
        if (sig != null) m.put(RENDER_SIG.getKey(), Integer.toHexString(sig));
        return m;
    }

    ResonaPlugin plugin() {
        return plugin;
    }
}
