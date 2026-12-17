package gg.resona.mob.model;

/**
 * One equipment slot of a mob. Exactly one source:
 * <ul>
 *   <li>{@code material} only: a vanilla item ({@code iron_sword})</li>
 *   <li>{@code model} + {@code material}: the vanilla carrier with {@code item_model resona:<model>} (falls back to the
 *       plain carrier while the model is not in the resource pack)</li>
 *   <li>{@code item}: a custom item definition from the item module</li>
 * </ul>
 * {@code dye} is an RGB color for dyeable leather pieces (or -1).
 */
public record EquipSpec(String material, String model, String item, int dye) {
}
