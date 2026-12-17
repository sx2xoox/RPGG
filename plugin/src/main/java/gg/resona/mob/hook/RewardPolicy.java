package gg.resona.mob.hook;

import org.bukkit.entity.Player;

import java.util.List;

/**
 * Decides who shares a mob kill and the XP fraction each receives. The default credits the killing blow plus
 * every player at or above the contribution threshold with full XP each. The party module can register a policy
 * that adds nearby party members and splits XP.
 */
public interface RewardPolicy {

    record Share(Player player, double xpFactor, boolean loot) {
    }

    /** @param credited players who earned credit by contribution (killer first), all online with a character */
    List<Share> recipients(Player killer, List<Player> credited);
}
