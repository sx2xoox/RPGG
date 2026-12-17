package gg.resona.profession.model;

import java.util.List;

/**
 * One crafting recipe ({@code content/recipes}).
 *
 * @param category grouping in the crafting menu (sorted by level inside it)
 * @param seconds  craft time per unit
 */
public record RecipeDef(String id, Profession profession, String category, int level, double seconds, int xp,
                        List<Ingredient> ingredients, RecipeOutput output, String name) {

    public static final int MAX_INGREDIENTS = 6;

    public RecipeDef {
        ingredients = List.copyOf(ingredients);
    }
}
