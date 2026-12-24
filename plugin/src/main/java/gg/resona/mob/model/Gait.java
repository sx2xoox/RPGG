package gg.resona.mob.model;

/**
 * How a mob moves ({@code move:} in {@code content/mobs/*.yml}, docs/modules/mob.md). The carrier entity has no vanilla
 * goals at all: {@link gg.resona.mob.runtime.Locomotion} moves it in this style and
 * {@link gg.resona.mob.body.BodyPose} moves its body to match.
 */
public enum Gait {
    /** People: walks up, then shifts its footing around the opponent between blows. */
    STRIDE,
    /** Golems and giants: heavy steps, slow turns. */
    LUMBER,
    /** Giants without legs: drift a hand above the floor, slow and level, robes and chains always swaying. */
    GLIDE,
    /** Rats and beetles: short dashes with stops, never in a straight line. */
    SCURRY,
    /** Spiders and scorpions: closes in sideways, switching sides. */
    SKITTER,
    /** Wolves and jackals: circles just out of reach, then springs in. */
    PROWL,
    /** Boars, goats, bears: starts slow and gathers speed in a straight run. */
    BARGE,
    /** Oozes, worms, tendrils: contracts and stretches along the ground; never hops. */
    SURGE,
    /** Toads: sits, then crosses the distance in long low leaps. */
    LEAP,
    /** Wisps, wraiths, whirlwinds: floats above the ground and drifts around the opponent. */
    HOVER,
    /** Birds and gargoyles: wide turns in the air, a marked stoop, then a climb back. */
    SOAR;

    public boolean flies() {
        return this == HOVER || this == SOAR;
    }
}
