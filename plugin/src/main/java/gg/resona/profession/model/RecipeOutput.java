package gg.resona.profession.model;

/**
 * What a recipe makes: a fixed item ({@code item}, stackable or gear), or class-resolved gear ({@code gear} of a
 * {@code band}). Gear item level is the crafter's character level clamped to {@code [levelMin, levelMax]}.
 */
public record RecipeOutput(String item, GearKind gear, String band, int amount, int levelMin, int levelMax) {

    public boolean classGear() {
        return gear != null;
    }
}
