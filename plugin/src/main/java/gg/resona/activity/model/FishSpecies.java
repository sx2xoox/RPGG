package gg.resona.activity.model;

/**
 * Size table of one fish ({@code content/fish_records/*.yml}, key = fish item id).
 *
 * @param minCm  smallest catch
 * @param maxCm  largest possible catch (a server record approaches it)
 * @param rarity tournament score multiplier (1.0 common – 1.8 rare)
 */
public record FishSpecies(String id, double minCm, double maxCm, double rarity) {
}
