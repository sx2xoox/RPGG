package gg.resona.quest.api;

import org.bukkit.entity.Player;

import java.util.Collection;

/**
 * Party membership for shared kill objectives. Registered by the social module through
 * {@code QuestService.setPartyHook}. Main thread.
 */
@FunctionalInterface
public interface PartyHook {

    /** Online party members of the player (the player may be included; the quest module filters distance). */
    Collection<Player> members(Player player);
}
