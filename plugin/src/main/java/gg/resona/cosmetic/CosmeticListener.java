package gg.resona.cosmetic;

import gg.resona.combat.DamageResult;
import gg.resona.combat.DamageType;
import gg.resona.combat.event.RpgDamageEvent;
import gg.resona.combat.event.RpgPostDamageEvent;
import gg.resona.core.event.Activity;
import gg.resona.core.event.CharacterLoadEvent;
import gg.resona.core.event.CharacterUnloadEvent;
import gg.resona.core.event.RpgActivityEvent;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.cosmetic.companion.MountController;
import gg.resona.cosmetic.companion.PetController;
import gg.resona.cosmetic.model.CosmeticDef;
import gg.resona.cosmetic.wardrobe.Appearance;
import gg.resona.cosmetic.ui.Screens;
import gg.resona.item.ItemService;
import gg.resona.profile.PlayerSession;
import gg.resona.zone.event.ZoneEnterEvent;
import org.bukkit.Sound;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.entity.EntityDismountEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Event glue: unlock items, achievement grants, companions following the character lifecycle, and the guards that keep
 * mounts and pets out of combat and out of other players' hands. Looks are not collected here: wearing gear teaches
 * them ({@link CosmeticService#noteEquipped}, called from the look provider).
 */
final class CosmeticListener implements Listener {

    private static final long USE_THROTTLE_MS = 500;

    private final CosmeticService svc;
    private final PetController pets;
    private final MountController mounts;
    private final Screens screens;
    private final Map<UUID, Long> lastUse = new HashMap<>();

    CosmeticListener(CosmeticService svc, PetController pets, MountController mounts, Screens screens) {
        this.svc = svc;
        this.pets = pets;
        this.mounts = mounts;
        this.screens = screens;
    }

    private ItemService items() {
        return svc.plugin().services().find(ItemService.class).orElse(null);
    }

    // ------------------------------------------------------------------ lifecycle

    @EventHandler(priority = EventPriority.MONITOR)
    public void onLoad(CharacterLoadEvent e) {
        PlayerSession s = e.session();
        svc.plugin().getServer().getScheduler().runTaskLater(svc.plugin(), () -> {
            if (!s.player().isOnline() || svc.session(s.player()) != s) return;
            svc.sync(s);
            pets.restore(s);
            pets.applyVisibility(s.player());
            svc.rerender(s);
        }, 10L);
    }

    @EventHandler
    public void onUnload(CharacterUnloadEvent e) {
        Player p = e.session().player();
        mounts.dismount(p, MountController.Reason.QUIT);
        mounts.cancelChannel(p, null);
        pets.dismiss(p, null, false);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        Player p = e.getPlayer();
        mounts.dismount(p, MountController.Reason.QUIT);
        mounts.forget(p.getUniqueId());
        pets.dismiss(p, null, false);
        lastUse.remove(p.getUniqueId());
        svc.forget(p.getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent e) {
        svc.plugin().getServer().getScheduler().runTaskLater(svc.plugin(), () -> {
            if (e.getPlayer().isOnline()) pets.applyVisibility(e.getPlayer());
        }, 40L);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent e) {
        mounts.dismount(e.getPlayer(), MountController.Reason.DEATH);
        mounts.cancelChannel(e.getPlayer(), null);
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent e) {
        Player p = e.getPlayer();
        mounts.cancelChannel(p, "cosmetic.mount.channel.moved");
        if (mounts.isMounted(p) && e.getCause() != PlayerTeleportEvent.TeleportCause.DISMOUNT) {
            mounts.dismount(p, MountController.Reason.TELEPORT);
        }
    }

    @EventHandler
    public void onWorld(PlayerChangedWorldEvent e) {
        mounts.dismount(e.getPlayer(), MountController.Reason.TELEPORT);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDismount(EntityDismountEvent e) {
        if (e.getEntity() instanceof Player p && mounts.isOurs(e.getDismounted())) mounts.riderLeft(p, e.getDismounted());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onZone(ZoneEnterEvent e) {
        Player p = e.player();
        if (mounts.isMounted(p) && !mounts.zoneAllows(p)) mounts.dismount(p, MountController.Reason.ZONE);
    }

    // ------------------------------------------------------------------ combat guards

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRpgDamage(RpgPostDamageEvent e) {
        DamageResult r = e.result();
        if (r.outcome() != DamageResult.Outcome.APPLIED) return;
        var a = r.request().attacker();
        var t = r.request().target();
        if (a != null && a.entity() instanceof Player p) hit(p);
        if (t != null && t.entity() instanceof Player p) hit(p);
    }

    private void hit(Player p) {
        mounts.cancelChannel(p, "cosmetic.mount.channel.hurt");
        if (mounts.isMounted(p)) mounts.dismount(p, MountController.Reason.DAMAGE);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDamage(EntityDamageEvent e) {
        Entity ent = e.getEntity();
        if (mounts.isOurs(ent) || ent.getPersistentDataContainer().has(PetController.PET_KEY)) {
            e.setCancelled(true);
            return;
        }
        if (e.isCancelled() || !(ent instanceof Player p) || e.getFinalDamage() <= 0) return;
        mounts.cancelChannel(p, "cosmetic.mount.channel.hurt");
        if (mounts.isMounted(p)) {
            mounts.dismount(p, e.getCause() == EntityDamageEvent.DamageCause.FALL ? MountController.Reason.FALL : MountController.Reason.DAMAGE);
        }
    }

    /**
     * Melee from the saddle: the swing is cancelled and the rider is put down first (no free opening hit). A melee
     * click on someone's invisible horse lands on its rider instead (the horse's box is wider than the rider's and
     * would otherwise shield them); PvP rules and the attack charge apply as for a direct hit.
     */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onAttack(PrePlayerAttackEntityEvent e) {
        Player attacker = e.getPlayer();
        if (mounts.isMounted(attacker)) {
            e.setCancelled(true);
            mounts.dismount(attacker, MountController.Reason.ATTACK);
            return;
        }
        if (!mounts.isOurs(e.getAttacked())) return;
        e.setCancelled(true);
        Player rider = mounts.rider(e.getAttacked());
        if (rider != null && rider != attacker && e.willAttack()) attacker.attack(rider);
    }

    /** Any RPG hit dealt from the saddle (basic attacks, bolts, arrows) is cancelled and puts the rider down. */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onRpgHit(RpgDamageEvent e) {
        var a = e.request().attacker();
        var t = e.request().target();
        if (a == null || !(a.entity() instanceof Player p) || !mounts.isMounted(p)) return;
        if (t != null && t.entity() == p) return;
        DamageType type = e.request().type();
        if (type != DamageType.MELEE && type != DamageType.PROJECTILE && type != DamageType.SKILL) return;
        e.setCancelled(true);
        mounts.dismount(p, MountController.Reason.ATTACK);
    }

    /** No shooting from the saddle: the shot is cancelled and the rider is put down. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onShoot(EntityShootBowEvent e) {
        if (e.getEntity() instanceof Player p && mounts.isMounted(p)) {
            e.setCancelled(true);
            mounts.dismount(p, MountController.Reason.ATTACK);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onLaunch(ProjectileLaunchEvent e) {
        if (e.getEntity().getShooter() instanceof Player p && mounts.isMounted(p)) {
            e.setCancelled(true);
            mounts.dismount(p, MountController.Reason.ATTACK);
        }
    }

    /** Gathering and fishing are done on foot: a click on a gathering node or a cast line puts the rider down first. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onNodeClick(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getClickedBlock() == null || !mounts.isMounted(e.getPlayer())) return;
        var prof = svc.plugin().services().find(gg.resona.profession.ProfessionService.class).orElse(null);
        if (prof != null && prof.nodeAt(e.getClickedBlock()).isPresent()) mounts.dismount(e.getPlayer(), MountController.Reason.GATHER);
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onFish(org.bukkit.event.player.PlayerFishEvent e) {
        if (e.getState() == org.bukkit.event.player.PlayerFishEvent.State.FISHING && mounts.isMounted(e.getPlayer())) {
            mounts.dismount(e.getPlayer(), MountController.Reason.GATHER);
        }
    }

    /** Arrows and thrown things pass through the invisible horse (they may still hit the rider above it). */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onProjectileHit(ProjectileHitEvent e) {
        if (e.getHitEntity() != null && mounts.isOurs(e.getHitEntity())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onTarget(EntityTargetEvent e) {
        if (mounts.isOurs(e.getTarget())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onInteractEntity(PlayerInteractEntityEvent e) {
        if (mounts.isOurs(e.getRightClicked()) || e.getRightClicked().getPersistentDataContainer().has(PetController.PET_KEY)) {
            e.setCancelled(true);
        }
    }

    /**
     * E while riding asks for the horse's inventory (an empty preview box and a saddle slot). The mount screen opens in
     * its place: what you ride, the other mounts and the bag below. Next tick, after the cancelled open settles.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onOpen(InventoryOpenEvent e) {
        InventoryHolder h = e.getInventory().getHolder();
        if (!(h instanceof Entity ent) || !mounts.isOurs(ent) || !(e.getPlayer() instanceof Player p)) return;
        e.setCancelled(true);
        svc.plugin().getServer().getScheduler().runTask(svc.plugin(), () -> {
            if (p.isOnline()) screens.mounts(p, null);
        });
    }

    /** Fallback if another plugin forces the horse inventory open: its own slots (saddle) stay locked. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onClick(InventoryClickEvent e) {
        InventoryHolder h = e.getView().getTopInventory().getHolder();
        if (!(h instanceof Entity ent) || !mounts.isOurs(ent)) return;
        if (e.getRawSlot() < e.getView().getTopInventory().getSize() || e.isShiftClick()
                || e.getAction() == org.bukkit.event.inventory.InventoryAction.COLLECT_TO_CURSOR) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDrag(InventoryDragEvent e) {
        InventoryHolder h = e.getView().getTopInventory().getHolder();
        if (!(h instanceof Entity ent) || !mounts.isOurs(ent)) return;
        int top = e.getView().getTopInventory().getSize();
        for (int slot : e.getRawSlots()) {
            if (slot < top) {
                e.setCancelled(true);
                return;
            }
        }
    }

    // ------------------------------------------------------------------ collecting

    @EventHandler(priority = EventPriority.MONITOR)
    public void onActivity(RpgActivityEvent e) {
        PlayerSession s = svc.session(e.player());
        if (s == null) return;
        Activity a = e.activity();
        if (a == Activity.ACHIEVEMENT) {
            svc.onAchievement(s, e.key(), e.amount());
        } else if (a == Activity.GATHER && mounts.isMounted(e.player())) {
            mounts.dismount(e.player(), MountController.Reason.GATHER); // gathering nodes can be harvested from the saddle in vanilla
        }
    }

    /** Collected-look toasts wait while a menu is open (they would cover it). */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onClose(InventoryCloseEvent e) {
        if (e.getPlayer() instanceof Player p) svc.menuClosed(p);
    }

    // ------------------------------------------------------------------ unlock items

    @EventHandler(priority = EventPriority.HIGH)
    public void onUse(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        if (e.getHand() != EquipmentSlot.HAND) return;
        ItemStack stack = e.getItem();
        if (stack == null || stack.isEmpty()) return;
        ItemService items = items();
        if (items == null) return;
        String id = items.defId(stack).orElse(null);
        CosmeticDef def = svc.byItem(id);
        Appearance look = def == null ? svc.trophy(id) : null;
        if (def == null && look == null) return;
        Kind kind = def == null ? Kind.APPEARANCE : def.kind();
        String what = def == null ? id : def.id(), name = def == null ? look.name() : def.name();
        e.setUseItemInHand(Event.Result.DENY);
        e.setUseInteractedBlock(Event.Result.DENY);
        Player p = e.getPlayer();
        long now = System.currentTimeMillis();
        Long last = lastUse.get(p.getUniqueId());
        if (last != null && now - last < USE_THROTTLE_MS) return;
        lastUse.put(p.getUniqueId(), now);
        PlayerSession s = svc.session(p);
        if (s == null) return;
        if (look == null ? svc.owns(s, kind, what) : svc.ownsAppearance(s, look)) {
            Messages.send(p, "cosmetic.unlock.owned", Text.ph("name", name));
            p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.5f, 1.0f);
            return;
        }
        ItemStack hand = p.getInventory().getItemInMainHand();
        if (!id.equals(items.defId(hand).orElse(null)) || hand.getAmount() < 1) return;
        hand.setAmount(hand.getAmount() - 1);
        p.getInventory().setItemInMainHand(hand.getAmount() <= 0 ? null : hand);
        svc.grant(s, kind, what, true);
        Messages.send(p, "cosmetic.unlock.learned." + kind.id(), Text.ph("name", name));
    }
}
