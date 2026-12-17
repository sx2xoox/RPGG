package gg.resona.mob.model;

/** Status effect applied on hit (combat module effect id). {@code ticks} 0 = definition default. */
public record EffectSpec(String id, int ticks, int stacks, double chance) {
}
