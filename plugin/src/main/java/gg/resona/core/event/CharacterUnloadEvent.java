package gg.resona.core.event;

import gg.resona.profile.PlayerSession;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

/**
 * Fired on the main thread right before a character is saved and detached (quit, character switch,
 * shutdown). Modules must write any runtime state into the character's data here and must release
 * per-player runtime resources (boss bars, displays, instance membership).
 */
public final class CharacterUnloadEvent extends Event {
    public enum Reason { QUIT, SWITCH, SHUTDOWN }

    private static final HandlerList HANDLERS = new HandlerList();
    private final PlayerSession session;
    private final Reason reason;

    public CharacterUnloadEvent(PlayerSession session, Reason reason) {
        this.session = session;
        this.reason = reason;
    }

    public PlayerSession session() {
        return session;
    }

    public Reason reason() {
        return reason;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
