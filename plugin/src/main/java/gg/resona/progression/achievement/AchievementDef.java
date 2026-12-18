package gg.resona.progression.achievement;

import java.util.List;

/**
 * An achievement ({@code content/achievements/*.yml}) with one to three tiers. Each tier has its own goal, medal,
 * points and optional title. {@code description} may use {@code <goal>}.
 */
public record AchievementDef(String id, String name, String description, AchievementCategory category, int order,
                             String icon, boolean secret, Criterion criterion, List<Tier> tiers) {

    /**
     * @param tokens cosmetic tokens (꾸밈 증표) paid when the tier unlocks; spent on token titles, never on power
     */
    public record Tier(long goal, Medal medal, int points, String title, boolean broadcast, int tokens) {

        /** A tier paying the medal's default tokens. */
        public Tier(long goal, Medal medal, int points, String title, boolean broadcast) {
            this(goal, medal, points, title, broadcast, medal.defaultTokens());
        }
    }

    public AchievementDef {
        tiers = List.copyOf(tiers);
    }

    public int maxPoints() {
        int p = 0;
        for (Tier t : tiers) p += t.points();
        return p;
    }

    public int maxTokens() {
        int n = 0;
        for (Tier t : tiers) n += t.tokens();
        return n;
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
