package gg.resona.npc.hook;

import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * Opens a feature from a dialogue choice ({@code open: <name>}, e.g. {@code open: shop, id: outfitter}).
 * Registered with {@code DialogueService.registerAction(name, hook)} by the module that owns the feature (or, without
 * a hook, run through the core {@code ActionRegistry} prefix of the same name, as economy does for {@code shop}).
 * Runs on the main thread after the dialogue screen was closed for the player.
 */
public interface ActionHook {

    /**
     * Opens the feature. {@code back} reopens the conversation at the node the choice was on; pass it to
     * menus as their back button. Return false when the feature refused (the hook already told the player).
     */
    boolean open(Player player, NpcContext context, Map<String, String> args, Runnable back);

    /** Content check: null when the arguments are valid (shop id exists ...), otherwise the problem. */
    default @Nullable String validate(Map<String, String> args) {
        return null;
    }

    /** Requirement shown on a choice when the hook cannot open right now, null when it can. */
    default @Nullable net.kyori.adventure.text.Component unavailable(Player player, Map<String, String> args) {
        return null;
    }
}
