package gg.resona.progression.engine;

import gg.resona.core.event.Activity;
import gg.resona.core.event.CharacterLoadEvent;
import gg.resona.core.event.CharacterUnloadEvent;
import gg.resona.core.event.LevelUpEvent;
import gg.resona.core.event.RpgActivityEvent;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.hud.Toast;
import gg.resona.profile.PlayerSession;
import gg.resona.progression.Progression;
import gg.resona.progression.common.Attributes;
import gg.resona.progression.paragon.BoardDef;
import gg.resona.quest.QuestService;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.scheduler.BukkitTask;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Drives the progression systems: every {@link RpgActivityEvent} goes to the codex, faction kill reputation, the
 * season journey and achievements; character load catches everything up; two timers check dialogue flags of players
 * who are (or just were) talking and re-read state achievements and season weeks.
 */
public final class ProgressionListener implements Listener {

    /** Activities after which state achievements (level, gold, ...) are re-read. */
    private static final Set<Activity> STATE_CHANGES = EnumSet.of(Activity.LEVEL_UP, Activity.PARAGON_UP, Activity.CURRENCY_EARN,
            Activity.CURRENCY_SPEND, Activity.SHOP_BUY, Activity.SHOP_SELL, Activity.MARKET_BUY, Activity.MARKET_SELL);
    /** How long after the last conversation flag lore is still checked. */
    private static final long TALK_GRACE_MILLIS = 20_000;

    private final Progression pg;
    private final Map<UUID, Long> talked = new HashMap<>();
    private BukkitTask flagTask;
    private BukkitTask sweepTask;

    public ProgressionListener(Progression pg) {
        this.pg = pg;
    }

    public void start() {
        stop();
        int flagTicks = pg.ctx().config().flagCheckTicks();
        flagTask = Bukkit.getScheduler().runTaskTimer(pg.ctx().plugin, this::checkFlags, flagTicks, flagTicks);
        long sweep = pg.ctx().config().stateSweepSeconds() * 20L;
        sweepTask = Bukkit.getScheduler().runTaskTimer(pg.ctx().plugin, this::sweep, sweep, sweep);
    }

    public void stop() {
        if (flagTask != null) flagTask.cancel();
        if (sweepTask != null) sweepTask.cancel();
        flagTask = null;
        sweepTask = null;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onActivity(RpgActivityEvent e) {
        PlayerSession s = pg.ctx().session(e.player());
        if (s == null) return;
        Activity a = e.activity();
        String key = e.key();
        Map<String, String> ctx = e.context() == null ? Map.of() : e.context();
        Map<String, String> attrs = Attributes.of(pg.ctx(), a, key);
        switch (a) {
            case KILL -> {
                if (key != null) pg.codex().onKill(s, key);
                pg.reputation().onActivity(s, a, key, ctx, attrs);
            }
            case COLLECT, SHOP_BUY, MARKET_BUY -> pg.codex().discoverItem(s, key, true);
            case REACH -> {
                if (key != null && key.startsWith("poi:")) pg.codex().discoverPoi(s, key.substring(4), ctx.get("codex"), true);
                else pg.codex().discoverZone(s, key, true);
            }
            case QUEST_COMPLETE -> {
                if (key != null) pg.codex().onQuest(s, key);
            }
            case TALK -> {
                if (key != null) pg.codex().onTalk(s, key);
                talked.put(e.player().getUniqueId(), System.currentTimeMillis());
            }
            default -> {
            }
        }
        pg.seasons().onActivity(s, a, key, e.amount(), ctx, attrs);
        pg.achievements().onActivity(s, a, key, e.amount(), ctx, attrs);
        if (STATE_CHANGES.contains(a)) pg.achievements().requestStates(s);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onLoad(CharacterLoadEvent e) {
        PlayerSession s = e.session();
        if (!s.hasCharacter()) return;
        pg.paragon().sanitize(s);
        QuestService quests = pg.ctx().plugin.services().find(QuestService.class).orElse(null);
        Player p = s.player();
        pg.codex().sync(s, quests == null ? null : id -> quests.completions(p, id) > 0);
        pg.reputation().sync(s);
        pg.seasons().sync(s);
        pg.achievements().sync(s);
        pg.titles().apply(s);
        pg.ctx().plugin.stats().markDirty(s);
        if (pg.paragon().points(s) > 0 && pg.paragon().paragon(s) > 0) {
            Messages.send(p, "progression.paragon.unspent", Text.ph("points", pg.paragon().points(s)));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onUnload(CharacterUnloadEvent e) {
        if (e.reason() != CharacterUnloadEvent.Reason.SWITCH) pg.titles().clearNameplate(e.session().player());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onLevel(LevelUpEvent e) {
        PlayerSession s = e.session();
        if (!s.hasCharacter()) return;
        pg.achievements().requestStates(s);
        if (!e.paragon()) return;
        Player p = s.player();
        int gained = e.newLevel() - e.oldLevel();
        if (pg.ctx().hud != null && gained > 0) {
            pg.ctx().hud.notify(p, Toast.of(Toast.Kind.LEVEL, Messages.get("progression.paragon.toast.points",
                    Text.ph("points", gained), Text.ph("unspent", pg.paragon().points(s)))).withKey("paragon:points"));
        }
        for (BoardDef b : pg.paragon().boards()) {
            if (b.unlock() > e.oldLevel() && b.unlock() <= e.newLevel()) {
                Messages.send(p, "progression.paragon.board_unlocked", Text.ph("board", Text.mm(b.name())));
                if (pg.ctx().hud != null) {
                    pg.ctx().hud.notify(p, Toast.of(Toast.Kind.LEVEL, Messages.get("progression.paragon.toast.board",
                            Text.ph("board", Text.mm(b.name())))).withPriority(Toast.Priority.HIGH));
                }
            }
        }
        pg.refresh(s);
        // new points open nodes: repaint a constellation window that is already open (admin grants arrive while
        // it is up; otherwise it kept the old dim nodes until the next click)
        if (p.getOpenInventory().getTopInventory().getHolder(false) instanceof gg.resona.progression.ui.ConstellationMenu m) m.refresh();
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent e) {
        talked.remove(e.getPlayer().getUniqueId());
        pg.titles().clearNameplate(e.getPlayer());
    }

    private void checkFlags() {
        long now = System.currentTimeMillis();
        if (pg.ctx().npcs != null) {
            for (Player p : Bukkit.getOnlinePlayers()) if (pg.ctx().npcs.talking(p)) talked.put(p.getUniqueId(), now);
        }
        for (Iterator<Map.Entry<UUID, Long>> it = talked.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Long> en = it.next();
            Player p = Bukkit.getPlayer(en.getKey());
            if (p == null || now - en.getValue() > TALK_GRACE_MILLIS) {
                it.remove();
                if (p == null) continue;
            }
            PlayerSession s = pg.ctx().session(p);
            if (s != null) pg.codex().checkFlags(s, true);
        }
    }

    private void sweep() {
        for (PlayerSession s : pg.ctx().plugin.sessions().all()) {
            if (pg.ctx().session(s.player()) == null) continue;
            pg.seasons().sync(s);
            pg.achievements().evaluateStates(s, true);
        }
    }
}
