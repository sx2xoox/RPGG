package gg.resona.quest.logic;

import gg.resona.profession.model.Profession;
import gg.resona.quest.data.ActiveQuest;
import gg.resona.quest.model.Objective;
import gg.resona.quest.model.ObjectiveType;
import gg.resona.quest.model.QuestDef;
import gg.resona.quest.model.SceneChoice;
import gg.resona.quest.model.Stage;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToIntFunction;

/**
 * Branches opened by a talk scene's choices: which profession levels a choice will ask for, and whether the choice
 * can still be changed. Pure. docs/modules/quest.md (선택지와 기술 레벨).
 */
public final class Branches {

    private Branches() {
    }

    /** Profession level needed by a gathering node or a recipe. */
    public record Need(Profession profession, int level) {
    }

    /** Looks up what a GATHER node id / CRAFT recipe id needs; null when unknown. */
    @FunctionalInterface
    public interface Needs {
        @Nullable Need of(ObjectiveType type, String key);
    }

    /** The scene a running branch came from. */
    public record Origin(int stage, Objective talk) {
    }

    /** True when the stage only runs after this choice (it asks for one of the values the choice sets). */
    private static boolean opens(SceneChoice c, Stage st) {
        if (st.when() == null) return false;
        for (Map.Entry<String, Integer> e : st.when().flags().entrySet()) {
            if (e.getValue().equals(c.flags().get(e.getKey()))) return true;
        }
        return false;
    }

    /**
     * Highest level per profession over the stages the choice opens. An objective that accepts several nodes or
     * recipes counts with its easiest one.
     */
    public static Map<Profession, Integer> needs(QuestDef d, SceneChoice c, Needs lookup) {
        Map<Profession, Integer> out = new EnumMap<>(Profession.class);
        for (Stage st : d.stages()) {
            if (!opens(c, st)) continue;
            for (Objective o : st.objectives()) {
                if (o.type() != ObjectiveType.GATHER && o.type() != ObjectiveType.CRAFT) continue;
                Need easiest = null;
                for (String k : o.keys()) {
                    Need n = lookup.of(o.type(), k);
                    if (n != null && (easiest == null || n.level() < easiest.level())) easiest = n;
                }
                if (easiest != null) out.merge(easiest.profession(), easiest.level(), Math::max);
            }
        }
        return out;
    }

    /**
     * The talk scene whose choice opened the running stage, when the player may still change that choice: the quest
     * is inside the branch and at least one of the scene's choices depends on a profession level. Story decisions
     * (no profession involved) stay final. Null otherwise.
     */
    public static @Nullable Origin changeable(QuestDef d, ActiveQuest a, Needs lookup) {
        if (Progression.ready(d, a)) return null;
        Stage now = Progression.stage(d, a);
        if (now.when() == null) return null;
        for (int i = a.stage - 1; i >= 0; i--) {
            for (Objective o : d.stage(i).objectives()) {
                if (o.type() != ObjectiveType.TALK || o.scene() == null) continue;
                List<SceneChoice> cs = o.scene().choices();
                if (cs.stream().noneMatch(c -> opens(c, now))) continue;
                return cs.stream().anyMatch(c -> !needs(d, c, lookup).isEmpty()) ? new Origin(i, o) : null;
            }
        }
        return null;
    }

    /** The choice of the scene already in effect (every flag it sets has its value), or null. */
    public static @Nullable SceneChoice chosen(List<SceneChoice> choices, ToIntFunction<String> flag) {
        for (SceneChoice c : choices) {
            if (c.flags().isEmpty()) continue;
            if (c.flags().entrySet().stream().allMatch(e -> flag.applyAsInt(e.getKey()) == e.getValue())) return c;
        }
        return null;
    }
}
