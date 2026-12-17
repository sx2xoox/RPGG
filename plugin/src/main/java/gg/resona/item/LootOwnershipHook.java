package gg.resona.item;

import org.bukkit.entity.Player;

import java.util.UUID;

/**
 * Lets the social module share owned ground loot with party members. Called on the main thread on every
 * pickup attempt of an owned drop by a player other than the owner while the ownership window is active.
 */
@FunctionalInterface
public interface LootOwnershipHook {
    boolean canPickUp(UUID owner, Player picker);
}
