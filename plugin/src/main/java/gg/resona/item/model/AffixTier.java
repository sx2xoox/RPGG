package gg.resona.item.model;

/** One value band of an affix. {@code tier} is 1..5 (5 = strongest); available from {@code minItemLevel}. */
public record AffixTier(int tier, int minItemLevel, double min, double max) {
}
