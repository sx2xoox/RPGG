package gg.resona.quest.content;

import gg.resona.core.content.ContentIssues;
import gg.resona.quest.model.DialogueRef;
import gg.resona.quest.model.Objective;
import gg.resona.quest.model.ObjectiveType;
import gg.resona.quest.model.QuestDef;
import gg.resona.quest.model.QuestType;
import gg.resona.quest.model.RewardItem;
import gg.resona.quest.model.Scene;
import gg.resona.quest.model.SceneChoice;
import gg.resona.quest.model.Stage;
import gg.resona.quest.model.Target;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Cross-reference checks of quests and bounties after all content loaded: NPCs, dialogues, mobs, items, zones,
 * points of interest, waystones, skills, factions, prerequisite cycles and label widths. A lookup that answers
 * {@code true} stands for a module that is not running (nothing to check against).
 */
public final class QuestValidator {

    /** Pixel width of a response bar label on the dialogue screen. */
    public static final int LABEL_WIDTH = 137;

    public interface Lookup {
        boolean npc(String id);

        /** The NPC's own dialogue has a node with {@code extensions: true} (where quest choices appear). */
        boolean npcTakesQuests(String id);

        boolean dialogue(String id, @Nullable String node);

        boolean mob(String id);

        boolean item(String id);

        /** Gear (weapon, armor, accessory, relic): generated with an item level and rarity. */
        boolean gear(String id);

        boolean zone(String id);

        /** Canonical id of a zone id or alias (null when unknown); quests must name canonical ids. */
        @Nullable String canonicalZone(String id);

        /** Level range of a zone, null when unknown. */
        int @Nullable [] zoneLevels(String id);

        boolean poi(String id);

        boolean waystone(String id);

        boolean skill(String id);

        /** Crafting recipe id (professions); true when no profession module runs. */
        boolean recipe(String id);

        boolean classId(String id);

        boolean faction(String id);

        boolean title(String id);

        /** Some running module fires this objective's activity (CRAFT needs professions, DUNGEON_CLEAR dungeons). */
        boolean emitted(ObjectiveType type);

        /** Pixel width of a plain label in the screen body font. */
        int labelWidth(String miniMessage);
    }

    private QuestValidator() {
    }

    public static void validate(Map<String, QuestDef> quests, Lookup l, ContentIssues issues) {
        for (QuestDef q : quests.values()) {
            String w = (q.type().bounty() ? "bounties:" : "quests:") + q.id();
            if (q.giver() != null && !l.npc(q.giver())) issues.error(w + ".giver", "unknown npc '" + q.giver() + "'");
            else if (q.giver() != null && !q.autoAccept() && !l.npcTakesQuests(q.giver())) {
                issues.warn(w + ".giver", "npc '" + q.giver() + "' has no dialogue node with extensions: true");
            }
            if (q.turnIn() != null && !l.npc(q.turnIn())) issues.error(w + ".turn_in", "unknown npc '" + q.turnIn() + "'");
            else if (q.turnIn() != null && !l.npcTakesQuests(q.turnIn())) {
                issues.warn(w + ".turn_in", "npc '" + q.turnIn() + "' has no dialogue node with extensions: true");
            }
            if (q.zone() != null) zone(w + ".zone", q.zone(), l, issues);
            for (String pre : q.requires().quests()) {
                if (pre.equals(q.id())) issues.error(w + ".requires", "a quest cannot require itself");
                else if (!quests.containsKey(pre)) issues.error(w + ".requires", "unknown quest '" + pre + "'");
            }
            for (String c : q.requires().classes()) if (!l.classId(c)) issues.error(w + ".requires.classes", "unknown class '" + c + "'");
            if (l.labelWidth(q.title()) > LABEL_WIDTH) {
                issues.warn(w + ".title", "title wider than a dialogue response (" + l.labelWidth(q.title()) + " > " + LABEL_WIDTH + " px)");
            }
            scene(w + ".offer", q.offer(), l, issues);
            scene(w + ".progress", q.progress(), l, issues);
            scene(w + ".complete", q.complete(), l, issues);
            for (Stage st : q.stages()) stage(w + ".stages." + st.id(), q, st, l, issues);
            rewards(w + ".rewards", q, l, issues);
            if (q.type().bounty() && q.bounty() != null && q.zone() != null) {
                int[] range = l.zoneLevels(q.zone());
                if (range != null && (q.bounty().levelMax() < range[0] || q.bounty().levelMin() > range[1])) {
                    issues.warn(w + ".levels", "levels outside the zone's range " + range[0] + "-" + range[1]);
                }
            }
            if (q.type() == QuestType.MAIN && q.repeatable()) issues.error(w + ".repeat", "main quests are not repeatable");
        }
        cycles(quests, issues);
        branches(quests, issues);
    }

    /**
     * Stage conditions must name a value some quest actually sets (a scene choice or a reward), otherwise the branch
     * can never be taken (or is always skipped) — almost always a typo.
     */
    static void branches(Map<String, QuestDef> quests, ContentIssues issues) {
        Map<String, java.util.Set<Integer>> set = new java.util.HashMap<>();
        for (QuestDef q : quests.values()) {
            List<Scene> scenes = new ArrayList<>(List.of(q.offer(), q.progress(), q.complete()));
            for (Stage st : q.stages()) for (Objective o : st.objectives()) if (o.scene() != null) scenes.add(o.scene());
            for (Scene sc : scenes) {
                if (sc == null) continue;
                for (SceneChoice c : sc.choices()) {
                    c.flags().forEach((k, v) -> set.computeIfAbsent(k, x -> new java.util.HashSet<>()).add(v));
                }
            }
            q.rewards().flags().forEach((k, v) -> set.computeIfAbsent(k, x -> new java.util.HashSet<>()).add(v));
        }
        for (QuestDef q : quests.values()) {
            String w = (q.type().bounty() ? "bounties:" : "quests:") + q.id();
            for (Stage st : q.stages()) {
                if (st.when() == null) continue;
                st.when().flags().forEach((k, v) -> {
                    java.util.Set<Integer> vals = set.get(k);
                    if (vals == null) issues.warn(w + ".stages." + st.id() + ".when", "no quest sets flag '" + k + "'");
                    else if (!vals.contains(v)) issues.warn(w + ".stages." + st.id() + ".when", "no quest sets " + k + " = " + v + " (set: " + vals + ")");
                });
                for (String k : st.when().noFlags()) {
                    if (!set.containsKey(k)) issues.warn(w + ".stages." + st.id() + ".when", "no quest sets flag '" + k + "'");
                }
            }
        }
    }

    private static void stage(String w, QuestDef q, Stage st, Lookup l, ContentIssues issues) {
        ref(w + ".start_dialogue", st.startDialogue(), l, issues);
        ref(w + ".end_dialogue", st.endDialogue(), l, issues);
        target(w + ".marker", st.marker(), l, issues);
        for (Objective o : st.objectives()) {
            String ow = w + "." + o.id();
            if (!l.emitted(o.type())) issues.warn(ow, "no running module fires " + o.type().id() + " activity yet");
            for (String k : o.keys()) {
                switch (o.type()) {
                    case KILL -> {
                        if (!l.mob(k)) issues.error(ow, "unknown mob '" + k + "'");
                    }
                    case COLLECT, ENHANCE -> {
                        if (!l.item(k)) issues.error(ow, "unknown item '" + k + "'");
                    }
                    case TALK -> {
                        if (!l.npc(k)) issues.error(ow, "unknown npc '" + k + "'");
                        else if (o.scene() != null && !l.npcTakesQuests(k)) {
                            issues.warn(ow, "npc '" + k + "' has no dialogue node with extensions: true (the scene cannot open)");
                        }
                    }
                    case REACH -> {
                        if (k.startsWith("poi:")) {
                            if (!l.poi(k.substring(4))) issues.error(ow, "unknown poi '" + k.substring(4) + "'");
                        } else {
                            zone(ow, k, l, issues);
                        }
                    }
                    case INTERACT -> {
                        if (k.startsWith("waystone:")) {
                            if (!l.waystone(k.substring(9))) issues.error(ow, "unknown waystone '" + k.substring(9) + "'");
                        } else {
                            issues.warn(ow, "interact key '" + k + "' is not fired by any bundled module");
                        }
                    }
                    case SKILL_CAST -> {
                        if (!l.skill(k)) issues.error(ow, "unknown skill '" + k + "'");
                    }
                    case CRAFT -> {
                        if (!l.recipe(k)) issues.error(ow, "unknown recipe '" + k + "'");
                    }
                    case GATHER, DUNGEON_CLEAR, LEVEL_UP -> {
                    }
                }
            }
            for (String z : o.zones()) zone(ow + ".zone", z, l, issues);
            target(ow + ".marker", o.marker(), l, issues);
            if (o.scene() != null) scene(ow + ".scene", o.scene(), l, issues);
            if (o.type() == ObjectiveType.KILL && o.keys().isEmpty() && o.zones().isEmpty() && o.ranks().isEmpty() && o.tags().isEmpty()
                    && !q.type().bounty()) {
                issues.warn(ow, "kills of anything anywhere count");
            }
        }
    }

    private static void scene(String w, Scene s, Lookup l, ContentIssues issues) {
        if (s == null || s.isEmpty()) return;
        if (s.npc() != null && !l.npc(s.npc())) issues.error(w + ".npc", "unknown npc '" + s.npc() + "'");
        for (SceneChoice c : s.choices()) {
            int width = l.labelWidth(c.label());
            if (width > LABEL_WIDTH) issues.error(w + ".choices", "label '" + c.label() + "' is " + width + " px (max " + LABEL_WIDTH + ")");
            for (String f : c.reputation().keySet()) if (!l.faction(f)) issues.error(w + ".choices", "unknown faction '" + f + "'");
            for (RewardItem r : c.rewards().items()) if (!l.item(r.item())) issues.error(w + ".choices.rewards", "unknown item '" + r.item() + "'");
            for (String t : c.rewards().titles()) if (!l.title(t)) issues.error(w + ".choices.rewards", "unknown title '" + t + "'");
        }
    }

    private static void ref(String w, DialogueRef r, Lookup l, ContentIssues issues) {
        if (r == null) return;
        if (!l.npc(r.npc())) issues.error(w, "unknown npc '" + r.npc() + "'");
        if (!l.dialogue(r.dialogue(), r.node())) {
            issues.error(w, "unknown dialogue '" + r.dialogue() + "'" + (r.node() == null ? "" : " node '" + r.node() + "'"));
        }
    }

    private static void target(String w, Target t, Lookup l, ContentIssues issues) {
        if (t == null) return;
        boolean ok = switch (t.kind()) {
            case NPC -> l.npc(t.id());
            case POI -> l.poi(t.id());
            case WAYSTONE -> l.waystone(t.id());
            case LOCATION -> true;
        };
        if (!ok) issues.error(w, "unknown " + t.kind().id() + " '" + t.id() + "'");
    }

    private static void rewards(String w, QuestDef q, Lookup l, ContentIssues issues) {
        check(w + ".items", q.rewards().items(), l, issues, false);
        check(w + ".choice", q.rewards().choice(), l, issues, true);
        for (String f : q.rewards().reputation().keySet()) if (!l.faction(f)) issues.error(w + ".reputation", "unknown faction '" + f + "'");
        for (String t : q.rewards().titles()) if (!l.title(t)) issues.error(w + ".titles", "unknown title '" + t + "'");
    }

    private static void check(String w, List<RewardItem> items, Lookup l, ContentIssues issues, boolean choice) {
        for (RewardItem i : items) {
            if (!l.item(i.item())) {
                issues.error(w, "unknown item '" + i.item() + "'");
                continue;
            }
            boolean gear = l.gear(i.item());
            if (choice && !gear) issues.error(w, "choice rewards are gear ('" + i.item() + "' is not)");
            if (!gear && (i.rarity() != null || i.itemLevel() > 0)) issues.warn(w, "rarity / item_level ignored for '" + i.item() + "'");
            if (gear && i.amount() > 1) issues.warn(w, "gear is given one at a time ('" + i.item() + "')");
        }
    }

    /** Prerequisite cycles make quests that can never be offered. */
    private static void cycles(Map<String, QuestDef> quests, ContentIssues issues) {
        Map<String, Integer> state = new HashMap<>();
        Set<String> reported = new HashSet<>();
        for (String id : quests.keySet()) visit(id, quests, state, reported, issues);
    }

    private static boolean visit(String id, Map<String, QuestDef> quests, Map<String, Integer> state, Set<String> reported,
                                 ContentIssues issues) {
        Integer s = state.get(id);
        if (s != null) return s == 1;
        QuestDef q = quests.get(id);
        if (q == null) return false;
        state.put(id, 1);
        for (String pre : q.requires().quests()) {
            if (visit(pre, quests, state, reported, issues) && reported.add(id)) {
                issues.error("quests:" + id + ".requires", "prerequisite cycle through '" + pre + "'");
            }
        }
        state.put(id, 2);
        return false;
    }

    /** Zone references must be canonical ids: activities and the zone module report canonical ids, not aliases. */
    private static void zone(String where, String id, Lookup l, ContentIssues issues) {
        if (!l.zone(id)) {
            issues.error(where, "unknown zone '" + id + "'");
            return;
        }
        String c = l.canonicalZone(id);
        if (c != null && !c.equals(id)) issues.error(where, "zone '" + id + "' is an alias; write '" + c + "'");
    }
}
