package gg.resona.item.model;

import gg.resona.stat.Stat;

import java.util.List;
import java.util.Map;
import java.util.NavigableMap;

/** Item set ({@code content/item_sets/*.yml}). {@code bonuses} maps required piece count to stats granted. */
public record ItemSetDef(String id, String name, List<String> flavor, List<String> pieces,
                         NavigableMap<Integer, Map<Stat, Double>> bonuses) {
}
