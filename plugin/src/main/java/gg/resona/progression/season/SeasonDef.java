package gg.resona.progression.season;

import gg.resona.progression.common.ActivityFilter;

import java.util.List;

/**
 * A season journey ({@code content/seasons/*.yml}): [start, end) in epoch millis, objectives that award points, and
 * a reward track. Weekly objectives rotate ({@link SeasonClock#rotation}); season objectives stay all season.
 * Rewards are cosmetic or convenience only (titles, gold, bounty tokens, consumables), never stats.
 */
public record SeasonDef(String id, String name, String description, long start, long end, int pointsPerTier,
                        int weeklyCount, List<Objective> weekly, List<Objective> seasonal, List<Reward> rewards,
                        String finishTitle) {

    /**
     * @param distinct count different event keys instead of events
     * @param sum      add event amounts instead of counting events
     */
    public record Objective(String id, String text, ActivityFilter filter, boolean sum, boolean distinct, long goal,
                            int points) {
    }

    public enum RewardKind { GOLD, BOUNTY_TOKEN, ITEM, TITLE }

    /** Reward of one tier (1-based). */
    public record Reward(int tier, RewardKind kind, String id, long amount) {
    }

    public SeasonDef {
        weekly = List.copyOf(weekly);
        seasonal = List.copyOf(seasonal);
        rewards = List.copyOf(rewards);
    }

    public int maxTier() {
        int m = 0;
        for (Reward r : rewards) m = Math.max(m, r.tier());
        return m;
    }

    public List<Reward> rewardsAt(int tier) {
        return rewards.stream().filter(r -> r.tier() == tier).toList();
    }

    public List<Objective> weekObjectives(int week) {
        return SeasonClock.rotation(weekly, weeklyCount, week, id);
    }
}
