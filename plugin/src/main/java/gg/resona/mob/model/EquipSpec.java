package gg.resona.mob.model;

/**
 * One equipment slot of a mob. Exactly one source:
 * <ul>
 *   <li>{@code material} only: a vanilla item ({@code iron_sword})</li>
 *   <li>{@code model} + {@code material}: the vanilla carrier with {@code item_model resona:<model>} (falls back to the
 *       plain carrier while the model is not in the resource pack)</li>
 *   <li>{@code item}: a custom item definition from the item module</li>
 * </ul>
 * {@code dye} is an RGB color for dyeable leather pieces (or -1). {@code asset} names an equipment asset
 * ({@code resona:<asset>}, docs/modules/mob_bodies.md §4.1): the carrier is drawn with that asset's worn layers (body
 * shell, wolf coat) instead of its vanilla armor while the asset is in the resource pack.
 */
public record EquipSpec(String material, String model, String item, int dye, String asset) {

    public EquipSpec(String material, String model, String item, int dye) {
        this(material, model, item, dye, null);
    }
}
