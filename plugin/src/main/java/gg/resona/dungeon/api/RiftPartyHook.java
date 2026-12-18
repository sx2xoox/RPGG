package gg.resona.dungeon.api;

import org.bukkit.entity.Player;

import java.util.Collection;
import java.util.List;

/**
 * Party lookup used by the rift gate. The social module registers one through {@link gg.resona.dungeon.RiftService#partyHook}.
 * Without a hook every player enters alone.
 */
public interface RiftPartyHook {

    RiftPartyHook SOLO = player -> List.of(player);

    /** Online party members including {@code player}; just the player when not in a party. */
    Collection<Player> members(Player player);

    /** Whether the player may open a rift for the party (leader only by default parties). */
    default boolean canOpen(Player player) {
        return true;
    }
}
