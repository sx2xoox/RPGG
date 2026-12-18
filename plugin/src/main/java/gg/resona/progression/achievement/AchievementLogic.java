package gg.resona.progression.achievement;

import gg.resona.core.event.Activity;
import gg.resona.progression.common.Progressing;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Pure achievement bookkeeping over {@link AchievementData}. Built once per content load; indexes event-driven
 * achievements by activity so an event only looks at the definitions that can match it.
 */
public final class AchievementLogic {

    /** Reads the value of a state metric for the player being evaluated. */
    @FunctionalInterface
    public interface StateSource {
        long value(StateMetric metric, String param);
    }

    /** A tier that became unlocked ({@code tier} is 0-based). */
    public record Unlock(AchievementDef def, int tier) {
        public AchievementDef.Tier tierDef() {
            return def.tiers().get(tier);
        }
    }

    private final List<AchievementDef> all;
    private final Map<Activity, List<AchievementDef>> byActivity = new EnumMap<>(Activity.class);
    private final List<AchievementDef> states = new ArrayList<>();

    public AchievementLogic(Collection<AchievementDef> defs) {
        this.all = List.copyOf(defs);
        for (AchievementDef d : defs) {
            Criterion c = d.criterion();
            if (c.type() == Criterion.Type.STATE) states.add(d);
            else byActivity.computeIfAbsent(c.filter().activity(), k -> new ArrayList<>()).add(d);
        }
    }

    public List<AchievementDef> all() {
        return all;
    }

    public boolean listens(Activity a) {
        return byActivity.containsKey(a);
    }

    /** Applies one event to the counters; returns newly reached tiers (in tier order). */
    public List<Unlock> onActivity(AchievementData data, Activity activity, String key, long amount,
                                   Map<String, String> context, Map<String, String> attributes) {
        List<AchievementDef> candidates = byActivity.get(activity);
        if (candidates == null) return List.of();
        List<Unlock> out = new ArrayList<>();
        for (AchievementDef d : candidates) {
            int have = data.tiers.getOrDefault(d.id(), 0);
            if (have >= d.tiers().size()) continue;
            Criterion c = d.criterion();
            if (!c.filter().matches(activity, key, context, attributes)) continue;
            switch (c.type()) {
                case COUNT -> data.counters.merge(d.id(), c.sum() ? Math.max(0, amount) : 1, Progressing::add);
                case MAX -> data.counters.merge(d.id(), amount, Math::max);
                case DISTINCT -> {
                    if (key != null) data.distinct.computeIfAbsent(d.id(), k -> new HashSet<>()).add(key);
                }
                default -> {
                }
            }
            collect(data, d, storedValue(data, d), out);
        }
        return out;
    }

    /** Re-reads every state achievement; returns newly reached tiers. */
    public List<Unlock> evaluateStates(AchievementData data, StateSource source) {
        List<Unlock> out = new ArrayList<>();
        for (AchievementDef d : states) {
            if (data.tiers.getOrDefault(d.id(), 0) >= d.tiers().size()) continue;
            Criterion c = d.criterion();
            collect(data, d, source.value(c.metric(), c.param()), out);
        }
        return out;
    }

    /** Unlocks tiers already reached by stored counters (after a content change lowered a goal). */
    public List<Unlock> reconcile(AchievementData data) {
        List<Unlock> out = new ArrayList<>();
        for (AchievementDef d : all) {
            if (d.criterion().stored()) collect(data, d, storedValue(data, d), out);
        }
        return out;
    }

    private static void collect(AchievementData data, AchievementDef d, long value, List<Unlock> out) {
        int have = data.tiers.getOrDefault(d.id(), 0);
        int reached = d.reached(value);
        for (int t = have; t < reached; t++) out.add(new Unlock(d, t));
        if (reached > have) data.tiers.put(d.id(), reached);
    }

    public static long storedValue(AchievementData data, AchievementDef d) {
        if (d.criterion().type() == Criterion.Type.DISTINCT) {
            Set<String> s = data.distinct.get(d.id());
            return s == null ? 0 : s.size();
        }
        return data.counters.getOrDefault(d.id(), 0L);
    }

    /** Current progress value (stored counter or live state). */
    public static long value(AchievementData data, AchievementDef d, StateSource source) {
        Criterion c = d.criterion();
        return c.type() == Criterion.Type.STATE ? source.value(c.metric(), c.param()) : storedValue(data, d);
    }

    /** Points of every unlocked tier (definitions removed from content no longer count). */
    public int points(AchievementData data) {
        int p = 0;
        for (AchievementDef d : all) {
            int t = Math.min(data.tiers.getOrDefault(d.id(), 0), d.tiers().size());
            for (int i = 0; i < t; i++) p += d.tiers().get(i).points();
        }
        return p;
    }

    /** Cosmetic tokens of every unlocked tier (definitions removed from content no longer count). */
    public int tokensEarned(AchievementData data) {
        int n = 0;
        for (AchievementDef d : all) {
            int t = Math.min(data.tiers.getOrDefault(d.id(), 0), d.tiers().size());
            for (int i = 0; i < t; i++) n += d.tiers().get(i).tokens();
        }
        return n;
    }

    /** Unspent cosmetic tokens (never negative, e.g. after an admin reset lowered the earned total). */
    public int tokens(AchievementData data) {
        return Math.max(0, tokensEarned(data) - Math.max(0, data.tokensSpent));
    }

    /** Spends {@code amount} tokens when the balance allows it. Pure; false (nothing changed) otherwise. */
    public boolean spendTokens(AchievementData data, int amount) {
        if (amount <= 0 || tokens(data) < amount) return false;
        data.tokensSpent = Math.max(0, data.tokensSpent) + amount;
        return true;
    }

    /** Unlocked tiers, optionally of one category. */
    public int unlockedTiers(AchievementData data, AchievementCategory category) {
        int n = 0;
        for (AchievementDef d : all) {
            if (category != null && d.category() != category) continue;
            n += Math.min(data.tiers.getOrDefault(d.id(), 0), d.tiers().size());
        }
        return n;
    }

    public int totalTiers(AchievementCategory category) {
        int n = 0;
        for (AchievementDef d : all) if (category == null || d.category() == category) n += d.tiers().size();
        return n;
    }

    /**
     * Extra character slots earned with {@code points}: one per threshold reached ({@code thresholds} ascending).
     */
    public static int earnedSlots(int points, int[] thresholds) {
        int n = 0;
        for (int th : thresholds) if (points >= th) n++;
        return n;
    }

    /** Records an unlock in the recent list (newest first, at most {@code keep}). */
    public static void remember(AchievementData data, Unlock u, long now, int keep) {
        data.unlockedAt.put(u.def().id(), now);
        data.recent.removeIf(s -> s.equals(u.def().id() + "#" + u.tier()));
        data.recent.addFirst(u.def().id() + "#" + u.tier());
        while (data.recent.size() > keep) data.recent.removeLast();
    }
}
