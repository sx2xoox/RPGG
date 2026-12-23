package gg.resona.npc.content;

import gg.resona.core.content.ContentIssues;
import gg.resona.core.text.Text;
import gg.resona.npc.logic.CommandWhitelist;
import gg.resona.npc.logic.DialogueGraph;
import gg.resona.npc.model.Action;
import gg.resona.npc.model.Choice;
import gg.resona.npc.model.Condition;
import gg.resona.npc.model.DialogueDef;
import gg.resona.npc.model.DialogueNode;
import gg.resona.npc.model.Equipment;
import gg.resona.npc.model.NpcDef;
import gg.resona.npc.model.Placement;
import gg.resona.ui.screen.text.FontMetrics;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Cross-reference and quality checks for NPCs and dialogues after all content is parsed. Everything the game
 * knows about (zones, items, classes, hooks) is reached through {@link Lookup} so the bundled content can be
 * validated in unit tests.
 */
public final class NpcValidator {

    /** Response label room on the dialogue screen (body font px). */
    public static final int LABEL_WIDTH = 137;
    /** Speaker plate room (heading font px). */
    public static final int SPEAKER_WIDTH = 104;
    /** Longest role line the head name plate is laid out for (Hangul syllables, spaces not counted). */
    static final int ROLE_PLATE_CHARS = 10;
    /** Header right text room (body font px), role and place together. */
    public static final int ROLE_WIDTH = 120;
    /** Sample player name for measuring texts with {@code <player>}. */
    static final String SAMPLE_NAME = "Resonant_01";

    /** What the validator may ask about the rest of the game. */
    public interface Lookup {
        boolean zone(String id);

        boolean waystone(String id);

        boolean poi(String id);

        /** Known hub anchor names, or null while the hub has not published them yet. */
        @Nullable Set<String> anchors();

        boolean item(String id);

        boolean classId(String id);

        boolean spec(String id);

        boolean sound(String key);

        boolean glyph(String name);

        /** Built-in or registered open target. */
        boolean openTarget(String name);

        /** A target other modules own (shop, bank ...): no error when its module is not installed. */
        boolean reservedOpenTarget(String name);

        /** Problem reported by the target's hook for these arguments, or null. */
        @Nullable String validateOpen(String name, Map<String, String> args);

        boolean conditionType(String type);

        boolean reservedConditionType(String type);

        @Nullable String validateCondition(String type, Map<String, String> args);

        /** Problem with a quest id (quest hook), or null (also when no hook is registered). */
        @Nullable String validateQuest(String id);

        CommandWhitelist commands();

        /** Screen font metrics for label checks, null to skip them. */
        @Nullable FontMetrics fonts();
    }

    private NpcValidator() {
    }

    public static void validate(Map<String, NpcDef> npcs, Map<String, DialogueDef> dialogues, Lookup look, ContentIssues issues) {
        Set<String> written = new HashSet<>();
        for (DialogueDef d : dialogues.values()) collectWrites(d, written);
        Set<String> usedDialogues = new HashSet<>();
        for (NpcDef n : npcs.values()) {
            String w = "npcs:" + n.id();
            if (n.dialogue() != null) {
                usedDialogues.add(n.dialogue());
                if (!dialogues.containsKey(n.dialogue())) issues.error(w + ".dialogue", "unknown dialogue '" + n.dialogue() + "'");
                if (n.voice() == null) issues.error(w + ".voice", "talkable NPCs need a voice card (docs/WRITING.md §4)");
            }
            if (n.zone() != null && !look.zone(n.zone())) issues.error(w + ".zone", "unknown zone '" + n.zone() + "'");
            placement(n, look, issues, w);
            for (Map.Entry<Equipment.Slot, Equipment> e : n.equipment().entrySet()) {
                if (e.getValue().kind() == Equipment.Kind.ITEM && !look.item(e.getValue().value())) {
                    issues.error(w + ".equipment." + e.getKey().name().toLowerCase(java.util.Locale.ROOT), "unknown item '" + e.getValue().value() + "'");
                }
            }
            if (n.roleIcon() != null && !look.glyph(n.roleIcon())) issues.warn(w + ".icon", "glyph '" + n.roleIcon() + "' not in the resource pack");
            int roleLen = plain(n.role()).replace(" ", "").codePointCount(0, plain(n.role()).replace(" ", "").length());
            if (roleLen > ROLE_PLATE_CHARS) {
                issues.warn(w + ".role", "role is " + roleLen + " characters, the name plate expects at most " + ROLE_PLATE_CHARS
                        + " (docs/modules/npc_presentation.md §4.1)");
            }
            FontMetrics f = look.fonts();
            if (f != null) {
                int nw = f.heading().width(plain(n.name()));
                if (nw > SPEAKER_WIDTH) issues.warn(w + ".name", "name is " + nw + " px, the speaker plate holds " + SPEAKER_WIDTH);
                String right = n.place().isBlank() ? plain(n.role()) : plain(n.place());
                int rw = f.body().width(right);
                if (rw > ROLE_WIDTH) issues.warn(w + ".place", "header text is " + rw + " px, room is " + ROLE_WIDTH);
            }
        }
        for (DialogueDef d : dialogues.values()) {
            String w = "dialogues:" + d.id();
            for (DialogueGraph.Problem p : DialogueGraph.check(d)) {
                if (p.error()) issues.error("dialogues:" + p.where(), p.message());
                else issues.warn("dialogues:" + p.where(), p.message());
            }
            if (d.npc() != null && !npcs.containsKey(d.npc())) issues.error(w + ".npc", "unknown npc '" + d.npc() + "'");
            if (!usedDialogues.contains(d.id())) issues.warn(w, "no NPC opens this dialogue");
            for (int i = 0; i < d.entries().size(); i++) {
                condition(d.entries().get(i).condition(), w + ".start[" + i + "].if", npcs, written, look, issues);
            }
            for (DialogueNode node : d.nodes().values()) {
                String nw = w + ".nodes." + node.id();
                if (node.speaker() != null && !npcs.containsKey(node.speaker())) {
                    issues.error(nw + ".speaker", "unknown npc '" + node.speaker() + "'");
                }
                text(node.text(), nw + ".text", look, issues);
                for (int i = 0; i < node.branch().size(); i++) {
                    condition(node.branch().get(i).condition(), nw + ".branch[" + i + "].if", npcs, written, look, issues);
                }
                for (Action a : node.onEnter()) action(a, nw + ".actions", look, issues);
                for (int i = 0; i < node.choices().size(); i++) {
                    Choice c = node.choices().get(i);
                    String cw = nw + ".choices[" + i + "]";
                    condition(c.condition(), cw + ".if", npcs, written, look, issues);
                    for (Action a : c.actions()) action(a, cw + ".actions", look, issues);
                    label(c.text(), cw + ".text", look, issues);
                    for (String t : c.tooltip()) text(t, cw + ".tooltip", look, issues);
                }
            }
        }
    }

    private static void placement(NpcDef n, Lookup look, ContentIssues issues, String w) {
        Placement p = n.placement();
        switch (p.kind()) {
            case ANCHOR -> {
                // <site>.<anchor> of a continent structure: published once the structure stands, so only the site is checked
                // here (TownNpcPlacementTest checks the anchor itself against the building plan).
                int dot = p.ref().indexOf('.');
                if (dot > 0) {
                    if (gg.resona.zone.build.Planners.get(p.ref().substring(0, dot)) == null) {
                        issues.error(w + ".location.anchor", "unknown structure in '" + p.ref() + "'");
                    }
                    return;
                }
                Set<String> known = look.anchors();
                if (known != null && !known.contains(p.ref())) issues.error(w + ".location.anchor", "unknown hub anchor '" + p.ref() + "'");
            }
            case WAYSTONE -> {
                if (!look.waystone(p.ref())) issues.error(w + ".location.waystone", "unknown waystone '" + p.ref() + "'");
            }
            case POI -> {
                if (!look.poi(p.ref())) issues.error(w + ".location.poi", "unknown point of interest '" + p.ref() + "'");
            }
            case COORDS -> {
            }
        }
    }

    private static void collectWrites(DialogueDef d, Set<String> out) {
        for (DialogueNode n : d.nodes().values()) {
            for (Action a : n.onEnter()) write(a, out);
            for (Choice c : n.choices()) for (Action a : c.actions()) write(a, out);
        }
    }

    private static void write(Action a, Set<String> out) {
        switch (a) {
            case Action.SetFlag s -> out.add(s.key());
            case Action.AddFlag s -> out.add(s.key());
            case Action.ClearFlag s -> out.add(s.key());
            case Action.GiveItem g -> out.add(g.once());
            default -> {
            }
        }
    }

    /** Flags owned by another module ({@code quest.x}, {@code tutorial.x}) are written outside dialogues. */
    static boolean external(String flag) {
        return flag.contains(".");
    }

    private static void condition(Condition c, String w, Map<String, NpcDef> npcs, Set<String> written, Lookup look,
                                  ContentIssues issues) {
        switch (c) {
            case Condition.All a -> a.terms().forEach(t -> condition(t, w, npcs, written, look, issues));
            case Condition.Any a -> a.terms().forEach(t -> condition(t, w, npcs, written, look, issues));
            case Condition.Not n -> condition(n.term(), w, npcs, written, look, issues);
            case Condition.Level l -> {
                if (l.min() < 1 || l.min() > 100 && l.min() != Integer.MAX_VALUE) issues.error(w, "level " + l.min() + " outside 1..100");
            }
            case Condition.ClassIs k -> {
                for (String id : k.classes()) if (!look.classId(id)) issues.error(w, "unknown class '" + id + "'");
            }
            case Condition.SpecIs s -> {
                for (String id : s.specs()) if (!id.equals("none") && !look.spec(id)) issues.error(w, "unknown specialization '" + id + "'");
            }
            case Condition.Flag f -> {
                if (!external(f.key()) && !written.contains(f.key())) {
                    issues.warn(w, "flag '" + f.key() + "' is never set by any dialogue (typo?)");
                }
            }
            case Condition.Met m -> {
                if (!npcs.containsKey(m.npc())) issues.error(w, "unknown npc '" + m.npc() + "'");
            }
            case Condition.Item i -> {
                if (!look.item(i.item())) issues.error(w, "unknown item '" + i.item() + "'");
            }
            case Condition.Currency cur -> {
            }
            case Condition.Discovered d -> {
                if (!look.zone(d.zone())) issues.error(w, "unknown zone '" + d.zone() + "'");
            }
            case Condition.Quest q -> {
                String err = look.validateQuest(q.quest());
                if (err != null) issues.error(w, err);
            }
            case Condition.Custom cu -> {
                if (look.conditionType(cu.type())) {
                    String err = look.validateCondition(cu.type(), cu.args());
                    if (err != null) issues.error(w, err);
                } else if (!look.reservedConditionType(cu.type())) {
                    issues.error(w, "unknown condition type '" + cu.type() + "'");
                }
            }
        }
    }

    private static void action(Action a, String w, Lookup look, ContentIssues issues) {
        switch (a) {
            case Action.GiveItem g -> {
                if (!look.item(g.item())) issues.error(w, "unknown item '" + g.item() + "'");
            }
            case Action.Open o -> {
                if (look.openTarget(o.target())) {
                    String err = look.validateOpen(o.target(), o.args());
                    if (err != null) issues.error(w, "open " + o.target() + ": " + err);
                } else if (!look.reservedOpenTarget(o.target())) {
                    issues.error(w, "unknown open target '" + o.target() + "'");
                }
            }
            case Action.QuestAccept q -> {
                String err = look.validateQuest(q.quest());
                if (err != null) issues.error(w, err);
            }
            case Action.QuestTurnIn q -> {
                String err = look.validateQuest(q.quest());
                if (err != null) issues.error(w, err);
            }
            case Action.Teleport t -> {
                if (t.waystone() != null && !look.waystone(t.waystone())) issues.error(w, "unknown waystone '" + t.waystone() + "'");
                Set<String> anchors = look.anchors();
                if (t.anchor() != null && anchors != null && !anchors.contains(t.anchor())) {
                    issues.error(w, "unknown hub anchor '" + t.anchor() + "'");
                }
            }
            case Action.Command c -> {
                if (!look.commands().allows(c.command())) {
                    issues.error(w, "command '" + c.command() + "' is not in modules/npc.yml commands.whitelist");
                }
            }
            case Action.Sound s -> {
                if (!look.sound(s.key())) issues.error(w, "unknown sound '" + s.key() + "'");
            }
            default -> {
            }
        }
    }

    private static void label(String text, String w, Lookup look, ContentIssues issues) {
        if (text == null) return;
        text(text, w, look, issues);
        FontMetrics f = look.fonts();
        if (f == null) return;
        int width = f.body().width(plain(text));
        if (width > LABEL_WIDTH) issues.warn(w, "label is " + width + " px, the response bar holds " + LABEL_WIDTH + " (cut with …)");
    }

    /** Characters the screen font cannot draw render as '?'. */
    private static void text(String text, String w, Lookup look, ContentIssues issues) {
        if (text == null) return;
        FontMetrics f = look.fonts();
        if (f == null) return;
        String s = plain(text);
        Set<String> bad = new java.util.TreeSet<>();
        for (int i = 0; i < s.length(); ) {
            int cp = s.codePointAt(i);
            i += Character.charCount(cp);
            if (cp == '\n') continue;
            if (!f.body().supports(cp)) bad.add(new String(Character.toChars(cp)));
        }
        if (!bad.isEmpty()) issues.warn(w, "characters the screen font cannot draw (shown as ?): " + String.join(" ", bad));
    }

    /** Plain text of a MiniMessage string with placeholders filled by sample values. */
    /** {@link #plain} for tests outside this package. */
    public static String plainForTest(String mm) {
        return plain(mm);
    }

    static String plain(String mm) {
        if (mm == null) return "";
        String s = mm.replace("<player>", SAMPLE_NAME).replace("<newline>", "\n");
        return Text.plain(Text.mm(s));
    }
}
