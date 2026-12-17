package gg.resona.combat.event;

import gg.resona.combat.DamageRequest;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

/**
 * Fired on the main thread after damage has been computed (dodge already rolled, so never fired for a
 * dodged hit) and before it is applied. Listeners (item procs, passives, boss phases) may change the
 * final amount or cancel. Shields absorb after this event.
 */
public final class RpgDamageEvent extends Event implements Cancellable {
    private static final HandlerList HANDLERS = new HandlerList();

    private final DamageRequest request;
    private final boolean crit;
    private double amount;
    private boolean cancelled;

    public RpgDamageEvent(DamageRequest request, double amount, boolean crit) {
        this.request = request;
        this.amount = amount;
        this.crit = crit;
    }

    public DamageRequest request() {
        return request;
    }

    public boolean crit() {
        return crit;
    }

    public double amount() {
        return amount;
    }

    public void amount(double value) {
        this.amount = Double.isFinite(value) ? Math.max(0, value) : 0;
    }

    @Override
    public boolean isCancelled() {
        return cancelled;
    }

    @Override
    public void setCancelled(boolean cancel) {
        this.cancelled = cancel;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
