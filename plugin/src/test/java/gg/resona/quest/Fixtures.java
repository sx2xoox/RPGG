package gg.resona.quest;

import gg.resona.quest.logic.QuestRules;
import gg.resona.quest.model.Objective;
import gg.resona.quest.model.ObjectiveType;
import gg.resona.quest.model.QuestDef;
import gg.resona.quest.model.QuestType;
import gg.resona.quest.model.Repeat;
import gg.resona.quest.model.Requirements;
import gg.resona.quest.model.Rewards;
import gg.resona.quest.model.Scene;
import gg.resona.quest.model.Stage;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Small builders for quest model objects used by the logic tests. */
final class Fixtures {

    private Fixtures() {
    }

    static Objective objective(String id, ObjectiveType type, int count, String... keys) {
        return new Objective(id, type, Set.of(keys), Set.of(), Set.of(), Set.of(), Set.of(), count, 0,
                Objective.CollectMode.PICKED, false, 1.0, id, null, null, true);
    }

    static Objective kill(String id, int count, Set<String> ranks, Set<String> zones, String... mobs) {
        return new Objective(id, ObjectiveType.KILL, Set.of(mobs), ranks, zones, Set.of(), Set.of(), count, 0,
                Objective.CollectMode.PICKED, false, 1.0, id, null, null, true);
    }

    static Objective leveled(String id, ObjectiveType type, int level) {
        return new Objective(id, type, Set.of(), Set.of(), Set.of(), Set.of(), Set.of(), 1, level,
                Objective.CollectMode.PICKED, false, 1.0, id, null, null, true);
    }

    static Objective collect(String id, Objective.CollectMode mode, int count, Set<String> sources, String... items) {
        return new Objective(id, ObjectiveType.COLLECT, Set.of(items), Set.of(), Set.of(), Set.of(), sources, count, 0,
                mode, mode == Objective.CollectMode.INVENTORY, 1.0, id, null, null, true);
    }

    static Objective talk(String id, String npc, boolean scene) {
        return new Objective(id, ObjectiveType.TALK, Set.of(npc), Set.of(), Set.of(), Set.of(), Set.of(), 1, 0,
                Objective.CollectMode.PICKED, false, 1.0, id,
                null, scene ? new Scene(null, List.of("line"), List.of()) : null, true);
    }

    static Stage stage(String id, boolean ordered, Objective... objectives) {
        return new Stage(id, List.of(objectives), ordered, id, null, null, null);
    }

    static QuestDef quest(String id, Repeat repeat, Requirements req, Stage... stages) {
        return new QuestDef(id, QuestType.SIDE, 0, 0, id, id, List.of(), "giver", "giver", 5, null, req,
                List.of(stages), Rewards.NONE, repeat, true, 0, false, Scene.EMPTY, Scene.EMPTY, Scene.EMPTY, null);
    }

    static Requirements requires(int level, int maxLevel, List<String> quests, Map<String, Integer> flags,
                                 List<String> noFlags, Set<String> classes) {
        return new Requirements(level, maxLevel, quests, flags, noFlags, classes);
    }

    /** Mutable character view for {@link QuestRules}. */
    static final class View implements QuestRules.View {
        int level = 1;
        String classId = "warrior";
        final Set<String> active = new HashSet<>();
        final Map<String, Integer> completions = new HashMap<>();
        final Map<String, Long> last = new HashMap<>();
        final Map<String, Integer> flags = new HashMap<>();

        View done(String quest, long at) {
            completions.merge(quest, 1, Integer::sum);
            last.put(quest, at);
            return this;
        }

        @Override
        public int level() {
            return level;
        }

        @Override
        public String classId() {
            return classId;
        }

        @Override
        public boolean active(String questId) {
            return active.contains(questId);
        }

        @Override
        public int completions(String questId) {
            return completions.getOrDefault(questId, 0);
        }

        @Override
        public long lastCompletion(String questId) {
            return last.getOrDefault(questId, 0L);
        }

        @Override
        public int flag(String key) {
            return flags.getOrDefault(key, 0);
        }

        @Override
        public int activeCount() {
            return active.size();
        }
    }
}
