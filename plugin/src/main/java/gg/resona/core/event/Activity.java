package gg.resona.core.event;

/**
 * Activity types tracked by quests, bounties, achievements, codex, season journey and reputation.
 * Every module that performs one of these actions fires {@link RpgActivityEvent}; consumers never
 * listen to low-level Bukkit events for objective tracking.
 *
 * <p>{@code key} meaning per type is documented next to each constant.
 */
public enum Activity {
    /** key = mob definition id; amount = 1. context: "rank" (normal/elite/champion/boss/world_boss), "zone". */
    KILL,
    /** key = item definition id; amount = stack size gained (loot, quest reward, craft output). */
    COLLECT,
    /** key = recipe id; amount = crafted count. context: "profession", "quality". */
    CRAFT,
    /** key = gathering node id; amount = 1. context: "profession". */
    GATHER,
    /** key = npc id. */
    TALK,
    /** key = zone id (fired on entering a zone) or "poi:<id>" for points of interest. */
    REACH,
    /** key = interaction id (shrines, objects). */
    INTERACT,
    /** key = rift/dungeon id; amount = tier. context: "time_seconds", "party_size". */
    DUNGEON_CLEAR,
    /** key = class id; amount = new level. */
    LEVEL_UP,
    /** key = "paragon"; amount = new paragon level. */
    PARAGON_UP,
    /** key = item definition id; amount = new enhance level. context: "success". */
    ENHANCE,
    /** key = quest id. */
    QUEST_COMPLETE,
    /** key = skill id. */
    SKILL_CAST,
    /** key = "gold"/"shards"/...; amount = spent amount. */
    CURRENCY_SPEND,
    /** key = "gold"/"shards"/...; amount = earned amount. */
    CURRENCY_EARN,
    /** key = item definition id; amount = gold received. */
    MARKET_SELL,
    /** key = profession id; amount = new level. */
    PROFESSION_LEVEL,
    /** key = achievement id. */
    ACHIEVEMENT,
    /** key = "death"; context: "killer". */
    DEATH,
    /** key = world boss id; amount = contribution rank. */
    WORLD_BOSS,
    /** key = gem id; amount = resulting rank. */
    GEM_COMBINE,
    /** key = item definition id. */
    SALVAGE,
    /** key = specialization id; amount = 1. context: "class", "change" (true when replacing an earlier choice). */
    SPEC_CHOOSE,
    /** key = talent id; amount = 1. context: "class", "rank" (new rank), "tree" (class or the spec id). */
    TALENT_LEARN,
    /** key = item definition id; amount = items bought from a vendor. context: "shop", "currency", "price". */
    SHOP_BUY,
    /** key = item definition id (or "vanilla"); amount = items sold to a vendor. context: "shop", "gold". */
    SHOP_SELL,
    /** key = item definition id; amount = stack size bought on the market. context: "price". */
    MARKET_BUY,
    /**
     * key = tutorial step id ("intro", "class", "guide", "training", "growth", "quest") when the step is finished,
     * "complete" when the tutorial is completed, "skip" when it is skipped; amount = 1. context: "status".
     */
    TUTORIAL
}
