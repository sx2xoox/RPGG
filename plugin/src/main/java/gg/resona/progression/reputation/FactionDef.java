package gg.resona.progression.reputation;

import gg.resona.progression.common.ActivityFilter;

import java.util.List;
import java.util.Map;

/**
 * A faction ({@code content/factions/*.yml}). Rank {@code r} (1..ranks) is reached at {@code table.threshold(r)};
 * rank 0 is the distrusted band below the first threshold.
 *
 * @param rankNames   names of rank 0..ranks (index = rank)
 * @param kills       reputation from kills (matched against KILL activity events), limited per day by {@code killDailyCap}
 * @param rankTitles  title granted when a rank is first reached
 * @param rankRewards one-time item rewards per rank, claimed in the reputation menu
 * @param shop        shop opened from the reputation menu and by {@code open: reputation_shop}, or null
 */
public record FactionDef(String id, String name, String description, String icon, int order, RankTable table,
                         List<String> rankNames, List<KillRule> kills, int killDailyCap,
                         Map<Integer, String> rankTitles, Map<Integer, List<ItemReward>> rankRewards, String shop,
                         String hostileTo) {

    public record KillRule(ActivityFilter filter, int amount) {
    }

    public record ItemReward(String item, int amount) {
    }

    public FactionDef {
        rankNames = List.copyOf(rankNames);
        kills = List.copyOf(kills);
        rankTitles = Map.copyOf(rankTitles);
        rankRewards = Map.copyOf(rankRewards);
    }

    public String rankName(int rank) {
        return rankNames.get(Math.clamp(rank, 0, rankNames.size() - 1));
    }
}
