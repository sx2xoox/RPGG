package gg.resona.profession.content;

import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentParser;
import gg.resona.profession.model.GearKind;
import gg.resona.profession.model.Ingredient;
import gg.resona.profession.model.Profession;
import gg.resona.profession.model.RecipeDef;
import gg.resona.profession.model.RecipeOutput;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * {@code content/recipes/*.yml}:
 * <pre>
 * smith_ingot_copper:
 *   profession: smithing
 *   category: material          # material | weapon | armor | accessory | potion | elixir | food | gem | forge | tool
 *   level: 1
 *   time: 3                     # seconds per unit
 *   xp: 40
 *   ingredients: {copper_ore: 3}
 *   output: {item: copper_ingot, amount: 1}
 *   # or class-resolved gear:
 *   # output: {gear: weapon_primary, band: fields, item_level: [1, 11]}
 * </pre>
 */
public final class RecipeParser implements ContentParser<RecipeDef> {

    public static final Set<String> CATEGORIES = Set.of("material", "weapon", "armor", "accessory", "potion", "elixir", "food",
            "gem", "forge", "tool");
    public static final List<String> CATEGORY_ORDER = List.of("material", "weapon", "armor", "accessory", "tool", "potion",
            "elixir", "food", "gem", "forge");

    @Override
    public RecipeDef parse(String id, ConfigurationSection s, ContentContext ctx) {
        Profession prof = Profession.parse(ctx.requireString(s, "profession"));
        if (prof == null || !prof.crafting()) {
            ctx.error(s, "profession", "expected smithing, alchemy, cooking or jewelcrafting");
            return null;
        }
        String category = ctx.string(s, "category", "material").trim().toLowerCase(Locale.ROOT);
        if (!CATEGORIES.contains(category)) ctx.error(s, "category", "unknown category '" + category + "' " + CATEGORY_ORDER);
        int level = ctx.requireInt(s, "level", 1, 100);
        double seconds = ctx.number(s, "time", 3);
        if (seconds < 0.5 || seconds > 60) ctx.error(s, "time", "must be 0.5..60 seconds");
        int xp = ctx.requireInt(s, "xp", 0, 1_000_000);

        List<Ingredient> ingredients = new ArrayList<>();
        ConfigurationSection is = ctx.section(s, "ingredients");
        if (is != null) {
            for (String item : is.getKeys(false)) {
                int amount = ctx.integer(is, item, 0);
                if (amount < 1 || amount > 640) {
                    ctx.error(is, item, "amount must be 1..640");
                    continue;
                }
                ingredients.add(new Ingredient(item, amount));
            }
        }
        if (ingredients.isEmpty()) ctx.error(s, "ingredients", "at least one ingredient is required");
        if (ingredients.size() > RecipeDef.MAX_INGREDIENTS) {
            ctx.error(s, "ingredients", "at most " + RecipeDef.MAX_INGREDIENTS + " ingredients (the crafting menu shows six)");
        }

        ConfigurationSection os = ctx.section(s, "output");
        if (os == null) {
            ctx.error(s, "output", "required");
            return null;
        }
        RecipeOutput output = output(os, ctx);
        if (output == null) return null;
        return new RecipeDef(id, prof, category, level, Math.max(0.5, seconds), xp, ingredients, output, s.getString("name"));
    }

    private static RecipeOutput output(ConfigurationSection os, ContentContext ctx) {
        String item = os.getString("item");
        String gearRaw = os.getString("gear");
        if ((item == null) == (gearRaw == null)) {
            ctx.error(os, "item", "set exactly one of item or gear");
            return null;
        }
        int amount = ctx.integer(os, "amount", 1);
        if (amount < 1 || amount > 64) {
            ctx.error(os, "amount", "must be 1..64");
            amount = 1;
        }
        int lo = 0, hi = 0;
        if (os.contains("item_level")) {
            List<Integer> range = os.getIntegerList("item_level");
            if (range.size() != 2 || range.get(0) < 1 || range.get(1) < range.get(0) || range.get(1) > 150) {
                ctx.error(os, "item_level", "expected [min, max] within 1..150");
            } else {
                lo = range.get(0);
                hi = range.get(1);
            }
        }
        if (gearRaw == null) return new RecipeOutput(item, null, null, amount, lo, hi);
        GearKind kind = ctx.enumValue(os, "gear", GearKind.class, null);
        if (kind == null) return null;
        String band = ctx.requireString(os, "band").trim().toLowerCase(Locale.ROOT);
        if (amount != 1) ctx.error(os, "amount", "gear is crafted one at a time");
        return new RecipeOutput(null, kind, band, 1, lo, hi);
    }
}
