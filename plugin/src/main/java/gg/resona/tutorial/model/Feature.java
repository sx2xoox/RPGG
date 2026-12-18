package gg.resona.tutorial.model;

/** Optional modules an objective depends on. Objectives whose features are missing are dropped from the plan. */
public enum Feature {
    /** npc: NPC locations and conversations (TALK). */
    NPC,
    /** zone: zones, anchors (REACH, departure). */
    ZONE,
    /** zone waystones. */
    WAYSTONE,
    /** combat: training dummies and damage events. */
    COMBAT,
    /** clazz: class info, stance and skills. */
    CLASS,
    /** mob: the scripted training construct. */
    MOB,
    /** item: accessories and reward items. */
    ITEM,
    /** quest: the first main quest. */
    QUEST
}
