package gg.resona.combat;

import gg.resona.core.balance.Balance.MobRank;
import gg.resona.stat.StatSheet;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.LivingEntity;

import java.util.UUID;

/**
 * Anything that can deal or take RPG damage. Players are wrapped by the combat module; other modules
 * (mob, dungeon) supply combatants for their entities through a {@link CombatantResolver}. The health
 * pool returned here is the real one: vanilla entity health is only a display proxy.
 *
 * <p>Implementations are main-thread only and must be cheap: the pipeline calls these methods on
 * every hit.
 */
public interface Combatant {

    /** The backing entity. Only {@link #isSnapshot() snapshots} may return null (source no longer loaded). */
    LivingEntity entity();

    /** Stable id of the entity this combatant represents. */
    UUID uuid();

    int level();

    /** Final stats. Callers must not mutate the returned sheet. */
    StatSheet stats();

    double health();

    double maxHealth();

    /** Sets the pool (clamped by the implementation to [0, max]). Never kills; death is handled by the pipeline. */
    void setHealth(double value);

    boolean isPlayer();

    MobRank rank();

    /** Element this combatant takes extra damage from, or null. */
    default Element weakness() {
        return null;
    }

    /** Share of an element's damage this combatant takes (0.75 = a quarter less), before weakness. */
    default double elementTaken(Element e) {
        return 1;
    }

    /** Value of the attacker's main stat used for the {@code 1 + main × 0.004} multiplier. */
    default double mainStatValue() {
        return 0;
    }

    /**
     * Fraction (0..1) by which control effects (stun, freeze) are shortened. 1 = immune.
     * Defaults by rank so bosses cannot be chain-stunned.
     */
    default double controlResistance() {
        return switch (rank()) {
            case NORMAL -> 0;
            case ELITE -> 0.25;
            case CHAMPION -> 0.5;
            case BOSS, WORLD_BOSS -> 1.0;
        };
    }

    /** Name for death messages and logs. */
    default Component displayName() {
        LivingEntity e = entity();
        return e == null ? Component.text("?") : e.name();
    }

    /**
     * Type key for activity context and analytics: {@code player}, a mob definition id, or
     * {@code vanilla:<entity_type>} for unmanaged entities.
     */
    String typeId();

    /** Immutable stat snapshot (projectiles in flight, damage over time) instead of a live entity. */
    default boolean isSnapshot() {
        return false;
    }

    /** Training dummies and similar targets: no contribution tracking, never die. */
    default boolean isDummy() {
        return false;
    }

    default boolean isAlive() {
        LivingEntity e = entity();
        return health() > 0 && e != null && e.isValid();
    }
}
