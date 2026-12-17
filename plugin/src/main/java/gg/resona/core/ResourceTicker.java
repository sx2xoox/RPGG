package gg.resona.core;

import gg.resona.ResonaPlugin;
import gg.resona.profile.PlayerSession;
import gg.resona.profile.SessionRegistry;
import gg.resona.stat.Stat;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;

/**
 * Per-tick core upkeep: batched stat recomputation, health/mana regeneration and mirroring the real
 * health pool onto vanilla health (20 half-hearts scale) so vanilla effects (hurt tilt, death screen)
 * behave naturally. Vanilla health is never the source of truth.
 */
public final class ResourceTicker implements Runnable {

    private final ResonaPlugin plugin;
    private final SessionRegistry sessions;
    private int tick;

    public ResourceTicker(ResonaPlugin plugin, SessionRegistry sessions) {
        this.plugin = plugin;
        this.sessions = sessions;
    }

    @Override
    public void run() {
        tick++;
        plugin.stats().flush();
        boolean regenTick = tick % 10 == 0; // every 0.5s
        for (PlayerSession s : sessions.all()) {
            if (!s.hasCharacter()) continue;
            Player p = s.player();
            if (p.isDead()) continue;
            if (regenTick && !s.isDead()) {
                double hpRegen = s.stat(Stat.HEALTH_REGEN) * (s.inCombat() ? 0.2 : 1.0) * 0.5;
                s.setHealth(s.health() + hpRegen);
                s.setMana(s.mana() + s.stat(Stat.MANA_REGEN) * 0.5);
            }
            syncVanillaHealth(p, s);
            if (p.getFoodLevel() < 20) p.setFoodLevel(20);
            if (p.getSaturation() < 5) p.setSaturation(5);
        }
    }

    public static void syncVanillaHealth(Player p, PlayerSession s) {
        AttributeInstance max = p.getAttribute(Attribute.MAX_HEALTH);
        if (max != null && max.getBaseValue() != 20) max.setBaseValue(20);
        double frac = s.health() / s.maxHealth();
        double target = s.isDead() ? 0 : Math.max(0.5, Math.ceil(frac * 40) / 2.0);
        target = Math.min(20, target);
        if (!s.isDead() && Math.abs(p.getHealth() - target) > 0.01) p.setHealth(target);
    }
}
