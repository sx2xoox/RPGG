package gg.resona.core.event;

import gg.resona.profile.PlayerSession;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

/** Fired after a character's level (or paragon level when {@code paragon}) increased. */
public final class LevelUpEvent extends Event {
    private static final HandlerList HANDLERS = new HandlerList();
    private final PlayerSession session;
    private final int oldLevel;
    private final int newLevel;
    private final boolean paragon;

    public LevelUpEvent(PlayerSession session, int oldLevel, int newLevel, boolean paragon) {
        this.session = session;
        this.oldLevel = oldLevel;
        this.newLevel = newLevel;
        this.paragon = paragon;
    }

    public PlayerSession session() {
        return session;
    }

    public int oldLevel() {
        return oldLevel;
    }

    public int newLevel() {
        return newLevel;
    }

    public boolean paragon() {
        return paragon;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
