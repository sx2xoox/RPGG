package gg.resona.hud.dialogue;

import gg.resona.core.text.Glyphs;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Palette;
import gg.resona.core.text.Text;
import gg.resona.hud.layout.HudLine;
import gg.resona.ui.screen.text.Span;
import gg.resona.ui.screen.text.TextLayout;
import net.kyori.adventure.text.Component;

import java.util.ArrayList;
import java.util.List;

/** Builds the renderer's {@link DialogueRenderer.View} from a live session (hint labels from the lang file). */
final class DialogueHud {

    private DialogueHud() {
    }

    /** Pixel width of a pack glyph (advance − 1), 0 when it is missing. */
    static int pixelWidth(String name) {
        if (name == null || !Glyphs.has(name)) return 0;
        return HudLine.pixelWidth(Glyphs.get(name));
    }

    static Glyphs.Glyph glyph(String name) {
        return name != null && Glyphs.has(name) ? Glyphs.get(name) : null;
    }

    static Component component(DialogueRenderer r, HudLine line, DialogueSession s, int phase) {
        return r.build(r.layout(view(r, s, phase)), line, DialogueHud::glyph);
    }

    static DialogueRenderer.View view(DialogueRenderer r, DialogueSession s, int phase) {
        Scene sc = s.scene;
        DialogueFlow f = s.flow;
        String portrait = sc.hudPortrait() == null ? null : DialogueGlyphs.portrait(sc.hudPortrait());
        List<Span> name = Span.of(sc.speaker(), Palette.PRIMARY);
        List<Span> place = sc.place() == null ? null : Span.of(sc.place(), Palette.MUTED);
        List<TextLayout.Line> lines = List.of();
        List<DialogueRenderer.CardLine> card = null;
        if (s.onCard()) {
            Scene.Card c = sc.card();
            card = new ArrayList<>(3);
            card.add(new DialogueRenderer.CardLine(DialogueGlyphs.card(c.kind()), Span.of(c.title(), Palette.PRIMARY)));
            if (c.objective() != null) card.add(new DialogueRenderer.CardLine(DialogueGlyphs.CARD_OBJECTIVE, Span.of(c.objective(), Palette.TEXT)));
            if (c.reward() != null) card.add(new DialogueRenderer.CardLine(DialogueGlyphs.CARD_REWARD, Span.of(c.reward(), Palette.TEXT)));
        } else if (f.page() < s.pages.size()) {
            lines = DialoguePages.cut(s.pages.get(f.page()), f.shown(), r.body());
        }
        DialogueRenderer.Arrow arrow = DialogueRenderer.Arrow.NONE;
        if (f.state() == DialogueFlow.State.WAITING) {
            arrow = !f.lastPage() || f.hasNext() ? DialogueRenderer.Arrow.NEXT : DialogueRenderer.Arrow.END;
        }
        List<DialogueRenderer.Row> rows = new ArrayList<>(4);
        List<Span> description = null;
        boolean descLocked = false;
        if (f.state() == DialogueFlow.State.CHOOSING) {
            List<Integer> entries = f.rows();
            for (int i = 0; i < entries.size(); i++) {
                int e = entries.get(i);
                boolean sel = i == f.selectedRow();
                if (e == DialogueFlow.ROW_MORE) {
                    rows.add(new DialogueRenderer.Row(Span.of(Messages.get("npc.dialogue.more", Text.ph("count", f.remainingAfterPage())),
                            Palette.TEXT), sel, false, false));
                } else if (e == DialogueFlow.ROW_PREV) {
                    rows.add(new DialogueRenderer.Row(Span.of(Messages.get("hud.dialogue.prev"), Palette.TEXT), sel, false, false));
                } else {
                    Scene.Choice c = sc.choices().get(e);
                    Component label = c.locked() ? Messages.get("hud.dialogue.locked", Text.ph("label", Text.plain(c.label()))) : c.label();
                    rows.add(new DialogueRenderer.Row(Span.of(label, Palette.TEXT), sel, c.locked(), c.danger()));
                    // on the quest card page the card already shows the objective and the rewards: an open choice's
                    // tip (the same objective) would only repeat it and hide the key hints; a lock reason still shows
                    if (sel && c.description() != null && !(s.onCard() && !c.locked())) {
                        description = Span.of(c.description(), Palette.MUTED);
                        descLocked = c.locked();
                    }
                }
            }
        }
        List<DialogueRenderer.Hint> hints = hints(s, f, description != null);
        return new DialogueRenderer.View(name, place, portrait, lines, card, arrow, phase, rows, hints, description, descLocked);
    }

    private static List<DialogueRenderer.Hint> hints(DialogueSession s, DialogueFlow f, boolean description) {
        List<DialogueRenderer.Hint> out = new ArrayList<>(5);
        switch (f.state()) {
            case TYPING -> {
                confirm(out, s, "hud.dialogue.hint.skip");
                out.add(new DialogueRenderer.Hint(DialogueGlyphs.KEY_SHIFT, label("hud.dialogue.hint.leave")));
            }
            case WAITING -> {
                if (f.lastPage() && !f.hasNext()) {
                    confirm(out, s, "hud.dialogue.hint.close");
                } else {
                    confirm(out, s, "hud.dialogue.hint.next");
                    out.add(new DialogueRenderer.Hint(DialogueGlyphs.KEY_SHIFT, label("hud.dialogue.hint.leave")));
                }
            }
            case CHOOSING -> {
                if (description) {
                    confirm(out, s, "hud.dialogue.hint.confirm");
                } else {
                    out.add(new DialogueRenderer.Hint(DialogueGlyphs.KEY_WHEEL, label("hud.dialogue.hint.choose")));
                    out.add(new DialogueRenderer.Hint(DialogueGlyphs.KEY_1_4, null));
                    confirm(out, s, "hud.dialogue.hint.confirm");
                    out.add(new DialogueRenderer.Hint(DialogueGlyphs.KEY_SHIFT, label("hud.dialogue.hint.leave")));
                }
            }
            default -> {
            }
        }
        return out;
    }

    private static void confirm(List<DialogueRenderer.Hint> out, DialogueSession s, String key) {
        if (s.mouseHints && Glyphs.has(DialogueGlyphs.KEY_LMB)) out.add(new DialogueRenderer.Hint(DialogueGlyphs.KEY_LMB, null));
        out.add(new DialogueRenderer.Hint(DialogueGlyphs.KEY_F, label(key)));
    }

    private static String label(String key) {
        return Text.plain(Messages.get(key));
    }
}
