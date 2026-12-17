package gg.resona.mob.model;

import org.bukkit.Particle;

/** A data-less particle burst. */
public record ParticleSpec(Particle particle, int count, double spread, double speed) {
}
