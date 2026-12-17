package gg.resona.item.loot;

import java.util.random.RandomGenerator;

/**
 * Input of a loot roll.
 *
 * @param level    source level (mob level, rift item level); gear item level derives from it
 * @param itemFind looter's ITEM_FIND stat (fraction); raises rarity odds up to the cap
 * @param classId  looter's class for class conditions and smart loot (may be null)
 */
public record LootContext(int level, double itemFind, String classId, RandomGenerator rng) {
}
