package gg.resona.progression.achievement;

import java.util.List;

/**
 * An achievement ({@code content/achievements/*.yml}) with one to three tiers. Each tier has its own goal, medal,
 * points and optional title. {@code description} may use {@code <goal>}.
 */
public record AchievementDef(String id, String name, String description, AchievementCategory category, int order,
                             String icon, boolean secret, Criterion criterion, List<Tier> tiers) {

    public record Tier(long goal, Medal medal, int points, String title, boolean broadcast) {
    }

    public AchievementDef {
        tiers = List.copyOf(tiers);
    }

    public int maxPoints() {
        int p = 0;
        for (Tier t : tiers) p += t.points();
        return p;
    }

    public long finalGoal() {
        return tiers.getLast().goal();
    }

    /** Tiers reached with {@code value}. */
    public int reached(long value) {
        int n = 0;
        for (Tier t : tiers) {
            if (value >= t.goal()) n++;
            else break;
        }
        return n;
    }
}
