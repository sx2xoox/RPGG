package gg.resona.core.balance;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;

/**
 * Reads the bundled quests and monsters into {@link Pacing} quest steps: the quest path walked by
 * {@link QuestPathTest} and the per-level quest XP and minutes of {@link PacingTest}.
 */
final class QuestPath {

    static final Path RES = Path.of("src/main/resources");

    /** Region zone of each chapter's side quests (the tutorial and Lumen count as chapter 1). */
    static final Map<String, Integer> ZONE_CHAPTER = Map.of(
            "lumen", 1, "whispering_fields", 1, "rustwood", 2, "glass_dunes", 3,
            "hushed_tundra", 4, "ashen_mire", 5, "hollow_deep", 6, "fallen_belfry", 7);

    record Mob(int min, int max, Balance.MobRank rank) {
    }

    /** One loaded quest: the step plus what the hours model needs. */
    record Loaded(Pacing.QuestStep step, int chapter, int order, double minutes) {
    }

    final Map<String, Mob> mobs = new HashMap<>();
    final Map<String, Loaded> quests = new LinkedHashMap<>();

    static YamlConfiguration yaml(Path p) throws Exception {
        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString(Files.readString(p, StandardCharsets.UTF_8));
        return y;
    }

    static List<Path> files(String dir) throws Exception {
        try (Stream<Path> s = Files.list(RES.resolve(dir))) {
            return s.filter(p -> p.toString().endsWith(".yml")).sorted().toList();
        }
    }

    static QuestPath load() throws Exception {
        QuestPath q = new QuestPath();
        for (Path f : files("content/mobs")) {
            YamlConfiguration y = yaml(f);
            for (String id : y.getKeys(false)) {
                ConfigurationSection m = y.getConfigurationSection(id);
                if (m == null || !m.contains("level")) continue;
                int min;
                int max;
                if (m.isList("level")) {
                    List<Integer> l = m.getIntegerList("level");
                    min = l.getFirst();
                    max = l.getLast();
                } else {
                    min = max = m.getInt("level");
                }
                q.mobs.put(id, new Mob(min, max,
                        Balance.MobRank.valueOf(m.getString("rank", "normal").toUpperCase(Locale.ROOT))));
            }
        }
        for (Path f : files("content/quests")) {
            YamlConfiguration y = yaml(f);
            for (String id : y.getKeys(false)) {
                ConfigurationSection s = y.getConfigurationSection(id);
                if (s == null || s.getInt("level") <= 0) continue;
                q.quests.put(id, q.parse(id, s));
            }
        }
        return q;
    }

    private Loaded parse(String id, ConfigurationSection s) {
        String type = s.getString("type", "side");
        int chapter = s.getInt("chapter", ZONE_CHAPTER.getOrDefault(s.getString("zone", ""), 1));
        int level = s.getInt("level");
        int gate = s.getInt("requires.level", level);
        List<Pacing.KillTarget> kills = new ArrayList<>();
        int talks = 0, reaches = 0, items = 0, others = 0, levelUp = 0;
        boolean previousBranch = false;
        for (Map<?, ?> stage : s.getMapList("stages")) {
            // consecutive `when` stages are alternatives: one of them runs
            boolean branch = stage.containsKey("when");
            if (branch && previousBranch) continue;
            previousBranch = branch;
            Map<String, Double> perGroup = new TreeMap<>();
            Object objectives = stage.get("objectives");
            if (!(objectives instanceof List<?> list)) continue;
            for (Object o : list) {
                if (!(o instanceof Map<?, ?> obj)) continue;
                String t = String.valueOf(obj.get("type"));
                switch (t) {
                    case "kill" -> {
                        Object ms = obj.get("mobs");
                        String mob = ms instanceof List<?> l ? String.valueOf(l.getFirst()) : String.valueOf(obj.get("mob"));
                        double count = obj.get("count") instanceof Number n ? n.doubleValue() : 1;
                        if (obj.get("chance") instanceof Number c && c.doubleValue() > 0) count /= c.doubleValue();
                        perGroup.merge(mob, count, Math::max);
                    }
                    case "talk" -> talks++;
                    case "reach" -> reaches++;
                    case "collect", "gather", "craft" -> items++;
                    case "level_up" -> levelUp = obj.get("level") instanceof Number n ? n.intValue() : 0;
                    default -> others++;
                }
            }
            for (Map.Entry<String, Double> e : perGroup.entrySet()) {
                Mob m = mobs.get(e.getKey());
                if (m == null) throw new IllegalStateException(id + ": unknown mob " + e.getKey());
                kills.add(new Pacing.KillTarget(m.min(), m.max(), m.rank(), e.getValue()));
            }
        }
        // fixed rewards.xp counts as the share of the quest level's requirement it amounts to
        double share = s.getDouble("rewards.xp_share") + s.getLong("rewards.xp") / (double) Balance.xpToNext(level);
        Pacing.QuestStep step = new Pacing.QuestStep(id, "main".equals(type), gate, level, share,
                s.getStringList("requires.quests"), List.copyOf(kills), levelUp);
        return new Loaded(step, chapter, s.getInt("order"), Pacing.questMinutes(talks, reaches, items, others, kills));
    }

    int chapters() {
        return quests.values().stream().filter(l -> l.step().main()).mapToInt(Loaded::chapter).max().orElse(0);
    }

    List<List<Pacing.QuestStep>> mains() {
        List<List<Pacing.QuestStep>> out = new ArrayList<>();
        for (int c = 1; c <= chapters(); c++) {
            int ch = c;
            out.add(quests.values().stream().filter(l -> l.step().main() && l.chapter() == ch)
                    .sorted((a, b) -> Integer.compare(a.order(), b.order())).map(Loaded::step).toList());
        }
        return out;
    }

    List<List<Pacing.QuestStep>> sides() {
        List<List<Pacing.QuestStep>> out = new ArrayList<>();
        for (int c = 1; c <= chapters(); c++) {
            int ch = c;
            out.add(quests.values().stream().filter(l -> !l.step().main() && l.chapter() == ch).map(Loaded::step).toList());
        }
        return out;
    }

    /** Sum of {@code xp_share} of the quests paid at each level. */
    Map<Integer, Double> sharePerLevel() {
        Map<Integer, Double> out = new HashMap<>();
        for (Loaded l : quests.values()) out.merge(l.step().payLevel(), l.step().xpShare(), Double::sum);
        return out;
    }

    /** Minutes of the quests of each level. */
    Map<Integer, Double> minutesPerLevel() {
        Map<Integer, Double> out = new HashMap<>();
        for (Loaded l : quests.values()) out.merge(l.step().payLevel(), l.minutes(), Double::sum);
        return out;
    }
}
