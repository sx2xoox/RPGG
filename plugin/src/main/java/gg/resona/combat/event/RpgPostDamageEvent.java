package gg.resona.combat.event;

import gg.resona.combat.DamageResult;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

/**
 * Fired after damage was applied (only for {@link DamageResult.Outcome#APPLIED} and
 * {@link DamageResult.Outcome#DODGED}). Listeners may deal further damage (procs); the engine limits
 * nesting depth to prevent infinite proc loops.
 */
public final class RpgPostDamageEvent extends Event {
    private static final HandlerList HANDLERS = new HandlerList();
    private final DamageResult result;

    public RpgPostDamageEvent(DamageResult result) {
        this.result = result;
    }

    public DamageResult result() {
        return result;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
