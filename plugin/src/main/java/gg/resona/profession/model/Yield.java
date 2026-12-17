package gg.resona.profession.model;

import java.util.List;

/**
 * One gather yield line, rolled independently. {@code items} holds one id, or several of which one is picked
 * uniformly (rough gems). {@code rare} lines scale with the rare-find perk instead of the double-yield perk.
 */
public record Yield(List<String> items, int min, int max, double chance, boolean rare) {

    public Yield {
        items = List.copyOf(items);
    }
}
