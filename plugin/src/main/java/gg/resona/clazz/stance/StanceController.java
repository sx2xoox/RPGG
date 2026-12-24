package gg.resona.clazz.stance;

import gg.resona.ResonaPlugin;
import gg.resona.clazz.ClassService;
import gg.resona.clazz.SkillBarState;
import gg.resona.clazz.SkillService;
import gg.resona.clazz.StanceKeys;
import gg.resona.clazz.data.ClassSettings;
import gg.resona.clazz.engine.CasterState;
import gg.resona.clazz.engine.SkillEngine;
import gg.resona.clazz.model.ClassDef;
import gg.resona.clazz.model.WeaponFamily;
import gg.resona.core.event.CharacterUnloadEvent;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.item.HeldWeapon;
import gg.resona.profile.PlayerSession;
import io.papermc.paper.event.player.PlayerTrackEntityEvent;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Casting without the client mod. With the mod the skills have their own keys and F keeps its vanilla action
 * ({@link #onSwap} leaves it alone); a vanilla client has no spare keys, so there F toggles the stance while a
 * class weapon is in the main hand; in stance the
 * hotbar keys 1–5 cast the equipped skills 1–5 instead of switching slots, whatever slot the weapon
 * is in. Also handles right-click quick cast and the staff-family left-click bolt, and draws the
 * action-bar skill bar when no HUD does.
 *
 * <p>The weapon is never moved: it stays in the slot the player put it in, and leaving the stance
 * changes nothing in the inventory. Keys are read from {@link PlayerItemHeldEvent} (every one is
 * cancelled), which the client only sends when the selection actually changes — re-selecting the
 * already-selected slot sends no packet at all. So when the weapon sits on a skill key (slots 1–5),
 * the <em>selection</em> parks on an empty slot among 6–9 for the stance ({@link StanceKeys}) and
 * returns to the weapon slot on exit; the weapon is shown in the hand by a per-viewer equipment
 * packet and read from its own slot through {@link HeldWeapon} (family, stats, shield display), so
 * basic attacks and skill power are unchanged. Bows are not parked (the draw needs the bow really in
 * the main hand) and neither is a hotbar without an empty 6–9 slot: there the displaced skill moves
 * to key 6 and the HUD labels it 6. The scroll wheel is indistinguishable from pressing the adjacent
 * number key, so scrolling in stance casts the neighbouring skill the same way.
 */
public final class StanceController implements Listener {

    /** Tunables from {@code modules/clazz.yml} → {@code stance}. */
    public record Config(long autoExitMillis, boolean actionBar, int actionBarInterval) {
    }

    private final ResonaPlugin plugin;
    private final ClassService classes;
    private final SkillService skills;
    private final SkillEngine engine;
    private final Set<UUID> inStance = new HashSet<>();
    private Config config;
    private long tick;

    public StanceController(ResonaPlugin plugin, ClassService classes, SkillService skills, SkillEngine engine, Config config) {
        this.plugin = plugin;
        this.classes = classes;
        this.skills = skills;
        this.engine = engine;
        this.config = config;
    }

    public void configure(Config config) {
        this.config = config;
    }

    // ------------------------------------------------------------------ stance

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onSwap(PlayerSwapHandItemsEvent e) {
        PlayerSession s = plugin.sessions().active(e.getPlayer());
        if (s == null || s.isLoading()) return;
        CasterState st = engine.state(s);
        if (st.inStance()) {
            e.setCancelled(true);
            exit(s, true);
            return;
        }
        if (gg.resona.client.ClientLinks.linked(s.uuid())) return;
        if (classes.heldFamily(s) == null) {
            String block = classes.stanceBlockKey(s);
            if (block != null) {
                e.getPlayer().sendActionBar(Messages.get(block,
                        Text.ph("level", classes.heldWeaponRequiredLevel(s))));
            }
            return;
        }
        e.setCancelled(true);
        enter(s);
    }

    /**
     * Enters the stance with the weapon exactly where it is. When the weapon sits on a skill key the
     * selection parks on an empty slot among 6–9 (see class doc); the weapon slot is remembered so
     * the selection can return to it on exit. Returns false without a class weapon in the main hand.
     */
    public boolean enter(PlayerSession s) {
        Player p = s.player();
        WeaponFamily family = classes.heldFamily(s);
        if (family == null) return false;
        CasterState st = engine.state(s);
        if (st.inStance()) return true;
        int weaponSlot = p.getInventory().getHeldItemSlot();
        // bows keep the selection on the weapon: drawing needs the bow really in the main hand
        int park = family.basic() == WeaponFamily.BasicAttack.BOW ? -1
                : StanceKeys.parkSlot(weaponSlot, slot -> emptySlot(p, slot));
        st.stance(true);
        st.stanceSlot(weaponSlot);
        st.parkSlot(park);
        inStance.add(s.uuid());
        if (park >= 0) {
            HeldWeapon.park(s, weaponSlot);
            parkSelection(s);
        }
        p.playSound(Sound.sound(org.bukkit.Sound.BLOCK_AMETHYST_BLOCK_CHIME, Sound.Source.PLAYER, 1.0f, 1.25f));
        p.playSound(Sound.sound(org.bukkit.Sound.BLOCK_BEACON_POWER_SELECT, Sound.Source.PLAYER, 0.25f, 1.8f));
        if (!skills.hudProvidesSkillBar()) {
            p.sendActionBar(render(s));
        }
        return true;
    }

    /**
     * Leaves the stance: the selection returns to the weapon slot (the weapon itself never moved)
     * and the display copy the client holds in the parked slot is cleared by a real inventory sync.
     */
    @SuppressWarnings("deprecation") // Player#updateInventory: the only way to resync the parked slot
    public void exit(PlayerSession s, boolean sound) {
        CasterState st = s.attachment(CasterState.KEY);
        inStance.remove(s.uuid());
        if (st == null || !st.inStance()) {
            HeldWeapon.clear(s);
            return;
        }
        int weaponSlot = st.stanceSlot();
        int park = st.parkSlot();
        st.stance(false);
        HeldWeapon.clear(s);
        Player p = s.player();
        if (park >= 0) {
            if (weaponSlot >= 0 && p.getInventory().getHeldItemSlot() == park) {
                p.getInventory().setHeldItemSlot(weaponSlot);
            }
            if (!p.isDead()) p.updateInventory();
            ItemStack real = p.getInventory().getItemInMainHand();
            for (Player viewer : p.getTrackedBy()) viewer.sendEquipmentChange(p, EquipmentSlot.HAND, real);
        }
        if (sound) p.playSound(Sound.sound(org.bukkit.Sound.BLOCK_AMETHYST_BLOCK_CHIME, Sound.Source.PLAYER, 0.8f, 0.7f));
        if (!skills.hudProvidesSkillBar()) p.sendActionBar(Component.empty());
    }

    /**
     * Moves the selection to the parked slot and, on the wielder's own screen, the weapon with it: its real slot is
     * drawn empty, so the hotbar never shows the weapon twice. The client writes a hand packet into the slot it has
     * selected, hence the order; the first line undoes a number key pressed since F. Nothing changes on the server,
     * and exit sends the real inventory. Not in creative, whose client could send the empty slot back as real.
     */
    private void parkSelection(PlayerSession s) {
        Player p = s.player();
        CasterState st = engine.state(s);
        if (ownDisplay(p)) {
            p.getInventory().setHeldItemSlot(st.stanceSlot());
            p.sendEquipmentChange(p, EquipmentSlot.HAND, ItemStack.empty());
        }
        p.getInventory().setHeldItemSlot(st.parkSlot());
        showWeapon(s);
    }

    /** Whether the wielder's own client gets the moved weapon. */
    private static boolean ownDisplay(Player p) {
        return !p.isDead() && p.getGameMode() != GameMode.CREATIVE && p.getGameMode() != GameMode.SPECTATOR;
    }

    private boolean parked(PlayerSession s) {
        CasterState st = s == null ? null : s.attachment(CasterState.KEY);
        return st != null && st.inStance() && st.parkSlot() >= 0;
    }

    /** The player's own inventory screen shows the moved weapon: the first click there ends the stance instead. */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onInventoryClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player p) || e.getView().getType() != InventoryType.CRAFTING || !ownDisplay(p)) return;
        PlayerSession s = plugin.sessions().get(p);
        if (!parked(s)) return;
        e.setCancelled(true);
        Bukkit.getScheduler().runTask(plugin, () -> exit(s, true)); // after the click has been answered
    }

    /** Opening a menu or chest sent the client the real slots: move the weapon again once it is closed. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onInventoryClose(InventoryCloseEvent e) {
        if (!(e.getPlayer() instanceof Player p) || !inStance.contains(p.getUniqueId())) return;
        Bukkit.getScheduler().runTask(plugin, () -> {
            PlayerSession s = plugin.sessions().get(p);
            if (p.isOnline() && parked(s) && !menuOpen(p) && p.getInventory().getHeldItemSlot() == engine.state(s).parkSlot()) {
                parkSelection(s);
            }
        });
    }

    private static boolean menuOpen(Player p) {
        InventoryType t = p.getOpenInventory().getType();
        return t != InventoryType.CRAFTING && t != InventoryType.CREATIVE;
    }

    /**
     * Shows the parked weapon in the hand by equipment packet (the parked slot is really empty).
     * The wielder's own client writes it into the parked slot, so first person and the hotbar show
     * the weapon there while the real weapon stays in its slot (drawn empty, {@link #parkSelection}); exit resyncs the parked slot empty.
     * Never to the wielder in creative, whose inventory could send the copy back as a real item
     * (same rule as the off-hand shield display).
     */
    private void showWeapon(PlayerSession s) {
        Player p = s.player();
        CasterState st = s.attachment(CasterState.KEY);
        if (st == null || st.parkSlot() < 0) return;
        ItemStack weapon = p.getInventory().getItem(st.stanceSlot());
        if (weapon == null || weapon.isEmpty()) return;
        ItemStack display = weapon.clone();
        for (Player viewer : p.getTrackedBy()) viewer.sendEquipmentChange(p, EquipmentSlot.HAND, display);
        if (ownDisplay(p) && !menuOpen(p)) {
            p.sendEquipmentChange(p, EquipmentSlot.HAND, display);
        }
    }

    private static boolean emptySlot(Player p, int slot) {
        ItemStack stack = p.getInventory().getItem(slot);
        return stack == null || stack.isEmpty();
    }

    /** A viewer who starts tracking a parked player gets the weapon-in-hand display a tick later. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTrack(PlayerTrackEntityEvent e) {
        if (!(e.getEntity() instanceof Player wielder) || !inStance.contains(wielder.getUniqueId())) return;
        Player viewer = e.getPlayer();
        Bukkit.getScheduler().runTask(plugin, () -> {
            PlayerSession s = plugin.sessions().get(wielder);
            if (s != null && viewer.isOnline() && wielder.isTrackedBy(viewer)) showWeapon(s);
        });
    }

    /** Restore the selection to the weapon slot before the player data is saved. */
    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        PlayerSession s = plugin.sessions().get(e.getPlayer());
        if (s != null) exit(s, false);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onHeld(PlayerItemHeldEvent e) {
        if (!inStance.contains(e.getPlayer().getUniqueId())) return;
        PlayerSession s = plugin.sessions().active(e.getPlayer());
        if (s == null) return;
        // the selection never leaves its stance slot (parked, or the weapon slot when not parked);
        // the key is skill input instead
        e.setCancelled(true);
        CasterState st = engine.state(s);
        // nudge the client selection back right away instead of waiting for the next inventory sync
        // (the client already moved its highlight to the pressed key)
        int pin = st.parkSlot() >= 0 ? st.parkSlot() : st.stanceSlot();
        if (pin >= 0) e.getPlayer().getInventory().setHeldItemSlot(pin);
        int skill = StanceKeys.skillForSlot(st.stanceSlot(), st.parkSlot(), e.getNewSlot());
        if (skill < 0) return;
        // the weapon may have been swapped out through the inventory since the last tick check:
        // casting without it must not slip through, and the stance ends instead
        if (classes.heldFamily(s) == null) {
            exit(s, true);
            return;
        }
        st.markActivity();
        skills.cast(s, skill);
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        PlayerSession s = plugin.sessions().get(e.getPlayer());
        if (s != null) exit(s, false);
    }

    /** The stance shows a client-only copy of the weapon; creative mode could turn that copy into a real item. */
    @EventHandler
    public void onGameMode(org.bukkit.event.player.PlayerGameModeChangeEvent e) {
        PlayerSession s = plugin.sessions().get(e.getPlayer());
        if (s != null) exit(s, false);
    }

    @EventHandler
    public void onUnload(CharacterUnloadEvent e) {
        exit(e.session(), false);
    }

    // ------------------------------------------------------------------ quick cast & bolt

    @EventHandler(priority = EventPriority.LOW)
    @SuppressWarnings("deprecation") // Material#isInteractable: good enough to keep doors and chests usable
    public void onInteract(PlayerInteractEvent e) {
        if (gg.resona.hud.dialogue.HudDialogues.talking(e.getPlayer())) return; // the HUD dialogue box takes clicks
        if (e.getHand() != EquipmentSlot.HAND) return;
        Action a = e.getAction();
        Player p = e.getPlayer();
        PlayerSession s = plugin.sessions().active(p);
        if (s == null || s.isLoading()) return;
        if (a == Action.LEFT_CLICK_AIR || a == Action.LEFT_CLICK_BLOCK) {
            WeaponFamily f = classes.heldFamily(s);
            if (f == null) return;
            CasterState st = engine.state(s);
            // every left click is stance input, vanilla melee families (greatsword, sword & shield, daggers) included:
            // the auto-exit must not fire while the player is swinging at something
            st.markActivity();
            if (f.basic() != WeaponFamily.BasicAttack.BOLT && f.basic() != WeaponFamily.BasicAttack.SWING) return;
            // dropping an item also swings the arm; ignore that swing
            if (Bukkit.getCurrentTick() - st.lastDrop() <= 2) return;
            ClassDef c = classes.classOf(s).orElse(null);
            if (c == null) return;
            if (a == Action.LEFT_CLICK_BLOCK) e.setCancelled(true);
            basicAttack(s, c, f);
            return;
        }
        if (a != Action.RIGHT_CLICK_AIR && a != Action.RIGHT_CLICK_BLOCK) return;
        ClassSettings settings = skills.settings(s);
        if (!settings.quickCast) return;
        WeaponFamily f = classes.heldFamily(s);
        if (f == null || !f.quickCast()) return;
        if (a == Action.RIGHT_CLICK_BLOCK) {
            Block b = e.getClickedBlock();
            if (b != null && b.getType().isInteractable() && !p.isSneaking()) return;
        }
        CasterState st = engine.state(s);
        if (Bukkit.getCurrentTick() - st.lastQuickCast() < 4) return;
        st.markQuickCast(Bukkit.getCurrentTick());
        e.setUseItemInHand(org.bukkit.event.Event.Result.DENY);
        if (a == Action.RIGHT_CLICK_BLOCK) e.setUseInteractedBlock(org.bukkit.event.Event.Result.DENY);
        st.markActivity();
        skills.cast(s, 0);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onAttack(PrePlayerAttackEntityEvent e) {
        PlayerSession s = plugin.sessions().active(e.getPlayer());
        if (s == null) return;
        WeaponFamily f = classes.heldFamily(s);
        if (f == null) return;
        engine.state(s).markActivity(); // a vanilla melee hit is stance input too (see onInteract)
        if (f.basic() != WeaponFamily.BasicAttack.BOLT && f.basic() != WeaponFamily.BasicAttack.SWING) return;
        e.setCancelled(true);
        ClassDef c = classes.classOf(s).orElse(null);
        if (c != null) basicAttack(s, c, f);
    }

    /**
     * Bow basic attack visual: a muzzle flash and a drawn dart that rides the arrow, so the
     * shot reads at night and its line is visible to the party. Damage stays vanilla + combat.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onShootBow(org.bukkit.event.entity.EntityShootBowEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        PlayerSession s = plugin.sessions().active(p);
        if (s == null) return;
        WeaponFamily f = classes.heldFamily(s);
        if (f == null || f.basic() != WeaponFamily.BasicAttack.BOW) return;
        ClassDef c = classes.classOf(s).orElse(null);
        String color = engine.basicColor(s, c == null ? "uncommon" : c.color());
        double size = engine.basicTier(s).size();
        if (e.getForce() >= 0.9f) engine.arrowShot(s);
        org.bukkit.entity.Entity arrow = e.getProjectile();
        engine.fx().impact(p.getEyeLocation().add(p.getEyeLocation().getDirection().multiply(0.8)), color, 0.55 * size);
        engine.fx().escort(arrow, color, size, engine.basicFlight(s));
    }

    /** Left-click basic attack of bolt and swing families (vanilla melee is cancelled for both). */
    private void basicAttack(PlayerSession s, ClassDef c, WeaponFamily f) {
        if (f.basic() == WeaponFamily.BasicAttack.SWING) engine.swing(s, c, f);
        else engine.bolt(s, c, f);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDrop(PlayerDropItemEvent e) {
        PlayerSession s = plugin.sessions().active(e.getPlayer());
        if (s == null) return;
        engine.state(s).markDrop(Bukkit.getCurrentTick());
        // dropping the weapon (Q, or dragging it out of the hand) ends the stance at once;
        // dropping anything else while the weapon stays in hand does not
        if (inStance.contains(s.uuid()) && classes.heldFamily(s) == null) exit(s, true);
    }

    // ------------------------------------------------------------------ tick

    public void tick() {
        tick++;
        if (inStance.isEmpty()) return;
        long now = System.currentTimeMillis();
        for (var it = inStance.iterator(); it.hasNext(); ) {
            UUID id = it.next();
            PlayerSession s = plugin.sessions().get(id);
            if (s == null || !s.hasCharacter()) {
                it.remove();
                continue;
            }
            CasterState st = engine.state(s);
            Player p = s.player();
            // selection moved off its stance slot by something other than a stance key (which is
            // cancelled in onHeld), an item landed in the parked slot (pickup, inventory), or the
            // weapon left its slot through the inventory: stance ends, the weapon itself is left
            // wherever the player put it, and exit() returns the selection to the weapon slot
            int pin = st.parkSlot() >= 0 ? st.parkSlot() : st.stanceSlot();
            boolean leave = !st.inStance()
                    || p.getInventory().getHeldItemSlot() != pin
                    || (st.parkSlot() >= 0 && !emptySlot(p, st.parkSlot()))
                    || (tick % 10 == 0 && classes.heldFamily(s) == null);
            if (!leave && config.autoExitMillis() > 0 && skills.settings(s).autoExitStance && st.cast() == null
                    && !s.inCombat() && now - st.lastActivity() > config.autoExitMillis()) {
                leave = true;
            }
            if (leave) {
                it.remove();
                // exit() also removes from inStance; the id is already gone, so the set is untouched
                // and the iterator stays valid
                if (st.inStance()) exit(s, true);
                continue;
            }
            // heal the weapon-in-hand display (inventory clicks clear the client's parked copy)
            if (st.parkSlot() >= 0 && tick % 20 == 0) showWeapon(s);
            if (config.actionBar() && !skills.hudProvidesSkillBar() && tick % config.actionBarInterval() == 0) {
                p.sendActionBar(render(s));
            }
        }
    }

    public boolean inStance(UUID id) {
        return inStance.contains(id);
    }

    public void clear() {
        for (UUID id : Set.copyOf(inStance)) {
            PlayerSession s = plugin.sessions().get(id);
            if (s != null) exit(s, false);
        }
        inStance.clear();
    }

    // ------------------------------------------------------------------ action bar fallback

    /** Compact action-bar skill bar: key, name, and cooldown seconds / mana state per slot, or the cast bar. */
    Component render(PlayerSession s) {
        SkillBarState b = skills.getSkillBarState(s);
        if (b == null) return Component.empty();
        if (b.feedbackKey() != null) {
            return Messages.get(b.feedbackKey());
        }
        if (b.cast() != null) {
            int filled = (int) Math.round(b.cast().progress() * 12);
            String bar = "▮".repeat(filled) + "▯".repeat(12 - filled);
            return Messages.get(b.cast().channel() ? "clazz.bar.channel" : "clazz.bar.casting",
                    Text.ph("name", b.cast().name()), Text.ph("bar", bar));
        }
        Component out = Component.empty();
        boolean first = true;
        for (SkillBarState.Slot slot : b.slots()) {
            if (!first) out = out.append(Messages.get("clazz.bar.separator"));
            first = false;
            TagResolver key = Text.ph("key", slot.key());
            String state;
            if (slot.empty()) state = "empty";
            else if (!b.canCast()) state = "silenced";
            else if (slot.levelLocked()) state = "locked";
            else if (slot.active()) state = "active";
            else if (slot.cooldownRemaining() > b.gcdRemaining()) state = "cooldown";
            else if (slot.cooldownRemaining() > 0) state = "gcd";
            else if (!slot.enoughMana()) state = "no_mana";
            else state = "ready";
            String name = slot.empty() ? "" : shortName(slot.name());
            out = out.append(Messages.get("clazz.bar.slot." + state, key, Text.ph("name", name),
                    Text.ph("time", Formats.decimal(Math.ceil(slot.cooldownRemaining() / 100.0) / 10.0))));
        }
        return out;
    }

    private static String shortName(String name) {
        return name.length() <= 6 ? name : name.substring(0, 5) + "…";
    }
}
