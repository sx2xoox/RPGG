package gg.resona.dungeon.run;

import gg.resona.combat.Combatant;
import gg.resona.combat.event.CombatKillEvent;
import gg.resona.combat.event.RpgDamageEvent;
import gg.resona.combat.event.RpgPostDamageEvent;
import gg.resona.core.event.Activity;
import gg.resona.core.event.CharacterLoadEvent;
import gg.resona.core.event.CharacterUnloadEvent;
import gg.resona.core.event.RpgActivityEvent;
import gg.resona.dungeon.layout.RoomType;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.List;
import java.util.Set;

/** Routes combat, death, connection and interaction events to the rift runs. */
public final class RiftListener implements Listener {

    private final RiftManager mgr;

    public RiftListener(RiftManager mgr) {
        this.mgr = mgr;
    }

    // ------------------------------------------------------------------ combat

    @EventHandler(priority = EventPriority.MONITOR)
    public void onCombatKill(CombatKillEvent e) {
        Combatant v = e.victim();
        if (v == null || v.isPlayer()) return;
        mgr.onKill(v.uuid(), e.location(), e.contributions().damage().keySet());
    }

    /** Deaths without a player killer (environment, splits dying to falls): still count for the run. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onEntityDeath(EntityDeathEvent e) {
        LivingEntity v = e.getEntity();
        if (v instanceof Player) return;
        if (v.getWorld() != mgr.world()) return;
        mgr.onKill(v.getUniqueId(), v.getLocation(), Set.of());
    }

    /** 강철 피부: damage dealt to rift enemies is scaled. */
    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onDamage(RpgDamageEvent e) {
        Combatant t = e.request().target();
        if (t == null || t.isPlayer()) return;
        LivingEntity te = t.entity();
        if (te == null || te.getWorld() != mgr.world()) return;
        double m = mgr.damageTakenMultiplier(te);
        if (m != 1) e.amount(e.amount() * m);
    }

    /** Damage graph: includes what shields absorbed and hits of traps and projectiles their owner left behind. */
    private void logDamage(RpgPostDamageEvent e) {
        Combatant a = e.result().request().attacker();
        Combatant t = e.result().request().target();
        if (a == null || !a.isPlayer() || t == null || t.isPlayer() || t.entity() == null || t.entity().getWorld() != mgr.world()) return;
        Player p = org.bukkit.Bukkit.getPlayer(a.uuid());
        RiftRun run = p == null ? null : mgr.runOf(p);
        RunMember m = run == null ? null : run.members.get(p.getUniqueId());
        if (m != null && m.present) run.dealt(m, e.result().amount() + e.result().absorbed());
    }

    /** Damage dealt and taken per member, for the AFK rule and loot eligibility. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onPostDamage(RpgPostDamageEvent e) {
        if (e.result().applied()) logDamage(e);
        if (!e.result().applied() || !(e.result().amount() > 0)) return;
        long now = System.currentTimeMillis();
        Combatant a = e.result().request().attacker();
        Combatant t = e.result().request().target();
        if (a != null && a.isPlayer() && a.entity() instanceof Player p && t != null && !t.isPlayer()) {
            RunMember m = mgr.member(p);
            if (m != null && m.present) {
                m.damageDealt += e.result().amount();
                m.active(now);
            }
        }
        if (t != null && t.isPlayer() && t.entity() instanceof Player p) {
            RunMember m = mgr.member(p);
            if (m != null && m.present && p.getWorld() == mgr.world()) {
                m.damageTaken += e.result().amount();
                m.active(now);
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onActivity(RpgActivityEvent e) {
        if (e.activity() != Activity.SKILL_CAST) return;
        RunMember m = mgr.member(e.player());
        if (m == null || !m.present || e.player().getWorld() != mgr.world()) return;
        m.skillCasts++;
        m.active(System.currentTimeMillis());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerDeath(PlayerDeathEvent e) {
        Player p = e.getPlayer();
        RiftRun run = mgr.runOf(p);
        if (run == null || p.getWorld() != run.world) return;
        run.onDeath(p);
    }

    // ------------------------------------------------------------------ connection

    @EventHandler(priority = EventPriority.MONITOR)
    public void onUnload(CharacterUnloadEvent e) {
        Player p = e.session().player();
        RiftRun run = mgr.runOf(p);
        if (run == null) return;
        RunMember m = run.members.get(p.getUniqueId());
        if (m == null || m.characterId != e.session().character().id()) return;
        switch (e.reason()) {
            case SWITCH -> run.forfeit(m, false);
            case QUIT -> run.onQuit(m);
            case SHUTDOWN -> {
                // module disable sends everyone out
            }
        }
    }

    /** Players without a loaded character (quit from the character select) are handled here. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent e) {
        Player p = e.getPlayer();
        RiftRun run = mgr.runOf(p);
        if (run == null) return;
        RunMember m = run.members.get(p.getUniqueId());
        if (m != null && m.online && m.present) run.onQuit(m);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onLoad(CharacterLoadEvent e) {
        mgr.onCharacterLoad(e.session());
    }

    /** Leaving the instance world by any means other than the run's own exit is a forfeit. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onChangedWorld(PlayerChangedWorldEvent e) {
        Player p = e.getPlayer();
        if (p.getWorld() == mgr.world()) {
            mgr.arrivedInInstance(p);
            return;
        }
        if (e.getFrom() != mgr.world()) return;
        RiftRun run = mgr.runOf(p);
        if (run == null) return;
        RunMember m = run.members.get(p.getUniqueId());
        // a member reconnecting within the grace window spawns in the instance and is moved out by the login flow
        // (limbo, character load) before the run takes them back: that is not a forfeit
        if (m == null || !m.present || !m.online || m.rejoining) return;
        if (run.state != RiftRun.State.CLOSED) run.forfeit(m, false);
    }

    // ------------------------------------------------------------------ interaction

    /** Levers, chests and the exit stone inside the instance; the gate veil in the hub. Runs before WorldRules' denial. */
    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent e) {
        if (gg.resona.hud.dialogue.HudDialogues.talking(e.getPlayer())) return; // the HUD dialogue box takes clicks
        if (e.getHand() != EquipmentSlot.HAND || e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        Block b = e.getClickedBlock();
        if (b == null) return;
        Player p = e.getPlayer();
        if (b.getWorld() == mgr.world()) {
            RiftRun run = mgr.runOf(p);
            if (run == null || run.layout == null) return;
            if (handleInstance(p, run, b)) {
                e.setUseInteractedBlock(Event.Result.DENY);
                e.setUseItemInHand(Event.Result.DENY);
            }
            return;
        }
        if (isVeil(b)) {
            e.setUseInteractedBlock(Event.Result.DENY);
            e.setUseItemInHand(Event.Result.DENY);
            mgr.openGate(p);
        }
    }

    private boolean isVeil(Block b) {
        if (b.getType() != Material.PURPLE_STAINED_GLASS_PANE) return false;
        Location gate = mgr.gateLocation().orElse(null);
        if (gate == null || gate.getWorld() != b.getWorld()) return false;
        double r = mgr.config().veilRadius();
        return gate.distanceSquared(b.getLocation().add(0.5, 0.5, 0.5)) <= r * r;
    }

    private boolean handleInstance(Player p, RiftRun run, Block b) {
        int x = b.getX() - run.ox, y = b.getY() - run.oy, z = b.getZ() - run.oz;
        RunMember m = run.members.get(p.getUniqueId());
        if (m == null || !m.present) return false;
        boolean[] consumed = {false};
        run.forEachRoom(r -> {
            if (consumed[0]) return;
            List<int[]> levers = r.features.levers;
            for (int i = 0; i < levers.size(); i++) {
                if (same(levers.get(i), x, y, z)) {
                    consumed[0] = run.lever(p, r, i);
                    return;
                }
            }
            if (r.features.chest != null && same(r.features.chest, x, y, z)) {
                consumed[0] = run.chest(p, r) || r.room.type() == RoomType.PUZZLE;
                return;
            }
            if (r.features.exit != null && same(r.features.exit, x, y, z)) {
                consumed[0] = true;
                mgr.confirmLeave(p);
            }
        });
        // everything else is left to WorldRules (decoration is protected there)
        return consumed[0];
    }

    private static boolean same(int[] c, int x, int y, int z) {
        return c[0] == x && c[1] == y && c[2] == z;
    }

}
