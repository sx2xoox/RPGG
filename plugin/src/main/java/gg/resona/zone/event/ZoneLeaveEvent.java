package gg.resona.zone.event;

import gg.resona.zone.model.ZoneDef;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** A player left {@code zone}; fired before the matching {@link ZoneEnterEvent} and on logout/character unload. */
public final class ZoneLeaveEvent extends Event {

    private static final HandlerList HANDLERS = new HandlerList();

    private final Player player;
    private final ZoneDef zone;
    private final ZoneDef to;

    public ZoneLeaveEvent(Player player, ZoneDef zone, @Nullable ZoneDef to) {
        this.player = player;
        this.zone = zone;
        this.to = to;
    }

    public Player player() {
        return player;
    }

    public ZoneDef zone() {
        return zone;
    }

    /** Zone being entered, or null (logout, character switch, no zone at the destination). */
    public @Nullable ZoneDef to() {
        return to;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
