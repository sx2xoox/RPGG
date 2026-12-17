package gg.resona.profession.model;

import gg.resona.stat.Stat;

import java.util.Map;

/** A timed buff granted by using the item {@code id} ({@code content/buffs}). */
public record BuffDef(String id, BuffKind kind, int seconds, Map<Stat, Double> stats) {

    public BuffDef {
        stats = Map.copyOf(stats);
    }
}
