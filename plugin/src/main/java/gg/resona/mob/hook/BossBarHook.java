package gg.resona.mob.hook;

import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

import java.util.Collection;
import java.util.UUID;

/**
 * Presentation of boss health. The default implementation shows an Adventure boss bar; the HUD module may register
 * its own (glyph HUD line) through {@code MobService.bossBarHook}. Called on the main thread.
 */
public interface BossBarHook {

    /** Current boss state, recomputed when it changes. */
    record BossState(UUID boss, String mobId, Component name, int level, double health, double maxHealth,
                     double shield, int phase, int phases, double[] phaseMarks, boolean enraged, boolean invulnerable,
                     long enrageAtMillis) {
        public double fraction() {
            return maxHealth <= 0 ? 0 : Math.clamp(health / maxHealth, 0, 1);
        }
    }

    /** Shows/updates the bar for exactly {@code viewers}; viewers no longer in the set must be hidden. */
    void update(BossState state, Collection<Player> viewers);

    /** The boss is gone (killed, reset, despawned): hide from everyone. */
    void remove(UUID boss);

    /** Module shutdown. */
    void clear();
}
