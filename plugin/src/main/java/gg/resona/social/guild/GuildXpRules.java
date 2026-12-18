package gg.resona.social.guild;

import gg.resona.core.event.Activity;

import java.util.Map;

/**
 * Which member activities feed guild XP, how much, and the per-member daily cap of each category. Pure; unit-tested.
 *
 * <ul>
 *   <li>{@code KILL}: by the context {@code rank} (normal, elite, champion, boss, world_boss).</li>
 *   <li>{@code QUEST_COMPLETE}: bounty quests (context {@code type} daily_bounty / weekly_bounty) count as "bounty",
 *       every other quest as "quest".</li>
 *   <li>{@code DUNGEON_CLEAR}: {@code base + perTier · tier} (amount = tier).</li>
 *   <li>{@code WORLD_BOSS}: flat per participation.</li>
 * </ul>
 */
public record GuildXpRules(Map<String, Long> killByRank, long bounty, long quest, long dungeonBase, long dungeonPerTier,
                           long worldBoss, Map<String, Long> dailyCaps) {

    public static final String KILL = "kill";
    public static final String BOUNTY = "bounty";
    public static final String QUEST = "quest";
    public static final String DUNGEON = "dungeon";
    public static final String WORLD_BOSS = "world_boss";

    public GuildXpRules {
        killByRank = Map.copyOf(killByRank);
        dailyCaps = Map.copyOf(dailyCaps);
    }

    /** A category and raw XP before the daily cap. */
    public record Gain(String category, long amount) {
    }

    /** Null when the activity gives no guild XP. */
    public Gain gain(Activity activity, String key, long amount, Map<String, String> context) {
        return switch (activity) {
            case KILL -> {
                long v = killByRank.getOrDefault(context.getOrDefault("rank", "normal"), 0L) * Math.clamp(amount, 1, 100);
                yield v > 0 ? new Gain(KILL, v) : null;
            }
            case QUEST_COMPLETE -> {
                String type = context.getOrDefault("type", "");
                boolean isBounty = type.endsWith("_bounty");
                long v = isBounty ? bounty : quest;
                yield v > 0 ? new Gain(isBounty ? BOUNTY : QUEST, v) : null;
            }
            case DUNGEON_CLEAR -> {
                long v = dungeonBase + dungeonPerTier * Math.clamp(amount, 0, 1000);
                yield v > 0 ? new Gain(DUNGEON, v) : null;
            }
            case WORLD_BOSS -> worldBoss > 0 ? new Gain(WORLD_BOSS, worldBoss) : null;
            default -> null;
        };
    }

    /** XP granted given what the member already earned in the category today (cap ≤ 0 = uncapped). */
    public long capped(String category, long earnedToday, long amount) {
        long cap = dailyCaps.getOrDefault(category, 0L);
        if (cap <= 0) return Math.max(0, amount);
        return Math.clamp(cap - earnedToday, 0, Math.max(0, amount));
    }
}
