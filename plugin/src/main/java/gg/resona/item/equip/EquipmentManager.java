package gg.resona.item.equip;

import com.destroystokyo.paper.event.player.PlayerArmorChangeEvent;
import gg.resona.ResonaPlugin;
import gg.resona.core.event.CharacterLoadEvent;
import gg.resona.core.event.LevelUpEvent;
import gg.resona.core.text.Messages;
import gg.resona.core.util.Keys;
import gg.resona.item.HeldWeapon;
import gg.resona.item.ItemService;
import gg.resona.item.RpgItemView;
import gg.resona.item.drop.GroundDrops;
import gg.resona.item.model.BindRule;
import gg.resona.item.model.EquipSlot;
import gg.resona.item.model.ItemCategory;
import gg.resona.item.model.ItemDef;
import gg.resona.item.render.TooltipContext;
import gg.resona.profile.DataKey;
import gg.resona.profile.PlayerSession;
import gg.resona.stat.StatAccumulator;
import gg.resona.stat.StatProvider;
import net.kyori.adventure.sound.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;

/**
 * Equipment: vanilla armor slots (equippable component), the held weapon and the accessory slots stored in
 * character data. Provides the item {@link StatProvider}, requirement enforcement, bind-on-equip and the
 * tooltip context. Main thread only.
 */
public final class EquipmentManager implements StatProvider, Listener {

    public static final DataKey<EquipmentData> DATA = DataKey.character("item.equipment", EquipmentData.class, EquipmentData::new);
    private static final PlayerSession.Attachment<State> STATE = new PlayerSession.Attachment<>("item.equipment.state", State.class);
    private static final EquipSlot[] ARMOR = {EquipSlot.HELMET, EquipSlot.CHEST, EquipSlot.LEGS, EquipSlot.BOOTS};
    private static final long MESSAGE_THROTTLE_MS = 1500;

    static final class State {
        final ItemStack[] accessories = new ItemStack[AccessorySlot.VALUES.length];
        final boolean[] corrupt = new boolean[AccessorySlot.VALUES.length];
        boolean loaded;
        String mainHandKey = "";
    }

    private record ArmorTask(UUID player, EquipmentSlot slot, String uid, UseCheck reason) {
    }

    private final ResonaPlugin plugin;
    private final ItemService items;
    private final GroundDrops drops;
    private TooltipRefresher refresher;
    private final Set<UUID> pendingHand = new LinkedHashSet<>();
    private final List<ArmorTask> pendingArmor = new ArrayList<>();
    private final Map<UUID, Long> lastMessage = new HashMap<>();

    public EquipmentManager(ResonaPlugin plugin, ItemService items, GroundDrops drops) {
        this.plugin = plugin;
        this.items = items;
        this.drops = drops;
    }

    public void setRefresher(TooltipRefresher refresher) {
        this.refresher = refresher;
    }

    // ------------------------------------------------------------------ accessory storage

    private State state(PlayerSession s) {
        State st = s.attachment(STATE, State::new);
        if (!st.loaded) {
            st.loaded = true;
            EquipmentData d = s.character().peek(DATA);
            for (AccessorySlot slot : AccessorySlot.VALUES) {
                EquipmentData.Stored stored = d.slots.get(slot.key());
                if (stored == null || stored.item == null) continue;
                try {
                    st.accessories[slot.ordinal()] = ItemStack.deserializeBytes(Base64.getDecoder().decode(stored.item));
                } catch (RuntimeException ex) {
                    st.corrupt[slot.ordinal()] = true;
                    plugin.getLogger().log(Level.SEVERE, "Accessory " + slot.key() + " of character " + s.character().id()
                            + " could not be restored; slot locked and data kept for recovery", ex);
                }
            }
        }
        return st;
    }

    /** Copy of the item in an accessory slot, or null. */
    public ItemStack accessory(PlayerSession s, AccessorySlot slot) {
        ItemStack it = state(s).accessories[slot.ordinal()];
        return it == null ? null : it.clone();
    }

    public boolean isCorrupt(PlayerSession s, AccessorySlot slot) {
        return state(s).corrupt[slot.ordinal()];
    }

    private void setAccessory(PlayerSession s, AccessorySlot slot, ItemStack item) {
        State st = state(s);
        EquipmentData d = s.character().get(DATA);
        if (item == null || item.isEmpty()) {
            d.slots.remove(slot.key());
            st.accessories[slot.ordinal()] = null;
            return;
        }
        EquipmentData.Stored stored = new EquipmentData.Stored();
        stored.item = Base64.getEncoder().encodeToString(item.serializeAsBytes());
        stored.uid = items.uid(item).orElse(null);
        stored.def = items.defId(item).orElse(null);
        d.slots.put(slot.key(), stored);
        st.accessories[slot.ordinal()] = item.clone();
    }

    /** UIDs stored in accessory slots, for the anti-dupe scan (no deserialization). */
    public Map<AccessorySlot, String> accessoryUids(PlayerSession s) {
        Map<AccessorySlot, String> out = new HashMap<>();
        EquipmentData d = s.character().peek(DATA);
        for (AccessorySlot slot : AccessorySlot.VALUES) {
            EquipmentData.Stored st = d.slots.get(slot.key());
            if (st != null && st.uid != null) out.put(slot, st.uid);
        }
        return out;
    }

    /** Removes a duplicated accessory (anti-dupe confiscation). */
    public void confiscateAccessory(PlayerSession s, AccessorySlot slot) {
        setAccessory(s, slot, null);
        plugin.stats().markDirty(s);
    }

    // ------------------------------------------------------------------ equipped / checks

    public UseCheck check(PlayerSession s, RpgItemView v) {
        if (s == null || !s.hasCharacter()) return UseCheck.NO_CHARACTER;
        if (v == null || !v.isGear()) return UseCheck.NOT_GEAR;
        Optional<UUID> bound = v.boundTo();
        if (bound.isPresent() && !bound.get().equals(s.account().uuid())) return UseCheck.BOUND_OTHER;
        if (!v.def().allowsClass(s.classId())) return UseCheck.CLASS;
        if (s.level() < v.requiredLevel()) return UseCheck.LEVEL;
        return UseCheck.OK;
    }

    /**
     * Active gear: usable held weapon, armor in matching slots, usable accessories. The held weapon
     * is read through {@link HeldWeapon}: in stance the selection parks on an empty slot while the
     * weapon stays in its own slot, and its stats must not drop for the stance.
     */
    public List<RpgItemView> equippedViews(PlayerSession s) {
        List<RpgItemView> out = new ArrayList<>(9);
        PlayerInventory inv = s.player().getInventory();
        items.read(HeldWeapon.stack(s)).ifPresent(v -> {
            if (v.def().category() == ItemCategory.WEAPON && check(s, v).ok()) out.add(v);
        });
        for (EquipSlot slot : ARMOR) {
            items.read(armorItem(inv, slot)).ifPresent(v -> {
                if (v.def().slot() == slot && check(s, v).ok()) out.add(v);
            });
        }
        State st = state(s);
        for (AccessorySlot slot : AccessorySlot.VALUES) {
            ItemStack it = st.accessories[slot.ordinal()];
            if (it == null) continue;
            items.read(it).ifPresent(v -> {
                if (v.def().slot() == slot.slot() && check(s, v).ok()) out.add(v);
            });
        }
        return out;
    }

    /** Distinct equipped pieces per set id. */
    public Map<String, Integer> setCounts(List<RpgItemView> views) {
        Map<String, Set<String>> distinct = new HashMap<>();
        for (RpgItemView v : views) {
            if (v.def().setId() != null) distinct.computeIfAbsent(v.def().setId(), k -> new HashSet<>()).add(v.defId());
        }
        Map<String, Integer> out = new HashMap<>();
        distinct.forEach((k, v) -> out.put(k, v.size()));
        return out;
    }

    public TooltipContext tooltipContext(PlayerSession s) {
        List<RpgItemView> views = equippedViews(s);
        Set<String> defs = new HashSet<>();
        for (RpgItemView v : views) defs.add(v.defId());
        return new TooltipContext(true, s.level(), s.classId(), s.account().uuid(), Map.copyOf(setCounts(views)), Set.copyOf(defs),
                items.looks(s, views));
    }

    @Override
    public void contribute(PlayerSession s, StatAccumulator acc) {
        List<RpgItemView> views = equippedViews(s);
        for (RpgItemView v : views) items.contributeStats(v, acc);
        items.contributeSetBonuses(setCounts(views), acc);
    }

    static ItemStack armorItem(PlayerInventory inv, EquipSlot slot) {
        return switch (slot) {
            case HELMET -> inv.getHelmet();
            case CHEST -> inv.getChestplate();
            case LEGS -> inv.getLeggings();
            case BOOTS -> inv.getBoots();
            default -> null;
        };
    }

    // ------------------------------------------------------------------ equip / unequip (menu)

    PlayerSession session(Player player) {
        return plugin.sessions().active(player);
    }

    public void open(Player player) {
        open(player, null);
    }

    /** Opens the equipment window; {@code back} (null = close) runs from its slot-45 button. */
    public void open(Player player, Runnable back) {
        PlayerSession s = plugin.sessions().active(player);
        if (s == null) {
            Messages.send(player, "item.msg.deny_no_character");
            return;
        }
        new EquipmentMenu(player, this, items, back).open();
    }

    /**
     * Equips the accessory in player inventory slot {@code invSlot}. {@code snapshot} is the stack the player
     * clicked; the action is refused if the slot changed since. {@code secondRing} targets ring slot 2.
     */
    boolean equipFromInventory(Player p, int invSlot, ItemStack snapshot, boolean secondRing) {
        PlayerSession s = plugin.sessions().active(p);
        if (s == null || invSlot < 0 || invSlot >= p.getInventory().getStorageContents().length) return false;
        ItemStack current = p.getInventory().getItem(invSlot);
        if (current == null || current.isEmpty() || !sameInstance(current, snapshot)) return false;
        Optional<RpgItemView> ov = items.read(current);
        if (ov.isEmpty()) return false;
        RpgItemView v = ov.get();
        EquipSlot slot = v.def().slot();
        if (slot == null || !slot.isAccessory()) {
            if (slot != null && slot.isArmor()) message(p, "item.msg.armor_in_inventory");
            return false;
        }
        UseCheck c = check(s, v);
        if (!c.ok()) {
            deny(p, c, v);
            return false;
        }
        State st = state(s);
        AccessorySlot target = switch (slot) {
            case RING -> {
                if (secondRing) yield AccessorySlot.RING_2;
                if (st.accessories[AccessorySlot.RING_1.ordinal()] == null) yield AccessorySlot.RING_1;
                if (st.accessories[AccessorySlot.RING_2.ordinal()] == null) yield AccessorySlot.RING_2;
                yield AccessorySlot.RING_1;
            }
            case AMULET -> AccessorySlot.AMULET;
            default -> AccessorySlot.RELIC;
        };
        if (st.corrupt[target.ordinal()]) {
            message(p, "item.msg.slot_corrupt");
            return false;
        }
        ItemStack previous = st.accessories[target.ordinal()];
        ItemStack toStore = current.clone();
        toStore.setAmount(1);
        boolean bound = items.bindIfNeeded(toStore, s.account().uuid(), BindRule.ON_EQUIP, p);
        p.getInventory().setItem(invSlot, previous == null ? null : previous.clone());
        setAccessory(s, target, toStore);
        afterChange(s, p);
        p.playSound(Sound.sound(org.bukkit.Sound.ITEM_ARMOR_EQUIP_CHAIN, Sound.Source.PLAYER, 0.7f, 1.3f));
        if (bound) Messages.send(p, "item.msg.bound", gg.resona.core.text.Text.ph("name", items.read(toStore).map(r -> r.def().name()).orElse("")));
        return true;
    }

    boolean unequip(Player p, AccessorySlot slot) {
        PlayerSession s = plugin.sessions().active(p);
        if (s == null) return false;
        State st = state(s);
        ItemStack it = st.accessories[slot.ordinal()];
        if (it == null) return false;
        int free = p.getInventory().firstEmpty();
        if (free < 0) {
            message(p, "item.msg.inventory_full");
            return false;
        }
        setAccessory(s, slot, null);
        ItemStack give = it.clone();
        items.render(give, p);
        p.getInventory().setItem(free, give);
        afterChange(s, p);
        p.playSound(Sound.sound(org.bukkit.Sound.ITEM_ARMOR_EQUIP_GENERIC, Sound.Source.PLAYER, 0.6f, 0.9f));
        return true;
    }

    private void afterChange(PlayerSession s, Player p) {
        plugin.stats().markDirty(s);
        refresher.queue(p);
    }

    private boolean sameInstance(ItemStack a, ItemStack b) {
        if (b == null) return false;
        Optional<String> ua = items.uid(a), ub = items.uid(b);
        if (ua.isPresent() || ub.isPresent()) return ua.equals(ub);
        return a.isSimilar(b);
    }

    void deny(Player p, UseCheck c, RpgItemView v) {
        message(p, c.messageKey(), gg.resona.core.text.Text.ph("level", v.requiredLevel()));
    }

    private void message(Player p, String key, net.kyori.adventure.text.minimessage.tag.resolver.TagResolver... r) {
        long now = System.currentTimeMillis();
        Long last = lastMessage.get(p.getUniqueId());
        if (last != null && now - last < MESSAGE_THROTTLE_MS) return;
        lastMessage.put(p.getUniqueId(), now);
        Messages.send(p, key, r);
        p.playSound(Sound.sound(org.bukkit.Sound.ENTITY_VILLAGER_NO, Sound.Source.PLAYER, 0.5f, 1.2f));
    }

    // ------------------------------------------------------------------ change tracking

    /** Called every tick by the module. */
    public void tick() {
        if (!pendingHand.isEmpty()) {
            UUID[] batch = pendingHand.toArray(new UUID[0]);
            pendingHand.clear();
            for (UUID id : batch) {
                Player p = plugin.getServer().getPlayer(id);
                if (p != null) processHand(p);
            }
        }
        if (!pendingArmor.isEmpty()) {
            List<ArmorTask> batch = new ArrayList<>(pendingArmor);
            pendingArmor.clear();
            for (ArmorTask t : batch) processArmor(t);
        }
    }

    private void queueHand(Player p) {
        pendingHand.add(p.getUniqueId());
    }

    /** Re-evaluates the held weapon next tick (stats, bind on equip) after a programmatic inventory edit. */
    public void handChanged(Player p) {
        queueHand(p);
    }

    private String handKey(ItemStack hand) {
        if (hand == null || hand.isEmpty()) return "";
        var pdc = hand.getPersistentDataContainer();
        String uid = pdc.get(Keys.ITEM_UID, PersistentDataType.STRING);
        if (uid == null) return "";
        String data = pdc.get(Keys.ITEM_DATA, PersistentDataType.STRING);
        return uid + ":" + (data == null ? 0 : data.hashCode());
    }

    private void processHand(Player p) {
        PlayerSession s = plugin.sessions().active(p);
        if (s == null) return;
        State st = state(s);
        PlayerInventory inv = p.getInventory();
        // parked stance: the weapon is read from its own slot, so parking/unparking is not a hand
        // change (no stat churn); bind-on-equip already ran when the weapon was really held, and
        // writing a bound copy into the parked main hand would create a second weapon
        boolean parked = HeldWeapon.parked(s);
        ItemStack hand = HeldWeapon.stack(s);
        String key = handKey(hand);
        if (!key.equals(st.mainHandKey)) {
            st.mainHandKey = key;
            plugin.stats().markDirty(s);
            refresher.queue(p);
        }
        if (key.isEmpty() || parked) return;
        Optional<RpgItemView> v = items.read(hand);
        if (v.isEmpty() || v.get().def().category() != ItemCategory.WEAPON || v.get().isBound()
                || v.get().bindRule() != BindRule.ON_EQUIP || !check(s, v.get()).ok()) return;
        ItemStack copy = hand.clone();
        if (items.bindIfNeeded(copy, s.account().uuid(), BindRule.ON_EQUIP, p)) {
            inv.setItemInMainHand(copy);
            st.mainHandKey = handKey(copy);
            Messages.send(p, "item.msg.bound", gg.resona.core.text.Text.ph("name", v.get().def().name()));
        }
    }

    private void processArmor(ArmorTask t) {
        Player p = plugin.getServer().getPlayer(t.player());
        if (p == null) return;
        PlayerSession s = plugin.sessions().active(p);
        if (s == null) return;
        PlayerInventory inv = p.getInventory();
        ItemStack cur = inv.getItem(t.slot());
        if (cur == null || cur.isEmpty() || !t.uid().equals(items.uid(cur).orElse(null))) return;
        if (t.reason() == null) {
            ItemStack copy = cur.clone();
            if (items.bindIfNeeded(copy, s.account().uuid(), BindRule.ON_EQUIP, p)) {
                inv.setItem(t.slot(), copy);
                Messages.send(p, "item.msg.bound", gg.resona.core.text.Text.ph("name", items.read(copy).map(r -> r.def().name()).orElse("")));
            }
            return;
        }
        inv.setItem(t.slot(), null);
        for (ItemStack left : inv.addItem(cur).values()) drops.dropOverflow(p, left);
        items.read(cur).ifPresent(v -> deny(p, t.reason(), v));
        plugin.stats().markDirty(s);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onLoad(CharacterLoadEvent e) {
        Player p = e.session().player();
        queueHand(p);
        refresher.queue(p);
        plugin.stats().markDirty(e.session());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onLevelUp(LevelUpEvent e) {
        if (e.paragon()) return;
        Player p = e.session().player();
        plugin.stats().markDirty(e.session());
        queueHand(p);
        refresher.queue(p);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHeld(PlayerItemHeldEvent e) {
        queueHand(e.getPlayer());
    }

    /** Whatever else puts a weapon into the hand or takes it away (rewards, crafting, commands). */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onEquipment(io.papermc.paper.event.entity.EntityEquipmentChangedEvent e) {
        if (e.getEntity() instanceof Player p && e.getEquipmentChanges().containsKey(EquipmentSlot.HAND)) queueHand(p);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSwap(PlayerSwapHandItemsEvent e) {
        queueHand(e.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onClickMonitor(InventoryClickEvent e) {
        if (e.getWhoClicked() instanceof Player p) queueHand(p);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDrag(InventoryDragEvent e) {
        if (e.getWhoClicked() instanceof Player p) queueHand(p);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent e) {
        queueHand(e.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent e) {
        if (e.getEntity() instanceof Player p) {
            queueHand(p);
            refresher.queue(p);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onClose(InventoryCloseEvent e) {
        if (e.getPlayer() instanceof Player p && plugin.sessions().active(p) != null) refresher.queue(p);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        UUID id = e.getPlayer().getUniqueId();
        pendingHand.remove(id);
        lastMessage.remove(id);
        for (Iterator<ArmorTask> it = pendingArmor.iterator(); it.hasNext(); ) {
            if (it.next().player().equals(id)) it.remove();
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onArmorChange(PlayerArmorChangeEvent e) {
        Player p = e.getPlayer();
        PlayerSession s = plugin.sessions().active(p);
        if (s == null) return;
        plugin.stats().markDirty(s);
        refresher.queue(p);
        ItemStack ni = e.getNewItem();
        Optional<RpgItemView> ov = items.read(ni);
        if (ov.isEmpty() || !ov.get().isGear()) return;
        RpgItemView v = ov.get();
        String uid = v.uid().orElse(null);
        if (uid == null) return;
        EquipSlot expected = slotOf(e.getSlot());
        UseCheck c = v.def().slot() != expected ? UseCheck.NOT_GEAR : check(s, v);
        if (!c.ok()) {
            pendingArmor.add(new ArmorTask(p.getUniqueId(), e.getSlot(), uid, c));
        } else if (!v.isBound() && v.bindRule() == BindRule.ON_EQUIP) {
            pendingArmor.add(new ArmorTask(p.getUniqueId(), e.getSlot(), uid, null));
        }
    }

    private static EquipSlot slotOf(EquipmentSlot slot) {
        return switch (slot) {
            case HEAD -> EquipSlot.HELMET;
            case CHEST -> EquipSlot.CHEST;
            case LEGS -> EquipSlot.LEGS;
            case FEET -> EquipSlot.BOOTS;
            default -> null;
        };
    }

    /** Proactively blocks right-click equipping of armor the player cannot wear. */
    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        if (e.useItemInHand() == Event.Result.DENY) return;
        UseCheck c = armorCheck(e.getPlayer(), e.getItem());
        if (c != null && !c.ok()) {
            e.setUseItemInHand(Event.Result.DENY);
            items.read(e.getItem()).ifPresent(v -> deny(e.getPlayer(), c, v));
        }
    }

    /** Proactively blocks placing/shift-clicking/hotkeying unusable armor into armor slots. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player p)) return;
        if (e.getView().getTopInventory().getType() != InventoryType.CRAFTING) return;
        ItemStack candidate = null;
        if (e.getSlotType() == InventoryType.SlotType.ARMOR) {
            if (e.getClick() == ClickType.NUMBER_KEY) candidate = p.getInventory().getItem(e.getHotbarButton());
            else if (e.getClick() == ClickType.SWAP_OFFHAND) candidate = p.getInventory().getItemInOffHand();
            else candidate = e.getCursor();
        } else if (e.isShiftClick()) {
            ItemStack cur = e.getCurrentItem();
            Optional<RpgItemView> v = items.read(cur);
            if (v.isPresent() && v.get().def().slot() != null && v.get().def().slot().isArmor()) {
                ItemStack worn = armorItem(p.getInventory(), v.get().def().slot());
                if (worn == null || worn.isEmpty()) candidate = cur;
            }
        }
        UseCheck c = armorCheck(p, candidate);
        if (c != null && !c.ok()) {
            e.setCancelled(true);
            ItemStack finalCandidate = candidate;
            items.read(finalCandidate).ifPresent(v -> deny(p, c, v));
        }
    }

    private UseCheck armorCheck(Player p, ItemStack item) {
        if (item == null || item.isEmpty()) return null;
        Optional<RpgItemView> v = items.read(item);
        if (v.isEmpty() || !v.get().isGear()) return null;
        ItemDef def = v.get().def();
        if (def.slot() == null || !def.slot().isArmor()) return null;
        return check(plugin.sessions().active(p), v.get());
    }
}
