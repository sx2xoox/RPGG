package gg.resona.zone.model;

/**
 * A sound to play. {@code key} is a namespaced sound event ({@code minecraft:music.overworld.meadow}),
 * {@code category} an Adventure source name (master, music, ambient, ...), {@code interval} seconds between
 * repeats while the player stays (0 = once).
 */
public record SoundCue(String key, String category, float volume, float pitch, int interval) {
}
