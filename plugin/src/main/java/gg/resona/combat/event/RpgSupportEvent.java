package gg.resona.combat.event;

import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * Fired after a player helped another combatant: health restored by a heal, damage soaked by a shield the player put
 * up, or a beneficial status effect the player applied. Self-help is not reported. Listeners use it to credit support
 * play (world events, docs/modules/diversity_world.md §2.4); it changes nothing in combat. Main thread.
 *
 * @param amount health restored (HEAL) or damage absorbed (SHIELD); 0 for BUFF
 */
public final class RpgSupportEvent extends Event {

    public enum Kind { HEAL, SHIELD, BUFF }

    private static final HandlerList HANDLERS = new HandlerList();
    private final Kind kind;
    private final UUID source;
    private final UUID target;
    private final double amount;
    private final String effect;

    public RpgSupportEvent(Kind kind, UUID source, UUID target, double amount, String effect) {
        this.kind = kind;
        this.source = source;
        this.target = target;
        this.amount = amount;
        this.effect = effect;
    }

    public Kind kind() {
        return kind;
    }

    /** The helping player. */
    public UUID source() {
        return source;
    }

    /** The helped combatant (player, pet or NPC ally). */
    public UUID target() {
        return target;
    }

    public double amount() {
        return amount;
    }

    /** Status effect id (SHIELD, BUFF) or null. */
    public String effect() {
        return effect;
    }

    /** Fires the event when there is a listener and the help went from a player to someone else. */
    public static void fire(Kind kind, UUID source, UUID target, double amount, String effect) {
        if (source == null || target == null || source.equals(target) || HANDLERS.getRegisteredListeners().length == 0) return;
        if (kind != Kind.BUFF && !(amount > 0)) return;
        new RpgSupportEvent(kind, source, target, amount, effect).callEvent();
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
