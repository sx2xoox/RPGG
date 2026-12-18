package gg.resona.npc.content;

import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentManager;
import gg.resona.core.content.ContentParser;
import gg.resona.npc.model.Action;
import gg.resona.npc.model.Choice;
import gg.resona.npc.model.Condition;
import gg.resona.npc.model.DialogueDef;
import gg.resona.npc.model.DialogueNode;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Parses {@code content/dialogues/*.yml}. Format: docs/modules/npc.md §3.2. */
public final class DialogueParser implements ContentParser<DialogueDef> {

    /** {@code goto} value that ends the conversation. */
    public static final String END = "end";

    @Override
    public DialogueDef parse(String id, ConfigurationSection s, ContentContext ctx) {
        Problems p = new Problems(ctx.issues(), ctx.file());
        Map<String, Object> m = Plain.map(Plain.of(s));
        return parse(id, m, p);
    }

    /** Parses a dialogue from plain maps (also used by tests). */
    public static DialogueDef parse(String id, Map<String, Object> m, Problems p) {
        String npc = m.containsKey("npc") ? ConditionParser.id(m.get("npc"), id + ".npc", p) : null;
        List<DialogueDef.Entry> entries;
        Object start = m.get("start");
        if (start == null) {
            p.error(id + ".start", "start node missing");
            entries = List.of();
        } else {
            entries = entries(start, id + ".start", p);
        }
        Map<String, DialogueNode> nodes = new LinkedHashMap<>();
        Map<String, Object> nm = Plain.map(m.get("nodes"));
        if (nm == null) {
            p.error(id + ".nodes", "nodes missing");
        } else {
            for (Map.Entry<String, Object> e : nm.entrySet()) {
                String nid = e.getKey();
                String w = id + ".nodes." + nid;
                if (!ContentManager.ID_PATTERN.matcher(nid).matches() || nid.equals(END)) {
                    p.error(w, "invalid node id (lower_snake_case, not 'end')");
                    continue;
                }
                Map<String, Object> n = Plain.map(e.getValue());
                if (n == null) {
                    p.error(w, "node must be a map");
                    continue;
                }
                nodes.put(nid, node(nid, n, w, p));
            }
        }
        return new DialogueDef(id, npc, entries, nodes);
    }

    /** A node id, or a list of node ids / {if, node} entries (start entries and router branches). */
    private static List<DialogueDef.Entry> entries(Object raw, String path, Problems p) {
        List<DialogueDef.Entry> entries = new ArrayList<>();
        if (Plain.scalar(raw)) {
            entries.add(new DialogueDef.Entry(Condition.TRUE, String.valueOf(raw)));
            return entries;
        }
        List<?> l = Plain.list(raw);
        if (l == null) {
            p.error(path, "must be a node id or a list of {if, node}");
            return entries;
        }
        for (int i = 0; i < l.size(); i++) {
            String w = path + "[" + i + "]";
            Object e = l.get(i);
            if (Plain.scalar(e)) {
                entries.add(new DialogueDef.Entry(Condition.TRUE, String.valueOf(e)));
                continue;
            }
            Map<String, Object> em = Plain.map(e);
            if (em == null || em.get("node") == null) {
                p.error(w, "entry needs node:");
                continue;
            }
            for (String k : em.keySet()) if (!k.equals("if") && !k.equals("node")) p.warn(w + "." + k, "unknown key (if, node)");
            entries.add(new DialogueDef.Entry(ConditionParser.parse(em.get("if"), w + ".if", p), String.valueOf(em.get("node"))));
        }
        return entries;
    }

    private static DialogueNode node(String id, Map<String, Object> n, String w, Problems p) {
        String speaker = n.containsKey("speaker") ? ConditionParser.id(n.get("speaker"), w + ".speaker", p) : null;
        String text = text(n.get("text"));
        List<Action> onEnter = ActionParser.parseList(n.get("actions"), w + ".actions", p);
        List<Choice> choices = new ArrayList<>();
        Object cr = n.get("choices");
        if (cr != null) {
            List<?> cl = Plain.list(cr);
            if (cl == null) p.error(w + ".choices", "choices must be a list");
            else for (int i = 0; i < cl.size(); i++) {
                Choice c = choice(cl.get(i), w + ".choices[" + i + "]", p);
                if (c != null) choices.add(c);
            }
        }
        String next = Plain.str(n.get("next"));
        if (END.equals(next)) next = null;
        boolean ext = Boolean.TRUE.equals(n.get("extensions"));
        List<DialogueDef.Entry> branch = n.containsKey("branch") ? entries(n.get("branch"), w + ".branch", p) : List.of();
        String mood = Plain.str(n.get("mood"));
        if (mood != null && !DialogueNode.MOODS.contains(mood)) {
            p.warn(w + ".mood", "unknown mood '" + mood + "' (" + String.join(", ", DialogueNode.MOODS) + "); default face used");
            mood = null;
        }
        for (String k : n.keySet()) {
            if (!List.of("speaker", "text", "actions", "choices", "next", "extensions", "branch", "mood").contains(k)) {
                p.warn(w + "." + k, "unknown node key");
            }
        }
        return new DialogueNode(id, speaker, text, onEnter, choices, next, ext, branch, mood);
    }

    private static Choice choice(Object o, String w, Problems p) {
        Map<String, Object> c = Plain.map(o);
        if (c == null) {
            p.error(w, "choice must be a map with text:");
            return null;
        }
        String text = text(c.get("text"));
        List<String> tip = Plain.strings(c.get("tooltip"));
        if (tip == null) {
            p.error(w + ".tooltip", "tooltip must be a string or a list of strings");
            tip = List.of();
        }
        Condition cond = ConditionParser.parse(c.get("if"), w + ".if", p);
        boolean locked = Boolean.TRUE.equals(c.get("locked"));
        if (locked && Condition.isTrue(cond)) p.warn(w + ".locked", "locked has no effect without if:");
        List<Action> actions = ActionParser.parseList(c.get("actions"), w + ".actions", p);
        String next = Plain.str(c.get("goto"));
        if (END.equals(next)) next = null;
        for (String k : c.keySet()) {
            if (!List.of("text", "tooltip", "if", "locked", "actions", "goto").contains(k)) p.warn(w + "." + k, "unknown choice key");
        }
        return new Choice(text, tip, cond, locked, actions, next);
    }

    /** Text with YAML line breaks turned into paragraph breaks; trailing breaks dropped. */
    static String text(Object o) {
        String s = Plain.str(o);
        if (s == null) return null;
        String t = s.strip().replace("\r", "");
        return t.replace("\n", "<newline>");
    }
}
