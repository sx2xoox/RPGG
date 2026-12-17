package gg.resona.combat.display;

import gg.resona.combat.CombatService;
import gg.resona.combat.engine.CombatConfig;
import gg.resona.combat.engine.CombatState;
import gg.resona.profile.PlayerSession;
import gg.resona.profile.SessionRegistry;
import net.kyori.adventure.sound.Sound;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.WorldBorder;
import org.bukkit.entity.Player;

/**
 * Low-health feedback: a heartbeat every 2 s (1 s when critical) and a red screen tint produced by a
 * per-player virtual world border whose warning distance exceeds the player's distance to it. The
 * tint strength follows the health fraction. Runs every 10 ticks over online sessions only.
 */
public final class LowHealthFeedback {

    /** Half the virtual border size: the player is always ~this far from the border. */
    private static final double HALF_SIZE = 10_000;
    private static final int PERIOD = 10;

    private final CombatService service;
    private final SessionRegistry sessions;

    public LowHealthFeedback(CombatService service, SessionRegistry sessions) {
        this.service = service;
        this.sessions = sessions;
    }

    /** Called every {@value #PERIOD} ticks. */
    public void tick() {
        CombatConfig cfg = service.config();
        for (PlayerSession s : sessions.all()) {
            if (!s.hasCharacter()) continue;
            Player p = s.player();
            CombatState st = service.state(s);
            double frac = s.health() / s.maxHealth();
            boolean low = !p.isDead() && !s.isDead() && frac < cfg.lowHealthThreshold() && service.settings(p).lowHealthEffects;
            if (!low) {
                if (st.tintActive) clear(p, st);
                continue;
            }
            double t = 1 - frac / Math.max(1e-6, cfg.lowHealthThreshold());
            double tint = cfg.lowHealthTintMin() + (cfg.lowHealthTintMax() - cfg.lowHealthTintMin()) * Math.clamp(t, 0, 1);
            st.tintRefreshIn -= PERIOD;
            if (!st.tintActive || Math.abs(tint - st.tintApplied) > 0.04 || st.tintRefreshIn <= 0) {
                applyTint(p, tint);
                st.tintActive = true;
                st.tintApplied = tint;
                st.tintRefreshIn = 40;
            }
            st.heartbeatIn -= PERIOD;
            if (st.heartbeatIn <= 0) {
                boolean critical = frac < cfg.lowHealthCritical();
                p.playSound(Sound.sound(org.bukkit.Sound.ENTITY_WARDEN_HEARTBEAT, Sound.Source.PLAYER,
                        critical ? 0.9f : 0.6f, critical ? 1.15f : 1.0f), Sound.Emitter.self());
                st.heartbeatIn = critical ? 20 : 40;
            }
        }
    }

    private static void applyTint(Player p, double tint) {
        WorldBorder b = Bukkit.createWorldBorder();
        Location l = p.getLocation();
        double max = b.getMaxCenterCoordinate();
        b.setCenter(Math.clamp(l.getX(), -max, max), Math.clamp(l.getZ(), -max, max));
        b.setSize(HALF_SIZE * 2);
        b.setDamageAmount(0);
        b.setDamageBuffer(HALF_SIZE * 2);
        b.setWarningTimeTicks(0);
        // Client tint = 1 - distance / warningDistance, with distance ≈ HALF_SIZE.
        b.setWarningDistance((int) Math.ceil(HALF_SIZE / (1 - Math.clamp(tint, 0, 0.95))));
        p.setWorldBorder(b);
    }

    /** Removes the tint (healed, death, setting turned off). */
    public void clear(Player p, CombatState st) {
        if (st.tintActive && p.isOnline()) p.setWorldBorder(null);
        st.tintActive = false;
        st.tintApplied = 0;
        st.heartbeatIn = 0;
        st.tintRefreshIn = 0;
    }
}
