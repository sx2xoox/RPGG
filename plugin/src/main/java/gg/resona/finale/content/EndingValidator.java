package gg.resona.finale.content;

import gg.resona.core.content.ContentIssues;
import gg.resona.finale.model.EndingDef;

import java.util.Collection;
import java.util.function.Predicate;

/**
 * Cross checks of endings against loaded NPCs: every speaker is an NPC or a declared voice, voices do not shadow NPC
 * ids, choice labels fit the HUD response bar (13 Hangul), and the ending the finale plays ({@code velkar}) exists.
 */
public final class EndingValidator {

    /** Characters a HUD choice label holds (hud_dialogue.md: response bar ~137 px). */
    public static final int LABEL_MAX = 13;

    private EndingValidator() {
    }

    public static void validate(Collection<EndingDef> endings, Predicate<String> npc, String required, ContentIssues issues) {
        boolean found = false;
        for (EndingDef d : endings) {
            if (d.id().equals(required)) found = true;
            String w = "endings/" + d.id();
            for (String v : d.voices().keySet()) {
                if (npc.test(v)) issues.error(w + ".voices." + v, "voice id is also an NPC id");
            }
            for (EndingDef.Beat b : d.beats()) {
                String bw = w + "." + b.id();
                for (EndingDef.Line l : b.lines()) speaker(l.speaker(), d, npc, bw, issues);
                EndingDef.Choice c = b.choice();
                if (c == null) continue;
                speaker(c.speaker(), d, npc, bw + ".choice", issues);
                for (EndingDef.Option o : c.options()) {
                    if (o.label().codePointCount(0, o.label().length()) > LABEL_MAX) {
                        issues.warn(bw + ".choice", "label longer than " + LABEL_MAX + " characters: " + o.label());
                    }
                    for (EndingDef.Line l : o.reply()) speaker(l.speaker(), d, npc, bw + ".choice", issues);
                }
            }
        }
        if (!found) issues.error("endings", "missing ending '" + required + "'");
    }

    private static void speaker(String sp, EndingDef d, Predicate<String> npc, String w, ContentIssues issues) {
        if (sp == null) return;
        if (!npc.test(sp) && !d.voices().containsKey(sp)) issues.error(w, "unknown speaker '" + sp + "' (not an NPC or a voice)");
    }
}
