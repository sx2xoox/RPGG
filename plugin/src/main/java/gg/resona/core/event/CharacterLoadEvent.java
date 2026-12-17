package gg.resona.core.event;

import gg.resona.profile.PlayerSession;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

/**
 * Fired on the main thread after a character has been loaded and applied to the player
 * (inventory, location, stats). {@code firstTime} is true for a freshly created character.
 */
public final class CharacterLoadEvent extends Event {
    private static final HandlerList HANDLERS = new HandlerList();
    private final PlayerSession session;
    private final boolean firstTime;

    public CharacterLoadEvent(PlayerSession session, boolean firstTime) {
        this.session = session;
        this.firstTime = firstTime;
    }

    public PlayerSession session() {
        return session;
    }

    public boolean firstTime() {
        return firstTime;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
