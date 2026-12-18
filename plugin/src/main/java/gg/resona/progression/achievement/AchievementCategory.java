package gg.resona.progression.achievement;

import java.util.Locale;

/** Achievement tabs. Lang {@code progression.achievement.category.<id>}, icon {@code gui/achievement/category_<id>}. */
public enum AchievementCategory {
    COMBAT, EXPLORATION, PROGRESSION, PROFESSIONS, ECONOMY, SOCIAL, RIFTS, COLLECTIONS, SECRET;

    private final String id = name().toLowerCase(Locale.ROOT);

    public String id() {
        return id;
    }

    public static AchievementCategory parse(String raw) {
        if (raw == null) return null;
        try {
            return valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
