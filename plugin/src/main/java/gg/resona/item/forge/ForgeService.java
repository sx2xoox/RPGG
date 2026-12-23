package gg.resona.item.forge;

import gg.resona.ResonaPlugin;
import gg.resona.core.content.ContentRegistry;
import gg.resona.core.economy.WalletService;
import gg.resona.core.event.CharacterUnloadEvent;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.item.ItemService;
import gg.resona.item.RpgItemView;
import gg.resona.item.forge.menu.ForgeMenus;
import gg.resona.item.model.ItemDef;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Public API of the forge (대장간): enhancement, sockets and gems, reforging, salvage and the player item lock.
 * Published by the item module; NPC smiths and the main menu open stations with {@link #open(Player, ForgeTab, Runnable)}.
 * Main thread only.
 *
 * <pre>
 * ForgeService forge = plugin.services().require(ForgeService.class);
 * forge.open(player, ForgeTab.ENHANCE, null);                 // standalone (slot 45 closes)
 * forge.open(player, ForgeTab.GEMS, () -> mainMenu.open(p));  // slot 45 returns to the caller
 * </pre>
 */
public final class ForgeService implements Listener {

    private final ResonaPlugin plugin;
    private final ItemService items;
    private final ContentRegistry<ItemDef> itemDefs;
    private final ContentRegistry<GemFamily> gems;
    private final ContentRegistry<SalvageRule> salvage;
    private final ForgeActions actions;
    private volatile ForgeConfig config = ForgeConfig.defaults();
    private volatile ForgeCatalog catalog = ForgeCatalog.EMPTY;

    private final Map<UUID, Long> lastAction = new HashMap<>();
    private final Map<UUID, Long> lastLockNotice = new HashMap<>();
    private final Map<UUID, Animation> animations = new HashMap<>();

    public ForgeService(ResonaPlugin plugin, ItemService items, WalletService wallet, ContentRegistry<ItemDef> itemDefs,
                        ContentRegistry<GemFamily> gems, ContentRegistry<SalvageRule> salvage) {
        this.plugin = plugin;
        this.items = items;
        this.itemDefs = itemDefs;
        this.gems = gems;
        this.salvage = salvage;
        this.actions = new ForgeActions(plugin, items, wallet, this);
    }

    // ------------------------------------------------------------------ lifecycle

    public void configure(ForgeConfig config) {
        this.config = config;
    }

    /** Rebuilds the role/gem/salvage index after a content load (called from the item module's validator). */
    public void onContentLoaded() {
        catalog = ForgeCatalog.build(itemDefs.asMap(), gems.asMap(), salvage.asMap());
    }

    public void shutdown() {
        for (Animation a : animations.values()) a.task.cancel();
        animations.clear();
    }

    // ------------------------------------------------------------------ API

    public ForgeConfig config() {
        return config;
    }

    public ForgeCatalog catalog() {
        return catalog;
    }

    public ForgeActions actions() {
        return actions;
    }

    public ItemService items() {
        return items;
    }

    public Collection<GemFamily> gemFamilies() {
        return catalog.families().values();
    }

    /** Family of a gem item id. */
    public Optional<GemFamily> gemFamily(String gemItemId) {
        return Optional.ofNullable(catalog.familyOf(gemItemId));
    }

    /** Rank (1-based) of a gem item, 0 when it belongs to no family. */
    public int gemRank(String gemItemId) {
        return catalog.rankOf(gemItemId);
    }

    /** Opens a station. {@code back} runs when the player presses slot 45 (null = the button closes the forge). */
    public void open(Player player, ForgeTab tab, Runnable back) {
        open(player, tab, back, null);
    }

    /** Opens a station with a gear item preselected (ignored when it is not gear). */
    public void open(Player player, ForgeTab tab, Runnable back, Selection preselect) {
        if (plugin.sessions().active(player) == null) {
            Messages.send(player, "item.forge.msg.no_character");
            return;
        }
        if (busy(player)) {
            ForgeFx.deny(player);
            return;
        }
        ForgeMenus.create(tab, player, this, back, preselect).open();
    }

    /**
     * Whether the player may use this station where they stand: salvage anywhere, the others in safe towns only
     * ({@code forge.town-only}). Smith NPCs open the forge directly and are not asked.
     */
    public boolean allowedHere(Player player, ForgeTab tab) {
        if (tab == ForgeTab.SALVAGE || !config.townOnly()) return true;
        return plugin.services().find(gg.resona.zone.ZoneService.class).map(z -> {
            gg.resona.zone.model.ZoneDef zone = z.zoneAt(player.getLocation());
            return zone != null && zone.type() == gg.resona.zone.model.ZoneType.SAFE_TOWN;
        }).orElse(true);
    }

    /** Tells the player to look for a town smith. */
    public void denyOutsideTown(Player player) {
        ForgeFx.deny(player);
        Messages.send(player, "item.forge.msg.town_only");
    }

    /** Selection of the item in the player's main hand, or null when it is not gear. */
    public Selection heldSelection(Player player) {
        return Selection.of(player.getInventory().getHeldItemSlot(), player.getInventory().getItemInMainHand());
    }

    /** Toggles the lock of the held gear item ({@code /잠금}). */
    public void toggleHeldLock(Player player) {
        Selection sel = heldSelection(player);
        if (sel == null || items.read(player.getInventory().getItemInMainHand()).filter(RpgItemView::isGear).isEmpty()) {
            Messages.send(player, "item.forge.msg.lock_not_gear");
            ForgeFx.deny(player);
            return;
        }
        if (!gate(player)) return;
        actions.toggleLock(player, sel);
    }

    // ------------------------------------------------------------------ rate limiting

    /** Whether a forge animation is running for the player. */
    public boolean busy(Player p) {
        return animations.containsKey(p.getUniqueId());
    }

    /**
     * Admits one forge action: refuses (with a deny sound) while an animation runs or within the configured
     * cooldown of the previous action.
     */
    public boolean gate(Player p) {
        if (busy(p)) {
            ForgeFx.deny(p);
            return false;
        }
        long now = System.currentTimeMillis();
        Long last = lastAction.get(p.getUniqueId());
        if (last != null && now - last < config.actionCooldownMs()) {
            ForgeFx.deny(p);
            return false;
        }
        lastAction.put(p.getUniqueId(), now);
        return true;
    }

    // ------------------------------------------------------------------ enhancement sequence

    /** Callbacks of a running enhancement sequence (implemented by the enhancement menu). */
    public interface EnhanceWatcher {
        /** Whether the watcher's menu is still the player's open inventory. */
        boolean stillOpen();

        void step(int step, int steps);

        void finished(ForgeActions.EnhanceResult result);

        void cancelled();
    }

    private record Animation(BukkitTask task, EnhanceWatcher watcher) {
    }

    public static final int ENHANCE_STEPS = 4;

    /**
     * Starts an enhancement attempt: validates, plays the build-up, then commits (re-validating everything) and
     * reveals the result. Nothing is paid or changed until the commit; the attempt is cancelled without cost if
     * the player closes the menu, quits or switches character during the build-up.
     */
    public void startEnhance(Player p, Selection sel, boolean bless, boolean protect, EnhanceWatcher watcher) {
        if (!gate(p)) return;
        ForgeActions.EnhancePlan plan = actions.planEnhance(p, sel, bless, protect);
        if (!plan.ok()) {
            Messages.send(p, "item.forge.msg.refused", Text.ph("reason", plan.blockers().getFirst()));
            ForgeFx.deny(p);
            return;
        }
        int total = Math.max(0, config.enhance().animationTicks());
        if (total == 0) {
            finishEnhance(p, sel, bless, protect, watcher);
            return;
        }
        UUID id = p.getUniqueId();
        int every = Math.max(1, total / ENHANCE_STEPS);
        int[] tick = {0};
        BukkitTask task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            Animation self = animations.get(id);
            if (!p.isOnline() || !watcher.stillOpen()) {
                stopAnimation(id);
                if (p.isOnline()) Messages.send(p, "item.forge.msg.enhance_cancelled");
                return;
            }
            int t = tick[0]++;
            if (t < total && t % every == 0 && t / every < ENHANCE_STEPS) {
                int step = t / every;
                ForgeFx.enhanceStep(p, step);
                watcher.step(step, ENHANCE_STEPS);
            }
            if (t >= total && self != null) {
                stopAnimation(id);
                finishEnhance(p, sel, bless, protect, watcher);
            }
        }, 0L, 1L);
        animations.put(id, new Animation(task, watcher));
    }

    private void finishEnhance(Player p, Selection sel, boolean bless, boolean protect, EnhanceWatcher watcher) {
        ForgeActions.EnhanceResult r;
        try {
            r = actions.commitEnhance(p, sel, bless, protect);
        } catch (RuntimeException e) {
            actions.logFailure("enhance", e);
            watcher.cancelled();
            return;
        }
        if (r == null) {
            watcher.cancelled();
            return;
        }
        ForgeFx.enhanceResult(p, r.outcome(), r.itemName());
        Messages.send(p, switch (r.outcome().result()) {
            case SUCCESS -> "item.forge.msg.enhance_success";
            case FAIL_KEEP -> "item.forge.msg.enhance_fail_keep";
            case FAIL_PROTECTED -> "item.forge.msg.enhance_fail_protected";
            case FAIL_DROP -> "item.forge.msg.enhance_fail_drop";
        }, Text.ph("name", r.itemName()), Text.ph("level", r.outcome().level()));
        watcher.finished(r);
    }

    private void stopAnimation(UUID id) {
        Animation a = animations.remove(id);
        if (a != null) a.task.cancel();
    }

    /** Cancels a running sequence without cost (menu closed). */
    public void cancelEnhance(Player p) {
        Animation a = animations.get(p.getUniqueId());
        if (a == null) return;
        stopAnimation(p.getUniqueId());
        a.watcher.cancelled();
    }

    // ------------------------------------------------------------------ guard

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDropClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player p)) return;
        InventoryAction a = e.getAction();
        ItemStack subject = switch (a) {
            case DROP_ALL_SLOT, DROP_ONE_SLOT -> e.getCurrentItem();
            case DROP_ALL_CURSOR, DROP_ONE_CURSOR -> e.getCursor();
            default -> null;
        };
        if (subject != null && items.isLocked(subject)) {
            e.setCancelled(true);
            lockNotice(p);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent e) {
        if (items.isLocked(e.getItemDrop().getItemStack())) {
            e.setCancelled(true);
            lockNotice(e.getPlayer());
        }
    }

    private void lockNotice(Player p) {
        long now = System.currentTimeMillis();
        Long last = lastLockNotice.put(p.getUniqueId(), now);
        if (last == null || now - last > 1500) {
            Messages.send(p, "item.forge.msg.locked_drop");
            ForgeFx.deny(p);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onUnload(CharacterUnloadEvent e) {
        Player p = e.session().player();
        cancelEnhance(p);
        if (p.isOnline() && p.getOpenInventory().getTopInventory().getHolder(false) instanceof ForgeMenus.Marker) {
            p.closeInventory();
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        UUID id = e.getPlayer().getUniqueId();
        stopAnimation(id);
        lastAction.remove(id);
        lastLockNotice.remove(id);
    }

    /** Runs {@code action} for every online player with an open forge menu (content reload refresh). */
    public void forEachOpen(Consumer<ForgeMenus.Marker> action) {
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.getOpenInventory().getTopInventory().getHolder(false) instanceof ForgeMenus.Marker m) action.accept(m);
        }
    }
}
