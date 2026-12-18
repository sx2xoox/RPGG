package gg.resona.pack;

import net.kyori.adventure.resource.ResourcePackStatus;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Pack delivery state of one connection. Written from the configuration-phase thread and the main thread, so the
 * scalar fields are volatile; {@link #waiters} is main-thread only.
 */
final class Tracker {

    final UUID player;
    volatile PackState state = PackState.NONE;
    /** Id of the offer whose answers count (derived from the pack hash); answers about other ids are ignored. */
    volatile UUID offerId;
    volatile long sentAt;
    /** The current offer was made in game (timeouts are enforced by the main-thread sweep). */
    volatile boolean inGame;
    /** Final answer given during the configuration phase, re-announced as a Bukkit event after join. */
    volatile ResourcePackStatus configOutcome;
    /** Soft-mode notice to show once the player is in the world ({@code pack.notice.<reason>}). */
    volatile String pendingNotice;
    volatile long lastSelfResend;
    /** Reached the world (PlayerJoinEvent); trackers of connections that never join are dropped on close. */
    volatile boolean joined;
    /** A RESONA pack is applied on the client (stays true while an updated version downloads). */
    volatile boolean hadPack;
    /** A join-time offer is scheduled but not sent yet. */
    volatile boolean sendScheduled;
    final List<Consumer<PackState>> waiters = new ArrayList<>();

    Tracker(UUID player) {
        this.player = player;
    }

    void offered(UUID id, boolean inGame, long now) {
        this.offerId = id;
        this.inGame = inGame;
        this.sentAt = now;
        this.state = PackState.PENDING;
    }
}
