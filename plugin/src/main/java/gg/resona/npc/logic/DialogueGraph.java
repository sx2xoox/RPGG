package gg.resona.npc.logic;

import gg.resona.npc.model.Action;
import gg.resona.npc.model.Choice;
import gg.resona.npc.model.Condition;
import gg.resona.npc.model.DialogueDef;
import gg.resona.npc.model.DialogueNode;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Structural checks of one conversation graph: dangling links (errors), unreachable nodes (warnings), choice
 * limits, a fallback entry, and choices that both leave the conversation and name a next node.
 */
public final class DialogueGraph {

    /** Most responses a dialogue screen shows. */
    public static final int MAX_CHOICES = 4;

    public record Problem(boolean error, String where, String message) {
    }

    private DialogueGraph() {
    }

    public static List<Problem> check(DialogueDef d) {
        List<Problem> out = new ArrayList<>();
        String base = d.id();
        if (d.nodes().isEmpty()) {
            out.add(new Problem(true, base, "dialogue has no nodes"));
            return out;
        }
        if (d.entries().isEmpty()) {
            out.add(new Problem(true, base + ".start", "no start node"));
        } else {
            entries(d, d.entries(), base + ".start", out);
        }
        for (DialogueNode n : d.nodes().values()) {
            String w = base + ".nodes." + n.id();
            if (n.router()) {
                if (n.text() != null && !n.text().isBlank()) out.add(new Problem(true, w + ".text", "a branch node shows nothing; move the text to its targets"));
                if (!n.choices().isEmpty() || n.next() != null || n.extensions()) {
                    out.add(new Problem(true, w + ".branch", "a branch node has no choices, next or extensions"));
                }
                if (n.onEnter().stream().anyMatch(Action::leaves)) {
                    out.add(new Problem(true, w + ".actions", "open/teleport belong on a choice, not on entering a node"));
                }
                entries(d, n.branch(), w + ".branch", out);
                if (n.branch().stream().anyMatch(e -> e.node().equals(n.id()))) {
                    out.add(new Problem(true, w + ".branch", "a branch node cannot lead to itself"));
                }
                continue;
            }
            if (n.text() == null || n.text().isBlank()) out.add(new Problem(true, w + ".text", "empty text"));
            int cap = n.extensions() ? MAX_CHOICES - 1 : MAX_CHOICES;
            if (n.choices().size() > cap) {
                out.add(new Problem(true, w + ".choices", n.choices().size() + " choices, at most " + cap
                        + (n.extensions() ? " (one row is kept for extension choices)" : "")));
            }
            if (!n.choices().isEmpty() && n.next() != null) {
                out.add(new Problem(true, w + ".next", "a node has either choices or next, not both"));
            }
            if (n.next() != null && !d.nodes().containsKey(n.next())) {
                out.add(new Problem(true, w + ".next", "unknown node '" + n.next() + "'"));
            }
            if (n.onEnter().stream().anyMatch(Action::leaves)) {
                out.add(new Problem(true, w + ".actions", "open/teleport belong on a choice, not on entering a node"));
            }
            for (int i = 0; i < n.choices().size(); i++) {
                Choice c = n.choices().get(i);
                String cw = w + ".choices[" + i + "]";
                if (c.text() == null || c.text().isBlank()) out.add(new Problem(true, cw + ".text", "empty label"));
                if (c.next() != null && !d.nodes().containsKey(c.next())) {
                    out.add(new Problem(true, cw + ".goto", "unknown node '" + c.next() + "'"));
                }
                if (c.next() != null && c.leaves()) {
                    out.add(new Problem(true, cw + ".goto", "a choice that opens a menu or teleports ends the conversation; remove goto"));
                }
                long leaving = c.actions().stream().filter(Action::leaves).count();
                if (leaving > 1) out.add(new Problem(true, cw + ".actions", "at most one open/teleport action per choice"));
            }
        }
        String loop = branchLoop(d);
        if (loop != null) {
            out.add(new Problem(true, base + ".nodes." + loop + ".branch", "branch nodes lead to each other in a loop without showing anything"));
        }
        for (String id : unreachable(d)) {
            out.add(new Problem(false, base + ".nodes." + id, "unreachable from the start entries"));
        }
        return out;
    }

    private static void entries(DialogueDef d, List<DialogueDef.Entry> entries, String where, List<Problem> out) {
        boolean fallback = false;
        for (int i = 0; i < entries.size(); i++) {
            DialogueDef.Entry e = entries.get(i);
            if (!d.nodes().containsKey(e.node())) {
                out.add(new Problem(true, where + "[" + i + "]", "unknown node '" + e.node() + "'"));
            }
            if (Condition.isTrue(e.condition())) {
                fallback = true;
                if (i < entries.size() - 1) {
                    out.add(new Problem(false, where + "[" + i + "]", "unconditional entry hides the entries after it"));
                }
            }
        }
        if (!fallback) out.add(new Problem(true, where, "last entry must be unconditional (fallback)"));
    }

    /** A branch node on a cycle made only of branch nodes (the conversation would hop forever), or null. */
    public static String branchLoop(DialogueDef d) {
        Set<String> done = new LinkedHashSet<>();
        for (DialogueNode n : d.nodes().values()) {
            if (!n.router() || done.contains(n.id())) continue;
            String hit = loopFrom(d, n.id(), new LinkedHashSet<>(), done);
            if (hit != null) return hit;
        }
        return null;
    }

    private static String loopFrom(DialogueDef d, String id, Set<String> path, Set<String> done) {
        DialogueNode n = d.nodes().get(id);
        if (n == null || !n.router() || done.contains(id)) return null;
        if (!path.add(id)) return id;
        for (DialogueDef.Entry e : n.branch()) {
            String hit = loopFrom(d, e.node(), path, done);
            if (hit != null) return hit;
        }
        path.remove(id);
        done.add(id);
        return null;
    }

    /** Node ids not reachable from any start entry (in file order). */
    public static List<String> unreachable(DialogueDef d) {
        Set<String> seen = reachable(d);
        List<String> out = new ArrayList<>();
        for (String id : d.nodes().keySet()) if (!seen.contains(id)) out.add(id);
        return out;
    }

    public static Set<String> reachable(DialogueDef d) {
        Set<String> seen = new LinkedHashSet<>();
        Deque<String> todo = new ArrayDeque<>();
        for (DialogueDef.Entry e : d.entries()) todo.add(e.node());
        while (!todo.isEmpty()) {
            String id = todo.poll();
            DialogueNode n = d.nodes().get(id);
            if (n == null || !seen.add(id)) continue;
            if (n.next() != null) todo.add(n.next());
            for (Choice c : n.choices()) if (c.next() != null) todo.add(c.next());
            for (DialogueDef.Entry e : n.branch()) todo.add(e.node());
        }
        return seen;
    }
}
