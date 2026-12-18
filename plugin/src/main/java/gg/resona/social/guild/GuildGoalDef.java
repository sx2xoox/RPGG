package gg.resona.social.guild;

import gg.resona.core.event.Activity;

import java.util.Map;
import java.util.Set;

/**
 * A weekly guild goal ({@code content/guild_goals/*.yml}).
 *
 * @param keys     activity keys that count ("*" or empty = any)
 * @param context  context values that must match (e.g. rank: elite)
 * @param useAmount count the activity amount instead of 1 (e.g. gathered stacks)
 */
public record GuildGoalDef(String id, String name, String description, String icon, Activity activity, Set<String> keys,
                           Map<String, String> context, boolean useAmount, long target, long rewardXp, long rewardTreasury,
                           int weight, int minLevel) {

    public boolean matches(Activity a, String key, Map<String, String> ctx) {
        if (a != activity) return false;
        if (!keys.isEmpty() && !keys.contains("*") && !keys.contains(key)) return false;
        for (Map.Entry<String, String> e : context.entrySet()) {
            if (!e.getValue().equalsIgnoreCase(ctx.getOrDefault(e.getKey(), ""))) return false;
        }
        return true;
    }

    /** Progress units an activity adds. */
    public long units(long amount) {
        return useAmount ? Math.clamp(amount, 1, 1_000_000) : 1;
    }
}
