package gg.resona.combat.event;

import gg.resona.combat.Combatant;
import gg.resona.combat.Contributions;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

/**
 * A non-player combatant was killed and a player is credited. Fired once, after the owning resolver's
 * {@code onDeath} and before the entity is removed. Loot, XP, quest and codex logic listen here (or to
 * the mob module's activity events derived from it).
 */
public final class CombatKillEvent extends Event {
    private static final HandlerList HANDLERS = new HandlerList();
    private final Combatant victim;
    private final Player killer;
    private final Contributions contributions;
    private final Location location;

    public CombatKillEvent(Combatant victim, Player killer, Contributions contributions, Location location) {
        this.victim = victim;
        this.killer = killer;
        this.contributions = contributions;
        this.location = location;
    }

    public Combatant victim() {
        return victim;
    }

    public Player killer() {
        return killer;
    }

    public Contributions contributions() {
        return contributions;
    }

    /** Where the victim died (copy). */
    public Location location() {
        return location.clone();
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
