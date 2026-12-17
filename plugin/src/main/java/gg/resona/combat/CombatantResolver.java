package gg.resona.combat;

import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

/**
 * Supplies {@link Combatant}s for entities a module owns (custom mobs, bosses, summons). Resolvers are
 * queried in descending {@link #priority()} order on every hit; return null quickly for foreign
 * entities (check a PDC key or an identity map, never scan).
 */
public interface CombatantResolver {

    /** The combatant for {@code entity}, or null if this resolver does not own it. Must not create entities. */
    Combatant resolve(LivingEntity entity);

    /**
     * Called once when a combatant owned by this resolver reached 0 health, before the entity is
     * killed. {@code killer} is the attributed player (killing blow or, for orphaned damage over time,
     * the top contributor) or null for non-player kills.
     */
    default void onDeath(Combatant victim, Player killer, Contributions contributions) {
    }

    /** Called when one of this resolver's entities leaves the world (unload, despawn, removal). */
    default void onRemove(LivingEntity entity) {
    }

    default int priority() {
        return 0;
    }
}
