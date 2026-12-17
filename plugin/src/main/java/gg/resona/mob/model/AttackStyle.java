package gg.resona.mob.model;

/**
 * Basic attack of a mob.
 * <ul>
 *   <li>{@code MELEE}: vanilla melee AI where the entity type has one, otherwise the brain paths to the target
 *       and strikes in reach.</li>
 *   <li>{@code RANGED}: vanilla bow/crossbow AI where available, otherwise the brain keeps distance and fires arrows.</li>
 *   <li>{@code CASTER}: the brain keeps distance and casts elemental orbs.</li>
 * </ul>
 * Damage of every basic attack comes from the mob's stat sheet through the combat damage engine.
 */
public enum AttackStyle {
    MELEE, RANGED, CASTER
}
