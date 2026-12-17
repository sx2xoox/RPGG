package gg.resona.mob;

import gg.resona.core.balance.Balance.MobRank;
import org.bukkit.entity.LivingEntity;

import java.util.List;

/**
 * Read-only snapshot of a live custom mob for other modules (quests, codex, HUD, dungeons).
 *
 * @param phase boss phase index (0-based), -1 for non-bosses
 */
public record MobView(LivingEntity entity, String mobId, String name, int level, MobRank rank, List<String> affixes,
                      double health, double maxHealth, String group, String zone, String tag, boolean minion,
                      int phase, boolean engaged) {
}
