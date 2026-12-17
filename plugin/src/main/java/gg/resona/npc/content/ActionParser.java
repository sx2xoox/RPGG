package gg.resona.npc.content;

import gg.resona.core.content.ContentManager;
import gg.resona.npc.model.Action;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Parses {@code actions:} lists. Each entry is a map whose first key is the action type:
 * <pre>
 * - set_flag: key            (value: N, default 1)
 * - add_flag: key            (by: N, default 1)
 * - clear_flag: key
 * - give_item: item_id       amount: N   once: flag_key (required)
 * - open: shop               id: outfitter (any further keys are passed to the hook)
 * - quest_accept: quest_id
 * - quest_turnin: quest_id
 * - teleport: {anchor: lighthouse} | {waystone: fields_wayside}
 * - command: "rpgzone unlock &lt;player&gt; fields_wayside"
 * - sound: minecraft:block.bell.use   pitch: 1.2
 * </pre>
 */
public final class ActionParser {

    private ActionParser() {
    }

    public static List<Action> parseList(Object raw, String path, Problems p) {
        Object o = Plain.of(raw);
        List<Action> out = new ArrayList<>();
        if (o == null) return out;
        List<?> l = Plain.list(o);
        if (l == null) {
            Map<String, Object> single = Plain.map(o);
            if (single == null) {
                p.error(path, "actions must be a list");
                return out;
            }
            l = List.of(single);
        }
        for (int i = 0; i < l.size(); i++) {
            Action a = parse(l.get(i), path + "[" + i + "]", p);
            if (a != null) out.add(a);
        }
        return out;
    }

    static Action parse(Object o, String path, Problems p) {
        Map<String, Object> m = Plain.map(o);
        if (m == null || m.isEmpty()) {
            p.error(path, "action must be a map like {set_flag: key}");
            return null;
        }
        Map.Entry<String, Object> head = m.entrySet().iterator().next();
        String type = head.getKey();
        Object v = head.getValue();
        String w = path + "." + type;
        switch (type) {
            case "set_flag" -> {
                String k = ConditionParser.id(v, w, p);
                Integer val = m.containsKey("value") ? Plain.integer(m.get("value")) : Integer.valueOf(1);
                if (k == null) return null;
                if (val == null || val < 0) {
                    p.error(path + ".value", "value must be a non-negative integer");
                    return null;
                }
                return new Action.SetFlag(k, val);
            }
            case "add_flag" -> {
                String k = ConditionParser.id(v, w, p);
                Integer by = m.containsKey("by") ? Plain.integer(m.get("by")) : Integer.valueOf(1);
                if (k == null) return null;
                if (by == null || by == 0) {
                    p.error(path + ".by", "by must be a non-zero integer");
                    return null;
                }
                return new Action.AddFlag(k, by);
            }
            case "clear_flag" -> {
                String k = ConditionParser.id(v, w, p);
                return k == null ? null : new Action.ClearFlag(k);
            }
            case "give_item" -> {
                String id = ConditionParser.id(v, w, p);
                Integer amount = m.containsKey("amount") ? Plain.integer(m.get("amount")) : Integer.valueOf(1);
                Object once = m.get("once");
                if (id == null) return null;
                if (amount == null || amount < 1 || amount > 64) {
                    p.error(path + ".amount", "amount must be 1..64");
                    return null;
                }
                if (once == null) {
                    p.error(path + ".once", "give_item needs once: <flag> so the reward is given only once per character");
                    return null;
                }
                String onceKey = ConditionParser.id(once, path + ".once", p);
                return onceKey == null ? null : new Action.GiveItem(id, amount, onceKey);
            }
            case "open" -> {
                String target = ConditionParser.id(v, w, p);
                if (target == null) return null;
                Map<String, String> args = new LinkedHashMap<>();
                for (Map.Entry<String, Object> e : m.entrySet()) {
                    if (e.getKey().equals("open")) continue;
                    if (!Plain.scalar(e.getValue())) {
                        p.error(path + "." + e.getKey(), "open arguments must be scalars");
                        continue;
                    }
                    args.put(e.getKey(), String.valueOf(e.getValue()));
                }
                return new Action.Open(target, args);
            }
            case "quest_accept", "quest_turnin" -> {
                String q = ConditionParser.id(v, w, p);
                if (q == null) return null;
                return type.equals("quest_accept") ? new Action.QuestAccept(q) : new Action.QuestTurnIn(q);
            }
            case "teleport" -> {
                Map<String, Object> t = Plain.map(v);
                String anchor = t == null ? null : Plain.str(t.get("anchor"));
                String way = t == null ? null : Plain.str(t.get("waystone"));
                if ((anchor == null) == (way == null)) {
                    p.error(w, "teleport needs exactly one of {anchor: name} or {waystone: id}");
                    return null;
                }
                if (way != null && !ContentManager.ID_PATTERN.matcher(way).matches()) {
                    p.error(w + ".waystone", "invalid waystone id '" + way + "'");
                    return null;
                }
                return new Action.Teleport(anchor, way);
            }
            case "command" -> {
                String c = Plain.str(v);
                if (c == null || c.isBlank()) {
                    p.error(w, "command text missing");
                    return null;
                }
                return new Action.Command(c.strip());
            }
            case "sound" -> {
                String key = Plain.str(v);
                Double pitch = m.containsKey("pitch") ? Plain.number(m.get("pitch")) : Double.valueOf(1.0);
                if (key == null || !net.kyori.adventure.key.Key.parseable(key)) {
                    p.error(w, "invalid sound key '" + v + "'");
                    return null;
                }
                if (pitch == null || pitch < 0.5 || pitch > 2.0) {
                    p.error(path + ".pitch", "pitch must be 0.5..2.0");
                    return null;
                }
                return new Action.Sound(key, pitch.floatValue());
            }
            default -> {
                p.error(w, "unknown action '" + type + "' (set_flag, add_flag, clear_flag, give_item, open, quest_accept, "
                        + "quest_turnin, teleport, command, sound)");
                return null;
            }
        }
    }
}
