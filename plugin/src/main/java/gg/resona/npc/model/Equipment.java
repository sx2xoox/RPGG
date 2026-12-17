package gg.resona.npc.model;

/**
 * One piece an NPC wears or holds.
 *
 * @param kind  {@code ITEM}: custom item definition id (item module); {@code MODEL}: resource-pack item model shown
 *              on a plain carrier; {@code MATERIAL}: vanilla item
 * @param value item id, model id ({@code resona:<value>}) or material name
 */
public record Equipment(Kind kind, String value) {

    public enum Kind { ITEM, MODEL, MATERIAL }

    /** Mannequin equipment slots. */
    public enum Slot { MAIN_HAND, OFF_HAND, HEAD, CHEST, LEGS, FEET }
}
