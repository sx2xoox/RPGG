package gg.resona.zone.event;

import gg.resona.zone.model.ZoneDef;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * A player with a loaded character entered {@code zone} (fired after the zone's rules are applied). Not cancellable:
 * entry into forbidden zones is prevented by the zone rules before this point.
 */
public final class ZoneEnterEvent extends Event {

    private static final HandlerList HANDLERS = new HandlerList();

    private final Player player;
    private final ZoneDef zone;
    private final ZoneDef from;
    private final boolean firstVisit;

    public ZoneEnterEvent(Player player, ZoneDef zone, @Nullable ZoneDef from, boolean firstVisit) {
        this.player = player;
        this.zone = zone;
        this.from = from;
        this.firstVisit = firstVisit;
    }

    public Player player() {
        return player;
    }

    public ZoneDef zone() {
        return zone;
    }

    /** Zone the player came from, or null (login, character load, teleport from nowhere). */
    public @Nullable ZoneDef from() {
        return from;
    }

    /** True when this character had never been in the zone before (discovery). */
    public boolean firstVisit() {
        return firstVisit;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
