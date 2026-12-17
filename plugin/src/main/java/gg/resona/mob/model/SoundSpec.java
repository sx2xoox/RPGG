package gg.resona.mob.model;

import net.kyori.adventure.key.Key;

/** A sound event key with volume and pitch. */
public record SoundSpec(Key key, float volume, float pitch) {
}
