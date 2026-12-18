package gg.resona.activity;

import gg.resona.activity.commission.CommissionBoard;
import gg.resona.activity.fx.Fx;
import gg.resona.activity.menu.ActivityMenu;
import gg.resona.combat.event.RpgDamageEvent;
import gg.resona.combat.event.RpgPostDamageEvent;
import gg.resona.core.event.Activity;
import gg.resona.core.event.CharacterLoadEvent;
import gg.resona.core.event.CharacterUnloadEvent;
import gg.resona.core.event.RpgActivityEvent;
import gg.resona.profession.model.Profession;
import gg.resona.profile.PlayerSession;
import org.bukkit.Bukkit;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/** Routes game events to the activity subsystems. Main thread. */
final class ActivityListener implements Listener {

    private static final Set<PlayerTeleportEvent.TeleportCause> RACE_BREAKING = EnumSet.of(
            PlayerTeleportEvent.TeleportCause.PLUGIN, PlayerTeleportEvent.TeleportCause.COMMAND,
            PlayerTeleportEvent.TeleportCause.ENDER_PEARL, PlayerTeleportEvent.TeleportCause.CONSUMABLE_EFFECT,
            PlayerTeleportEvent.TeleportCause.SPECTATE, PlayerTeleportEvent.TeleportCause.NETHER_PORTAL,
            PlayerTeleportEvent.TeleportCause.END_PORTAL, PlayerTeleportEvent.TeleportCause.END_GATEWAY);

    private final ActivityService svc;

    ActivityListener(ActivityService svc) {
        this.svc = svc;
    }

    @EventHandler
    public void onActivity(RpgActivityEvent e) {
        Player p = e.player();
        Map<String, String> ctx = e.context();
        switch (e.activity()) {
            case GATHER -> {
                String profession = ctx.getOrDefault("profession", "");
                if (Profession.FISHING.id().equals(profession)) {
                    if (!"fish".equals(ctx.get("catch"))) return;
                    String item = ctx.getOrDefault("item", "");
                    if (item.isEmpty()) return;
                    double cm = svc.fishing.onCatch(p, item, e.key(), ctx.getOrDefault("zone", ""));
                    svc.commissions.onFish(p, item, cm);
                } else {
                    svc.commissions.onGather(p, e.key(), profession);
                }
            }
            case CRAFT -> {
                int quality;
                try {
                    quality = Integer.parseInt(ctx.getOrDefault("quality", "1"));
                } catch (NumberFormatException ex) {
                    quality = 1;
                }
                svc.commissions.onCraft(p, e.key(), (int) Math.max(1, e.amount()), quality, ctx.getOrDefault("profession", ""));
            }
            case REACH, QUEST_COMPLETE -> Bukkit.getScheduler().runTaskLater(svc.act.plugin, () -> {
                if (p.isOnline()) svc.explore.check(p);
            }, 2L);
            case SKILL_CAST -> svc.races.onSkill(p);
            default -> {
            }
        }
    }

    @EventHandler
    public void onLoad(CharacterLoadEvent e) {
        Player p = e.session().player();
        Bukkit.getScheduler().runTaskLater(svc.act.plugin, () -> {
            if (!p.isOnline()) return;
            svc.arena.onJoin(p);
            PlayerSession now = svc.act.session(p) == null ? e.session() : svc.act.session(p);
            svc.commissions.ensure(now);
            svc.explore.check(p);
            svc.tournaments.claimPending(p, now);
        }, 20L);
    }

    @EventHandler
    public void onUnload(CharacterUnloadEvent e) {
        Player p = e.session().player();
        svc.races.cancel(p, "left");
        if (e.reason() == CharacterUnloadEvent.Reason.SWITCH && svc.arena.inMatch(p)) {
            svc.arena.onQuit(p);
            svc.arena.restore(p);
        } else {
            svc.arena.onQuit(p);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        svc.races.cancel(e.getPlayer(), "left");
        svc.arena.onQuit(e.getPlayer());
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onTeleport(PlayerTeleportEvent e) {
        Player p = e.getPlayer();
        if (svc.races.running(p) && RACE_BREAKING.contains(e.getCause())) svc.races.onTeleport(p);
        svc.arena.onTeleport(p, e.getTo());
    }

    @EventHandler(ignoreCancelled = true)
    public void onInteract(PlayerInteractEntityEvent e) {
        if (e.getHand() != EquipmentSlot.HAND || !(e.getRightClicked() instanceof Interaction i) || !Fx.isOurs(i)) return;
        String owner = Fx.owner(i);
        if (owner == null) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        if (owner.equals(CommissionBoard.OWNER)) {
            p.playSound(p.getLocation(), org.bukkit.Sound.ITEM_BOOK_PAGE_TURN, 0.8f, 1.0f);
            svc.open(p, ActivityMenu.Tab.COMMISSIONS);
        } else if (owner.startsWith("race:")) {
            svc.races.onArch(p, owner.substring(5));
        }
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.HIGHEST)
    public void onDamage(RpgDamageEvent e) {
        svc.arena.onDamage(e);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPostDamage(RpgPostDamageEvent e) {
        svc.arena.onPostDamage(e.result());
    }
}
