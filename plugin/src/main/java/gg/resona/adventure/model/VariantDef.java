package gg.resona.adventure.model;

/**
 * A monster variant ({@code content/mob_variants/*.yml}); the id is the variant's own mob definition id.
 *
 * @param base   mob it can replace at a natural spawn
 * @param chance per spawn of the base mob
 * @param glow   glow outline colour (NamedTextColor name) or null
 */
public record VariantDef(String id, String base, Kind kind, double chance, String glow, Announce announce) {

    public enum Kind { COLOUR, EMPOWERED }

    public enum Announce { NONE, LOCAL, SERVER }
}
