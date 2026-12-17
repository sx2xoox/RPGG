package gg.resona.profile;

import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Fired on join (main thread) after the account is attached. When {@code needsCharacter} is true the
 * player has no active character and the character selection/creation flow must be opened by
 * whichever module owns it (class module). The player is held in limbo until a character loads.
 */
public final class AccountReadyEvent extends Event {
    private static final HandlerList HANDLERS = new HandlerList();
    private final PlayerSession session;
    private final List<CharacterSummary> characters;
    private final boolean needsCharacter;

    public AccountReadyEvent(PlayerSession session, List<CharacterSummary> characters, boolean needsCharacter) {
        this.session = session;
        this.characters = List.copyOf(characters);
        this.needsCharacter = needsCharacter;
    }

    public PlayerSession session() {
        return session;
    }

    public List<CharacterSummary> characters() {
        return characters;
    }

    public boolean needsCharacter() {
        return needsCharacter;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
