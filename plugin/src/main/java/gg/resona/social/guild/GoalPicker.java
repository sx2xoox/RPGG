package gg.resona.social.guild;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.SplittableRandom;

/**
 * Picks a guild's weekly goals: weighted, without repeats, from goals whose {@code min_level} the guild has reached.
 * Deterministic for (guild, week) so a restart or reload mid-week keeps the same goals. Pure; unit-tested.
 */
public final class GoalPicker {

    private GoalPicker() {
    }

    public static List<GuildGoalDef> pick(List<GuildGoalDef> pool, long guildId, int week, int guildLevel, int count) {
        List<GuildGoalDef> open = new ArrayList<>();
        for (GuildGoalDef g : pool) if (g.minLevel() <= guildLevel && g.weight() > 0) open.add(g);
        open.sort(Comparator.comparing(GuildGoalDef::id));
        SplittableRandom rng = new SplittableRandom(mix(guildId, week));
        List<GuildGoalDef> out = new ArrayList<>();
        while (out.size() < count && !open.isEmpty()) {
            long total = 0;
            for (GuildGoalDef g : open) total += g.weight();
            long r = rng.nextLong(total);
            for (int i = 0; i < open.size(); i++) {
                r -= open.get(i).weight();
                if (r < 0) {
                    out.add(open.remove(i));
                    break;
                }
            }
        }
        return out;
    }

    static long mix(long guildId, int week) {
        long z = guildId * 0x9E3779B97F4A7C15L + week * 0xC2B2AE3D27D4EB4FL;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }
}
