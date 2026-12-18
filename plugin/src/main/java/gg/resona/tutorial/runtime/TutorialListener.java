package gg.resona.tutorial.runtime;

import gg.resona.combat.Combatant;
import gg.resona.combat.DamageResult;
import gg.resona.combat.event.RpgDamageEvent;
import gg.resona.combat.event.RpgPostDamageEvent;
import gg.resona.core.balance.Balance;
import gg.resona.core.event.CharacterLoadEvent;
import gg.resona.core.event.CharacterUnloadEvent;
import gg.resona.core.event.LevelUpEvent;
import gg.resona.core.event.RpgActivityEvent;
import gg.resona.item.ItemService;
import gg.resona.item.RpgItemView;
import gg.resona.item.model.Rarity;
import gg.resona.tutorial.model.TipTrigger;
import gg.resona.zone.event.ZoneEnterEvent;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;

import java.util.Optional;
import java.util.UUID;

/** Bukkit and RPG events → {@link TutorialRuntime}. Handlers are O(1) per event (map lookups, no scans). */
public final class TutorialListener implements Listener {

    private final TutorialRuntime rt;

    public TutorialListener(TutorialRuntime rt) {
        this.rt = rt;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onLoad(CharacterLoadEvent e) {
        rt.onLoad(e.session(), e.firstTime());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onUnload(CharacterUnloadEvent e) {
        rt.onUnload(e.session());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent e) {
        var s = rt.hooks().plugin().sessions().get(e.getPlayer());
        if (s != null && s.hasCharacter()) rt.onUnload(s);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onActivity(RpgActivityEvent e) {
        if (rt.knows(e.player())) rt.activity(e);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDamage(RpgPostDamageEvent e) {
        DamageResult r = e.result();
        if (!r.applied()) return;
        Combatant attacker = r.request().attacker();
        Combatant target = r.request().target();
        if (attacker == null || target == null) return;
        if (attacker.isPlayer() && attacker.entity() instanceof Player p && rt.knows(p)) {
            if (target.isDummy()) rt.dummyHit(p);
            if (target.rank().compareTo(Balance.MobRank.ELITE) >= 0) rt.trigger(p, TipTrigger.ELITE);
        }
        if (target.isPlayer() && target.entity() instanceof Player p && rt.knows(p) && !attacker.isPlayer()) {
            rt.constructHit(attacker.entity(), p.getUniqueId(), r.request().sourceSkill());
            if (attacker.rank().compareTo(Balance.MobRank.ELITE) >= 0) rt.trigger(p, TipTrigger.ELITE);
        }
    }

    /**
     * The dodge-drill construct is a real {@code scarecrow_sentinel}: a kill would fire a KILL activity (quests, bounties,
     * codex, achievements) and it comes back every few seconds, so it must never die. A hit that would bring it to a
     * sliver of health stops there and the construct mends to full on the next tick.
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onConstructDamage(RpgDamageEvent e) {
        Combatant target = e.request().target();
        if (target == null || target.isPlayer() || !(target.entity() instanceof LivingEntity le)) return;
        UUID owner = rt.constructOwner(le.getUniqueId());
        if (owner == null) return;
        double floor = Math.max(1.0, target.maxHealth() * 0.1);
        if (target.health() - e.amount() > floor) return;
        e.amount(Math.max(0, target.health() - floor));
        Combatant attacker = e.request().attacker();
        rt.mendConstruct(le, owner, attacker != null && attacker.entity() instanceof Player p ? p : null);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onLevel(LevelUpEvent e) {
        if (!e.paragon() && rt.knows(e.session().player())) rt.trigger(e.session().player(), TipTrigger.LEVEL_UP);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent e) {
        if (!(e.getEntity() instanceof Player p) || !rt.knows(p)) return;
        ItemService items = rt.hooks().items();
        if (items == null || !items.isCustom(e.getItem().getItemStack())) return;
        Optional<RpgItemView> view = items.read(e.getItem().getItemStack());
        if (view.isPresent() && view.get().isGear() && view.get().rarity().atLeast(Rarity.RARE) && rt.trigger(p, TipTrigger.RARE_ITEM)) return;
        rt.trigger(p, TipTrigger.LOOT);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onClick(InventoryClickEvent e) {
        if (e.getWhoClicked() instanceof Player p && e.getView().getTopInventory().getType() == InventoryType.CRAFTING && rt.knows(p)) {
            rt.inventoryClicked(p);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onClose(InventoryCloseEvent e) {
        if (e.getPlayer() instanceof Player p && e.getView().getTopInventory().getType() == InventoryType.CRAFTING && rt.knows(p)) {
            rt.inventoryClosed(p);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRespawn(PlayerRespawnEvent e) {
        if (e.getRespawnReason() == PlayerRespawnEvent.RespawnReason.DEATH && rt.knows(e.getPlayer())) rt.respawned(e.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSneak(PlayerToggleSneakEvent e) {
        if (e.isSneaking() && rt.knows(e.getPlayer())) rt.sneak(e.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onZone(ZoneEnterEvent e) {
        if (rt.knows(e.player())) rt.zoneEntered(e.player(), e.zone());
    }
}
