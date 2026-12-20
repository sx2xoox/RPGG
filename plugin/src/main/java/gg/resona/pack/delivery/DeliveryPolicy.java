package gg.resona.pack.delivery;

import gg.resona.pack.PackState;
import net.kyori.adventure.resource.ResourcePackStatus;

/**
 * Maps a client's resource-pack answer to the new {@link PackState} and what the server does about it.
 *
 * <ul>
 *   <li>ACCEPTED / DOWNLOADED: progress only.</li>
 *   <li>SUCCESSFULLY_LOADED: loaded.</li>
 *   <li>DECLINED: strict enforcement disconnects. FAILED_DOWNLOAD / INVALID_URL / timeout are network or
 *       server-side failures, not a player choice: with {@code downloadFailureSoft} (the default) the player
 *       is let in with a notice, so a manually installed pack still works when the pack port is unreachable.</li>
 *   <li>FAILED_RELOAD: the client downloaded the pack but could not apply it. That is a defect of the pack, not a
 *       player choice, so nobody is disconnected for it (it would lock everyone out); the player is told.</li>
 *   <li>DISCARDED: the client dropped this offer because a newer one replaced it. Ignored.</li>
 * </ul>
 */
public final class DeliveryPolicy {

    public enum Reaction {
        /** Record the state, nothing else. */
        PROGRESS,
        /** Pack applied. */
        LOADED,
        /** Disconnect with {@link Decision#reason()}. */
        DISCONNECT,
        /** Keep the player, tell them with {@link Decision#reason()}. */
        NOTIFY,
        /** Not about the current offer; change nothing. */
        IGNORE
    }

    /** {@code reason}: lang key suffix ({@code pack.kick.<reason>}, {@code pack.notice.<reason>}), null when none. */
    public record Decision(PackState state, Reaction reaction, String reason) {
    }

    private DeliveryPolicy() {
    }

    public static Decision decide(ResourcePackStatus status, boolean enforce) {
        return decide(status, enforce, true);
    }

    public static Decision decide(ResourcePackStatus status, boolean enforce, boolean downloadFailureSoft) {
        boolean failureEnforce = enforce && !downloadFailureSoft;
        return switch (status) {
            case ACCEPTED -> new Decision(PackState.ACCEPTED, Reaction.PROGRESS, null);
            case DOWNLOADED -> new Decision(PackState.DOWNLOADED, Reaction.PROGRESS, null);
            case SUCCESSFULLY_LOADED -> new Decision(PackState.LOADED, Reaction.LOADED, null);
            case DECLINED -> rejected(PackState.DECLINED, "declined", enforce);
            case FAILED_DOWNLOAD -> rejected(PackState.FAILED, "failed_download", failureEnforce);
            case INVALID_URL -> rejected(PackState.FAILED, "invalid_url", failureEnforce);
            case FAILED_RELOAD -> new Decision(PackState.FAILED, Reaction.NOTIFY, "failed_reload");
            case DISCARDED -> new Decision(null, Reaction.IGNORE, null);
        };
    }

    /** Outcome when the client never answered within the timeout. */
    public static Decision timeout(boolean enforce) {
        return timeout(enforce, true);
    }

    public static Decision timeout(boolean enforce, boolean downloadFailureSoft) {
        return rejected(PackState.FAILED, "timeout", enforce && !downloadFailureSoft);
    }

    private static Decision rejected(PackState state, String reason, boolean enforce) {
        return new Decision(state, enforce ? Reaction.DISCONNECT : Reaction.NOTIFY, reason);
    }

    /** Bukkit status name to the Adventure enum (the constants share names). */
    public static ResourcePackStatus fromBukkit(org.bukkit.event.player.PlayerResourcePackStatusEvent.Status s) {
        return ResourcePackStatus.valueOf(s.name());
    }

    /** Adventure status to the Bukkit enum, for re-announcing configuration-phase results. */
    public static org.bukkit.event.player.PlayerResourcePackStatusEvent.Status toBukkit(ResourcePackStatus s) {
        return org.bukkit.event.player.PlayerResourcePackStatusEvent.Status.valueOf(s.name());
    }
}
