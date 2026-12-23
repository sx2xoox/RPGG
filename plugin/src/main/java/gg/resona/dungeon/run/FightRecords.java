package gg.resona.dungeon.run;

import gg.resona.combat.Combatant;
import gg.resona.combat.event.CombatKillEvent;
import gg.resona.combat.event.RpgPostDamageEvent;
import gg.resona.core.balance.Balance.MobRank;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.dungeon.logic.DamageLog;
import gg.resona.dungeon.ui.DamageArt;
import gg.resona.dungeon.ui.DamageReport;
import gg.resona.dungeon.ui.DamageScreen;
import gg.resona.hud.HudService;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Damage graphs: the live meter in a rift (sidebar, in place of the quest tracker), the record screen after it, and
 * records of bosses killed elsewhere. Each player keeps their last record until they log out. Main thread.
 */
public final class FightRecords implements Listener {

    public static final String COMMAND = "피해기록";
    /** A boss left alone this long starts a new record. */
    private static final long IDLE_MILLIS = 30_000;
    /** The record opens by itself once the clear title has faded. */
    private static final long OPEN_TICKS = 80;

    private static final class BossFight {
        DamageLog log = new DamageLog();
        final Map<UUID, DamageReport.Fighter> fighters = new LinkedHashMap<>();
        long first;
        long last;
    }

    private final RiftManager mgr;
    private final Map<UUID, DamageReport> latest = new HashMap<>();
    private final Map<UUID, BossFight> bosses = new HashMap<>();

    FightRecords(RiftManager mgr) {
        this.mgr = mgr;
    }

    // ------------------------------------------------------------------ rifts

    private static Map<UUID, DamageReport.Fighter> fighters(RiftRun run) {
        Map<UUID, DamageReport.Fighter> out = new LinkedHashMap<>();
        for (RunMember m : run.members.values()) out.put(m.uuid, new DamageReport.Fighter(m.name, m.classId, m.damageTaken, m.deaths));
        return out;
    }

    void live(RiftRun run) {
        HudService h = mgr.hud();
        if (h == null) return;
        List<DamageLog.Row> rows = run.damage().rows(run.part());
        Map<UUID, DamageReport.Fighter> who = fighters(run);
        for (Player p : run.online()) h.setTrackerOverlay(p, DamageArt.liveTitle(run.part()), DamageArt.live(rows, who, p.getUniqueId()));
    }

    void hideLive(Player p) {
        HudService h = mgr.hud();
        if (h != null && p != null) h.clearTrackerOverlay(p);
    }

    /** The run ended: everyone still in it gets the record, and sees it after a clear. */
    void finished(RiftRun run, boolean cleared) {
        DamageReport report = new DamageReport(Messages.get("dungeon.damage.title_rift", Text.ph("theme", run.themeName()),
                Text.ph("tier", run.tier)), true, run.damage(), fighters(run));
        for (Player p : run.online()) {
            hideLive(p);
            latest.put(p.getUniqueId(), report);
            offer(p);
            if (cleared) {
                Bukkit.getScheduler().runTaskLater(mgr.plugin(), () -> {
                    if (p.isOnline() && !p.isDead() && p.getWorld() == run.world && latest.get(p.getUniqueId()) == report
                            && idle(p)) open(p);
                }, OPEN_TICKS);
            }
        }
    }

    private static boolean idle(Player p) {
        InventoryType t = p.getOpenInventory().getType();
        return t == InventoryType.CRAFTING || t == InventoryType.CREATIVE;
    }

    private static void offer(Player p) {
        p.sendMessage(Messages.get("dungeon.damage.offer").clickEvent(ClickEvent.runCommand("/" + COMMAND)));
    }

    public void open(Player p) {
        DamageReport r = latest.get(p.getUniqueId());
        if (r == null) Messages.send(p, "dungeon.damage.none");
        else new DamageScreen(p, r).show();
    }

    /** Admin preview with five sample fighters: live meter for ten seconds, then the record. */
    public void sample(Player p) {
        String[] classes = {"seeker", "vanguard", "arcanist", "dancer", "cantor"};
        String[] names = {"유리바람", p.getName(), "Ember_Lin", "단풍", "종지기로웬"};
        DamageLog log = new DamageLog();
        Map<UUID, DamageReport.Fighter> who = new LinkedHashMap<>();
        for (int i = 0; i < classes.length; i++) {
            UUID id = i == 1 ? p.getUniqueId() : new UUID(7, i);
            who.put(id, new DamageReport.Fighter(names[i], classes[i], 4200 * (i + 1), i % 2));
            for (int k = 0; k < 40; k++) {
                log.hit(id, DamageLog.Part.ROOMS, 9000 - 1500 * i + 130 * k);
                log.hit(id, DamageLog.Part.GUARDIAN, 7000 + (i == 1 ? 9000 : -1400 * i) + 90 * k);
            }
        }
        log.time(DamageLog.Part.ROOMS, 312_000);
        log.time(DamageLog.Part.GUARDIAN, 94_000);
        HudService h = mgr.hud();
        if (h != null) h.setTrackerOverlay(p, DamageArt.liveTitle(DamageLog.Part.GUARDIAN),
                DamageArt.live(log.rows(DamageLog.Part.GUARDIAN), who, p.getUniqueId()));
        DamageReport r = new DamageReport(Component.text("+12"), true, log, who);
        Bukkit.getScheduler().runTaskLater(mgr.plugin(), () -> {
            hideLive(p);
            if (p.isOnline()) new DamageScreen(p, r).show();
        }, 200);
    }

    // ------------------------------------------------------------------ bosses elsewhere

    private boolean boss(Combatant t) {
        return t != null && !t.isPlayer() && t.entity() != null && t.entity().getWorld() != mgr.world()
                && (t.rank() == MobRank.BOSS || t.rank() == MobRank.WORLD_BOSS);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDamage(RpgPostDamageEvent e) {
        Combatant a = e.result().request().attacker(), t = e.result().request().target();
        if (!e.result().applied() || a == null || !a.isPlayer() || !boss(t)) return;
        Player p = Bukkit.getPlayer(a.uuid());
        if (p == null) return;
        long now = System.currentTimeMillis();
        BossFight f = bosses.get(t.uuid());
        if (f == null || now - f.last > IDLE_MILLIS) {
            f = new BossFight();
            f.first = now;
            bosses.put(t.uuid(), f);
        }
        f.last = now;
        if (!f.fighters.containsKey(p.getUniqueId())) {
            var s = mgr.plugin().sessions().active(p);
            if (s == null || !s.hasCharacter()) return;
            f.fighters.put(p.getUniqueId(), new DamageReport.Fighter(p.getName(), s.classId(), -1, 0));
        }
        f.log.hit(p.getUniqueId(), DamageLog.Part.GUARDIAN, e.result().amount() + e.result().absorbed());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onKill(CombatKillEvent e) {
        if (e.victim() == null) return;
        BossFight f = bosses.remove(e.victim().uuid());
        if (f == null) return;
        f.log.time(DamageLog.Part.GUARDIAN, Math.max(1000, f.last - f.first));
        DamageReport r = new DamageReport(e.victim().displayName(), false, f.log, f.fighters);
        for (UUID id : f.fighters.keySet()) {
            Player p = Bukkit.getPlayer(id);
            if (p == null) continue;
            latest.put(id, r);
            offer(p);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        latest.remove(e.getPlayer().getUniqueId());
    }

    /** Drops fights whose boss left (reset, despawn). */
    void sweep() {
        long now = System.currentTimeMillis();
        bosses.values().removeIf(f -> now - f.last > IDLE_MILLIS);
    }
}
