package gg.resona.core.event;

import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

import java.util.Map;

/**
 * The ecosystem hub event. Fired on the main thread after the action has been fully applied.
 * Consumers must not cancel or mutate the action; this is a notification.
 */
public final class RpgActivityEvent extends Event {

    private static final HandlerList HANDLERS = new HandlerList();

    private final Player player;
    private final Activity activity;
    private final String key;
    private final long amount;
    private final Map<String, String> context;

    public RpgActivityEvent(Player player, Activity activity, String key, long amount, Map<String, String> context) {
        this.player = player;
        this.activity = activity;
        this.key = key;
        this.amount = amount;
        this.context = context == null ? Map.of() : Map.copyOf(context);
    }

    public static void fire(Player player, Activity activity, String key, long amount) {
        fire(player, activity, key, amount, Map.of());
    }

    public static void fire(Player player, Activity activity, String key, long amount, Map<String, String> context) {
        new RpgActivityEvent(player, activity, key, amount, context).callEvent();
    }

    public Player player() {
        return player;
    }

    public Activity activity() {
        return activity;
    }

    public String key() {
        return key;
    }

    public long amount() {
        return amount;
    }

    public Map<String, String> context() {
        return context;
    }

    public String context(String k, String def) {
        return context.getOrDefault(k, def);
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
