package gg.resona.dungeon.content;

/** One effect of a weekly rift modifier. Several effects may share a modifier. */
public sealed interface ModifierEffect {

    /** Enemy health multiplier. */
    record MobHealth(double multiplier) implements ModifierEffect {
    }

    /** Enemy damage multiplier. */
    record MobDamage(double multiplier) implements ModifierEffect {
    }

    /** Multiplier of damage enemies take (below 1 = tougher skin). */
    record MobDamageTaken(double multiplier) implements ModifierEffect {
    }

    /** Extra movement speed fraction for enemies. */
    record MobSpeed(double bonus) implements ModifierEffect {
    }

    /** Fixed mob affix applied to normal enemies with the given chance. */
    record MobAffix(String affix, double chance) implements ModifierEffect {
    }

    /** Multiplier of healing players receive or deal (skills, regeneration). */
    record PlayerHealing(double multiplier) implements ModifierEffect {
    }

    /**
     * Burning ground under fighting players.
     *
     * @param intervalTicks  ticks between eruptions in a fighting room
     * @param telegraphTicks warning time before the fire lights
     * @param durationTicks  how long the fire burns
     * @param radius         fire radius in blocks
     * @param damage         fraction of max health per second while standing in it
     */
    record FireZones(int intervalTicks, int telegraphTicks, int durationTicks, double radius, double damage)
            implements ModifierEffect {
    }
}
