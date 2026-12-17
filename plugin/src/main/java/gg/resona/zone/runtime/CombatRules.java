package gg.resona.zone.runtime;

import gg.resona.combat.Combatant;
import gg.resona.combat.DamageRequest;
import gg.resona.combat.DamageType;
import gg.resona.combat.event.RpgDamageEvent;
import gg.resona.zone.ZoneService;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;

/** Zone fall-damage multiplier. Zero cancels the vanilla event before the combat pipeline converts it. */
public final class CombatRules implements Listener {

    private final ZoneService zones;

    public CombatRules(ZoneService zones) {
        this.zones = zones;
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onVanillaFall(EntityDamageEvent e) {
        if (e.getCause() != EntityDamageEvent.DamageCause.FALL || !(e.getEntity() instanceof Player p)) return;
        if (zones.rules(p.getLocation()).fallDamage() <= 0) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFall(RpgDamageEvent e) {
        DamageRequest r = e.request();
        if (r.type() != DamageType.ENVIRONMENT || !"fall".equals(r.environmentCause())) return;
        Combatant t = r.target();
        if (t == null || !t.isPlayer() || t.entity() == null) return;
        double m = zones.rules(t.entity().getLocation()).fallDamage();
        if (m <= 0) e.setCancelled(true);
        else if (Math.abs(m - 1) > 1e-9) e.amount(e.amount() * m);
    }
}
