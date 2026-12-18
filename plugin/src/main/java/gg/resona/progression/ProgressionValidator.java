package gg.resona.progression;

import gg.resona.core.content.ContentIssues;
import gg.resona.core.event.Activity;
import gg.resona.progression.achievement.AchievementDef;
import gg.resona.progression.achievement.Criterion;
import gg.resona.progression.achievement.StateMetric;
import gg.resona.progression.codex.LoreDef;
import gg.resona.progression.codex.MonsterNote;
import gg.resona.progression.common.ActivityFilter;
import gg.resona.progression.common.ValueMatcher;
import gg.resona.progression.paragon.BoardDef;
import gg.resona.progression.reputation.FactionDef;
import gg.resona.progression.season.SeasonDef;
import gg.resona.progression.title.TitleDef;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Cross-reference checks of progression content against itself and other modules (mobs, items, zones, quests, NPCs,
 * shops, rift themes). Pure: other modules are reached through {@link Lookup}; a lookup that returns null for a whole
 * kind (module disabled) skips that kind.
 */
public final class ProgressionValidator {

    /** Existence checks backed by other modules. Each method returns null when that module is not available. */
    public interface Lookup {
        Boolean mob(String id);

        /** Codex category of a mob, or null. */
        String mobCategory(String id);

        Boolean item(String id);

        Boolean zone(String id);

        Boolean poi(String id);

        /** POI id → codex lore id it names (only POIs with one). */
        Map<String, String> poiCodex();

        Boolean quest(String id);

        Boolean npc(String id);

        Boolean shop(String id);

        Boolean riftTheme(String id);

        Boolean profession(String id);

        Boolean itemCategory(String id);
    }

    private ProgressionValidator() {
    }

    public static void validate(Map<String, BoardDef> boards, Map<String, LoreDef> lore, List<MonsterNote> notes,
                                Map<String, AchievementDef> achievements, Map<String, TitleDef> titles,
                                Map<String, FactionDef> factions, Map<String, SeasonDef> seasons, Lookup lk,
                                ContentIssues issues) {
        // boards
        if (boards.isEmpty()) issues.warn("constellations", "no constellation boards: paragon points cannot be spent");
        Map<Integer, String> orders = new HashMap<>();
        for (BoardDef b : boards.values()) {
            String other = orders.putIfAbsent(b.order(), b.id());
            if (other != null) issues.warn("constellations:" + b.id(), "same order as " + other + "; sorted by unlock");
        }

        // codex
        Set<String> notedMobs = new HashSet<>();
        for (MonsterNote n : notes) {
            String where = "codex:" + n.id();
            if (!notedMobs.add(n.mob())) issues.error(where, "second hunter's note for mob " + n.mob());
            if (isFalse(lk.mob(n.mob()))) issues.error(where, "unknown mob " + n.mob());
        }
        for (LoreDef l : lore.values()) {
            String where = "codex:" + l.id();
            for (LoreDef.Unlock u : l.unlocks()) {
                String v = u.value();
                boolean bad = switch (u.kind()) {
                    case POI -> isFalse(lk.poi(v));
                    case ZONE -> isFalse(lk.zone(v));
                    case QUEST -> isFalse(lk.quest(v));
                    case ITEM -> isFalse(lk.item(v));
                    case KILL -> isFalse(lk.mob(v));
                    case TALK -> isFalse(lk.npc(v));
                    case FLAG -> false;
                };
                if (bad) issues.error(where, "unlock " + u.kind().name().toLowerCase(Locale.ROOT) + ": unknown id '" + v + "'");
            }
        }
        Map<String, String> poiCodex = lk.poiCodex();
        if (poiCodex != null) {
            Set<String> named = new HashSet<>();
            for (Map.Entry<String, String> e : poiCodex.entrySet()) {
                named.add(e.getValue());
                if (!lore.containsKey(e.getValue())) {
                    issues.error("points_of_interest:" + e.getKey(), "codex lore '" + e.getValue() + "' does not exist in content/codex");
                }
            }
            for (LoreDef l : lore.values()) {
                if (l.unlocks().isEmpty() && !named.contains(l.id())) {
                    issues.warn("codex:" + l.id(), "lore has no unlocks and no point of interest names it: it can never be found");
                }
            }
        }

        // achievements
        for (AchievementDef a : achievements.values()) {
            String where = "achievements:" + a.id();
            for (AchievementDef.Tier t : a.tiers()) {
                if (t.title() != null && !titles.containsKey(t.title())) issues.error(where, "unknown title " + t.title());
            }
            Criterion c = a.criterion();
            if (c.type() == Criterion.Type.STATE) {
                if (c.param() != null) checkStateParam(where, c.metric(), c.param(), factions, lk, issues);
            } else {
                checkFilter(where, c.filter(), lk, issues);
            }
        }

        // titles: which ones can be earned at all
        Set<String> earnable = new HashSet<>();
        for (AchievementDef a : achievements.values()) for (AchievementDef.Tier t : a.tiers()) if (t.title() != null) earnable.add(t.title());

        // factions
        for (FactionDef f : factions.values()) {
            String where = "factions:" + f.id();
            for (Map.Entry<Integer, String> e : f.rankTitles().entrySet()) {
                if (!titles.containsKey(e.getValue())) issues.error(where, "rank " + e.getKey() + ": unknown title " + e.getValue());
                earnable.add(e.getValue());
            }
            for (Map.Entry<Integer, List<FactionDef.ItemReward>> e : f.rankRewards().entrySet()) {
                for (FactionDef.ItemReward r : e.getValue()) {
                    if (isFalse(lk.item(r.item()))) issues.error(where, "rank " + e.getKey() + ": unknown item " + r.item());
                }
            }
            if (f.shop() != null && isFalse(lk.shop(f.shop()))) issues.error(where, "unknown shop " + f.shop());
            for (FactionDef.KillRule k : f.kills()) checkFilter(where, k.filter(), lk, issues);
        }

        // seasons
        List<SeasonDef> sorted = new ArrayList<>(seasons.values());
        sorted.sort(java.util.Comparator.comparingLong(SeasonDef::start));
        for (int i = 1; i < sorted.size(); i++) {
            SeasonDef prev = sorted.get(i - 1), cur = sorted.get(i);
            if (cur.start() < prev.end()) issues.error("seasons:" + cur.id(), "overlaps season " + prev.id());
        }
        for (SeasonDef s : seasons.values()) {
            String where = "seasons:" + s.id();
            for (SeasonDef.Reward r : s.rewards()) {
                if (r.kind() == SeasonDef.RewardKind.ITEM && isFalse(lk.item(r.id()))) issues.error(where, "tier " + r.tier() + ": unknown item " + r.id());
                if (r.kind() == SeasonDef.RewardKind.TITLE) {
                    if (!titles.containsKey(r.id())) issues.error(where, "tier " + r.tier() + ": unknown title " + r.id());
                    earnable.add(r.id());
                }
            }
            if (s.finishTitle() != null) {
                if (!titles.containsKey(s.finishTitle())) issues.error(where, "unknown finish_title " + s.finishTitle());
                earnable.add(s.finishTitle());
            }
            for (SeasonDef.Objective o : s.weekly()) checkFilter(where + ".weekly." + o.id(), o.filter(), lk, issues);
            for (SeasonDef.Objective o : s.seasonal()) checkFilter(where + ".seasonal." + o.id(), o.filter(), lk, issues);
            long total = 0;
            int weeks = gg.resona.progression.season.SeasonClock.weeks(s.start(), s.end());
            if (!s.weekly().isEmpty()) {
                double avg = s.weekly().stream().mapToInt(SeasonDef.Objective::points).average().orElse(0);
                total += Math.round(avg * s.weeklyCount() * weeks);
            }
            for (SeasonDef.Objective o : s.seasonal()) total += o.points();
            long needed = (long) s.pointsPerTier() * s.maxTier();
            if (total < needed) {
                issues.warn(where, "about " + total + " points available but the track needs " + needed + ": the last tiers cannot be reached");
            }
        }
        int tokenSupply = 0;
        for (AchievementDef a : achievements.values()) tokenSupply += a.maxTokens();
        for (TitleDef t : titles.values()) {
            if (t.exchangeable()) {
                if (t.cost() > tokenSupply) {
                    issues.warn("titles:" + t.id(), "costs " + t.cost() + " tokens but achievements pay only " + tokenSupply + " in total");
                }
                continue;
            }
            if (t.source() != TitleDef.Source.QUEST && t.source() != TitleDef.Source.SPECIAL && !earnable.contains(t.id())) {
                issues.warn("titles:" + t.id(), "no achievement, faction or season grants this title");
            }
        }
    }

    private static void checkStateParam(String where, StateMetric m, String param, Map<String, FactionDef> factions,
                                        Lookup lk, ContentIssues issues) {
        switch (m) {
            case REPUTATION_RANK -> {
                if (!factions.containsKey(param)) issues.error(where, "unknown faction " + param);
            }
            case CODEX_ITEMS -> {
                if (isFalse(lk.itemCategory(param))) issues.error(where, "unknown item category " + param);
            }
            case COSMETICS -> {
                if (!gg.resona.progression.achievement.CosmeticCounter.PARAMS.contains(param)) {
                    issues.error(where, "cosmetics param must be one of " + gg.resona.progression.achievement.CosmeticCounter.PARAMS);
                }
            }
            case ACHIEVEMENTS -> {
                try {
                    gg.resona.progression.achievement.AchievementCategory.valueOf(param.toUpperCase(Locale.ROOT));
                } catch (IllegalArgumentException e) {
                    issues.error(where, "unknown achievement category " + param);
                }
            }
            default -> {
            }
        }
    }

    /** Exact key values must name existing things for activities whose key is an id. */
    private static void checkFilter(String where, ActivityFilter f, Lookup lk, ContentIssues issues) {
        if (f == null) return;
        ValueMatcher key = f.key();
        if (key != null) {
            for (String v : key.exactValues()) {
                Boolean ok = switch (f.activity()) {
                    case KILL, WORLD_BOSS -> lk.mob(v);
                    case QUEST_COMPLETE -> lk.quest(v);
                    case TALK -> lk.npc(v);
                    case DUNGEON_CLEAR -> lk.riftTheme(v);
                    case PROFESSION_LEVEL -> lk.profession(v);
                    case COLLECT, SHOP_BUY, MARKET_BUY, SALVAGE, ENHANCE -> lk.item(v);
                    case REACH -> v.startsWith("poi:") ? lk.poi(v.substring(4)) : lk.zone(v);
                    default -> null;
                };
                if (isFalse(ok)) issues.error(where, f.activity().name().toLowerCase(Locale.ROOT) + " key: unknown id '" + v + "'");
            }
        }
        ValueMatcher cat = f.where().get("mob_category");
        if (cat != null && f.activity() == Activity.KILL) {
            // categories are free text on mobs; only warn when no mob uses an exact value
            for (String v : cat.exactValues()) if (!knownCategory(v)) issues.warn(where, "no mob has codex category '" + v + "'");
        }
        ValueMatcher ic = f.where().get("item_category");
        if (ic != null) for (String v : ic.exactValues()) if (isFalse(lk.itemCategory(v))) issues.error(where, "unknown item category " + v);
    }

    private static final Set<String> CATEGORIES = new HashSet<>();

    /** Mob codex categories present in content, filled by the module before validation. */
    public static void categories(Set<String> categories) {
        synchronized (CATEGORIES) {
            CATEGORIES.clear();
            CATEGORIES.addAll(categories);
        }
    }

    private static boolean knownCategory(String v) {
        synchronized (CATEGORIES) {
            return CATEGORIES.isEmpty() || CATEGORIES.contains(v);
        }
    }

    private static boolean isFalse(Boolean b) {
        return b != null && !b;
    }
}
