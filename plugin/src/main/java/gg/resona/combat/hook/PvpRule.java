package gg.resona.combat.hook;

import org.bukkit.entity.Player;

/**
 * Decides whether {@code attacker} may harm {@code victim}. PvP is allowed only when at least one rule
 * is registered and every registered rule allows it (zone allows it, party module does not veto, ...).
 */
@FunctionalInterface
public interface PvpRule {
    boolean allows(Player attacker, Player victim);
}
