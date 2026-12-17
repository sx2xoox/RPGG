package gg.resona.quest.logic;

import gg.resona.core.event.Activity;
import gg.resona.quest.model.Objective;
import gg.resona.quest.model.ObjectiveType;

import java.util.Map;

/**
 * Decides how much one activity event advances one objective. Pure: chance rolls, ordering and clamping happen in
 * the caller ({@link Progression}).
 */
public final class ObjectiveMatcher {

    /** Context key of the activity fired when a quest scene finishes: {@code <quest id>/<objective id>}. */
    public static final String SCENE_CONTEXT = "quest_scene";

    private ObjectiveMatcher() {
    }

    /**
     * Progress the event gives the objective (0 = it does not match).
     *
     * @param questId the quest the objective belongs to (TALK scenes are tied to it)
     */
    public static int increment(Objective o, String questId, Activity activity, String key, long amount,
                                Map<String, String> ctx) {
        if (o.type().activity() != activity) return 0;
        if (!o.keys().isEmpty() && (key == null || !o.keys().contains(key))) return 0;
        int n = (int) Math.clamp(amount, 0, Integer.MAX_VALUE);
        return switch (o.type()) {
            case KILL -> {
                if (!filter(o.ranks(), ctx.get("rank")) || !filter(o.zones(), ctx.get("zone")) || !filter(o.tags(), ctx.get("tag"))) {
                    yield 0;
                }
                yield Math.max(1, n);
            }
            case COLLECT -> o.mode() == Objective.CollectMode.PICKED && filter(o.sources(), ctx.get("source")) ? n : 0;
            case TALK -> {
                String scene = ctx.get(SCENE_CONTEXT);
                if (o.scene() != null) yield (questId + "/" + o.id()).equals(scene) ? 1 : 0;
                yield scene == null ? 1 : 0;
            }
            case REACH -> 1;
            case DUNGEON_CLEAR -> parse(ctx.get("tier")) >= o.level() ? 1 : 0;
            case ENHANCE -> "true".equalsIgnoreCase(ctx.getOrDefault("success", "true")) && n >= o.level() ? 1 : 0;
            case LEVEL_UP -> n >= o.level() ? o.count() : 0;
            case INTERACT, CRAFT, GATHER, SKILL_CAST -> Math.max(1, n);
        };
    }

    /** True when the objective is already met by a level the character has (accepting at or above it). */
    public static boolean metByLevel(Objective o, int level) {
        return o.type() == ObjectiveType.LEVEL_UP && level >= o.level();
    }

    private static boolean filter(java.util.Set<String> allowed, String value) {
        return allowed.isEmpty() || (value != null && allowed.contains(value));
    }

    private static int parse(String s) {
        if (s == null) return 0;
        try {
            return Integer.parseInt(s.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
