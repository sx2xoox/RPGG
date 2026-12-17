package gg.resona.item.model;

/** A rolled affix on an item instance. Percent stats are fractions. */
public record AffixRoll(String affixId, int tier, double value) {
}
