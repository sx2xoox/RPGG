package gg.resona.clazz.engine;

import gg.resona.combat.Combatant;
import gg.resona.combat.DamageType;
import gg.resona.combat.event.RpgDamageEvent;
import gg.resona.profile.PlayerSession;
import gg.resona.profile.SessionRegistry;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

/**
 * {@code guard} action: reduces damage a guarding player takes and triggers the counter
 * (public combat event only). DoT, environment and true damage pass through.
 */
public final class GuardListener implements Listener {

    private final SessionRegistry sessions;
    private final ActionExecutor exec;

    public GuardListener(SessionRegistry sessions, ActionExecutor exec) {
        this.sessions = sessions;
        this.exec = exec;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(RpgDamageEvent e) {
        DamageType type = e.request().type();
        if (type == DamageType.DOT || type == DamageType.ENVIRONMENT || type == DamageType.TRUE) return;
        if (!(e.request().target().entity() instanceof Player victim)) return;
        PlayerSession s = sessions.active(victim);
        if (s == null) return;
        Combatant attacker = e.request().attacker();
        LivingEntity source = attacker == null ? null : attacker.entity();
        double reduced = exec.guarded(s, source, e.amount());
        if (reduced != e.amount()) e.amount(reduced);
    }
}
