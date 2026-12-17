package gg.resona.quest.logic;

import gg.resona.npc.hook.QuestState;
import gg.resona.quest.model.QuestDef;
import gg.resona.quest.model.Requirements;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Whether a character can take a quest, and the quest's state for dialogue conditions and markers. Pure. */
public final class QuestRules {

    /** Why a quest cannot be accepted (in the order they are checked and shown). */
    public enum Block {
        ACTIVE, DONE, COOLDOWN, LEVEL, MAX_LEVEL, CLASS, PREREQUISITE, FLAG, NO_FLAG, FULL
    }

    /** What the rules need to know about the character. */
    public interface View {
        int level();

        String classId();

        boolean active(String questId);

        /** Times turned in (0 = never). */
        int completions(String questId);

        /** Epoch millis of the last turn-in (0 = never). */
        long lastCompletion(String questId);

        int flag(String key);

        int activeCount();
    }

    private QuestRules() {
    }

    /** Requirement problems that would stop an accept right now (empty = it can be accepted). */
    public static List<Block> blocks(QuestDef d, View v, ResetSchedule schedule, long now, int maxActive) {
        List<Block> out = new ArrayList<>();
        if (v.active(d.id())) {
            out.add(Block.ACTIVE);
            return out;
        }
        Block repeat = repeat(d, v, schedule, now);
        if (repeat != null) out.add(repeat);
        out.addAll(requirements(d.requires(), v));
        if (out.isEmpty() && v.activeCount() >= maxActive) out.add(Block.FULL);
        return out;
    }

    /** Requirement checks alone (level, class, previous quests, flags). */
    public static List<Block> requirements(Requirements r, View v) {
        List<Block> out = new ArrayList<>();
        if (v.level() < r.level()) out.add(Block.LEVEL);
        if (r.maxLevel() > 0 && v.level() > r.maxLevel()) out.add(Block.MAX_LEVEL);
        if (!r.classes().isEmpty() && (v.classId() == null || !r.classes().contains(v.classId()))) out.add(Block.CLASS);
        for (String q : r.quests()) {
            if (v.completions(q) <= 0) {
                out.add(Block.PREREQUISITE);
                break;
            }
        }
        for (Map.Entry<String, Integer> f : r.flags().entrySet()) {
            if (v.flag(f.getKey()) < f.getValue()) {
                out.add(Block.FLAG);
                break;
            }
        }
        for (String f : r.noFlags()) {
            if (v.flag(f) != 0) {
                out.add(Block.NO_FLAG);
                break;
            }
        }
        return out;
    }

    /** DONE / COOLDOWN when a turned-in quest cannot be taken again yet, null when it can (or was never done). */
    public static Block repeat(QuestDef d, View v, ResetSchedule schedule, long now) {
        if (v.completions(d.id()) <= 0) return null;
        long last = v.lastCompletion(d.id());
        return switch (d.repeat()) {
            case NONE -> Block.DONE;
            case ALWAYS -> null;
            case DAILY -> last >= schedule.dailyStart(now) ? Block.COOLDOWN : null;
            case WEEKLY -> last >= schedule.weeklyStart(now) ? Block.COOLDOWN : null;
        };
    }

    /**
     * State of a (non-bounty) quest. A quest blocked only by the active-quest limit still reads AVAILABLE (the
     * accept then explains the limit).
     */
    public static QuestState state(QuestDef d, View v, ResetSchedule schedule, long now, boolean ready) {
        if (v.active(d.id())) return ready ? QuestState.READY : QuestState.ACTIVE;
        if (repeat(d, v, schedule, now) != null) return QuestState.COMPLETED;
        return requirements(d.requires(), v).isEmpty() ? QuestState.AVAILABLE : QuestState.LOCKED;
    }

    /**
     * True when the giver should show the quest as coming soon: every requirement except the level is met and the
     * character is at most {@code window} levels short (the journal's "곧 받을 수 있음" list).
     */
    public static boolean nearlyAvailable(QuestDef d, View v, int window) {
        List<Block> b = requirements(d.requires(), v);
        return b.size() == 1 && b.getFirst() == Block.LEVEL && d.requires().level() - v.level() <= window;
    }
}
