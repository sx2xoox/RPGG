package gg.resona.clazz.build;

import gg.resona.combat.Combatant;
import gg.resona.combat.DamageRequest;
import gg.resona.combat.event.CombatKillEvent;
import gg.resona.combat.event.RpgPostDamageEvent;
import gg.resona.profile.PlayerSession;
import gg.resona.profile.SessionRegistry;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Skill mastery (engraving unlock requirement): a kill counts for the skill that landed the last skill hit on
 * the victim within {@link #WINDOW_MS}, if the killer is that player and the victim is not far below the
 * killer's level, a dummy or a player. One entry per victim; stale entries are swept periodically.
 */
public final class MasteryTracker implements Listener {

    static final long WINDOW_MS = 6000;

    private record Hit(UUID player, String skill, long at) {
    }

    private final EngravingService service;
    private final SessionRegistry sessions;
    private final Map<UUID, Hit> last = new HashMap<>();

    public MasteryTracker(EngravingService service, SessionRegistry sessions) {
        this.service = service;
        this.sessions = sessions;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onHit(RpgPostDamageEvent e) {
        DamageRequest r = e.result().request();
        String skill = r.sourceSkill();
        if (skill == null || skill.isEmpty() || skill.indexOf(':') >= 0) return;
        Combatant atk = r.attacker();
        Combatant tgt = r.target();
        if (atk == null || tgt == null || !atk.isPlayer() || tgt.isPlayer() || tgt.isDummy()) return;
        last.put(tgt.uuid(), new Hit(atk.uuid(), skill, System.currentTimeMillis()));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onKill(CombatKillEvent e) {
        Combatant v = e.victim();
        if (v == null) return;
        Hit h = last.remove(v.uuid());
        Player killer = e.killer();
        if (h == null || killer == null || !killer.getUniqueId().equals(h.player())) return;
        if (System.currentTimeMillis() - h.at() > WINDOW_MS || v.isPlayer() || v.isDummy()) return;
        PlayerSession s = sessions.get(killer);
        if (s == null || !s.hasCharacter()) return;
        if (v.level() < s.level() - service.config().masteryLevelGap()) return;
        service.addMastery(s, h.skill(), 1);
    }

    /** Drops entries older than the window (call every few seconds). */
    public void sweep(long now) {
        for (Iterator<Hit> it = last.values().iterator(); it.hasNext(); ) if (now - it.next().at() > WINDOW_MS) it.remove();
    }
}
