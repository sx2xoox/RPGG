package gg.resona.hud.runtime;

import io.papermc.paper.scoreboard.numbers.NumberFormat;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.Style;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Score;
import org.bukkit.scoreboard.Scoreboard;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * The right-edge sidebar: a personal scoreboard showing a title and up to {@link #MAX_LINES} lines with hidden
 * score numbers ({@link NumberFormat#blank()}) — the quest tracker on top, the party member section below it.
 * Lines are fixed score holders whose display names are the line components; a line is only re-sent when its
 * component changes. The client anchors the sidebar to the right edge at every GUI scale and resolution, unlike
 * boss bars / the action bar, which are centred and can only be offset by a fixed pixel amount.
 *
 * <p>The client sizes the sidebar to its widest line and puts the text 3 px from the right edge, so an uncapped
 * quest objective makes the board swallow a third of the screen (worse at small GUI scales, where the scaled
 * width is large but the text still ends flush with the edge and reads as clipped). Every line is therefore
 * fitted to {@code maxWidth} estimated pixels with an ellipsis and padded with a space on both sides, which
 * moves the text off both edges of the background at any scale.
 */
final class TrackerBoard {

    static final String OBJECTIVE = "resona_tracker";
    /** Lines the client draws in a sidebar; anything past this is silently dropped. */
    static final int MAX_LINES = 15;
    /** Estimated pixel width of the padding space added on each side of a line. */
    static final int PAD = 4;
    private static final String ELLIPSIS = "…";
    private static final int ELLIPSIS_WIDTH = 9;

    /**
     * Sidebar lines for the two sections. With both present a blank line and the party header separate them; with
     * only the party section the header becomes the sidebar title instead (the caller picks it), so no header line
     * is added here. Over {@link #MAX_LINES} the quest lines give way first: party health is the safety-critical
     * section and its size is bounded by the party cap.
     */
    static List<Component> compose(List<Component> tracker, List<Component> party, Component partyHeader) {
        if (party.isEmpty()) return tracker.size() <= MAX_LINES ? tracker : tracker.subList(0, MAX_LINES);
        if (tracker.isEmpty()) return party.size() <= MAX_LINES ? party : party.subList(0, MAX_LINES);
        int room = Math.max(0, MAX_LINES - party.size() - 2);
        List<Component> out = new ArrayList<>(Math.min(MAX_LINES, tracker.size() + party.size() + 2));
        out.addAll(tracker.subList(0, Math.min(room, tracker.size())));
        out.add(Component.space());
        out.add(partyHeader);
        out.addAll(party.subList(0, Math.min(party.size(), MAX_LINES - out.size())));
        return out;
    }

    private record Seg(String text, Style style) {
    }

    /** Estimated client pixel width of a sidebar line (vanilla font advances; bold adds 1 px per glyph). */
    static int estimateWidth(Component c) {
        int w = 0;
        for (Seg s : segments(c)) w += width(s.text(), s.style());
        return w;
    }

    /**
     * A line padded with a space on both sides and, when its estimated width would exceed {@code maxWidth}
     * (padding included), cut with an ellipsis. Blank separator lines pass through unchanged. Styles of the
     * kept text are preserved segment by segment.
     */
    static Component fit(Component c, int maxWidth) {
        List<Seg> segs = segments(c);
        String plain = PlainTextComponentSerializer.plainText().serialize(c);
        if (plain.isBlank()) return c;
        int budget = maxWidth - 2 * PAD;
        int total = 0;
        for (Seg s : segs) total += width(s.text(), s.style());
        List<Seg> kept = segs;
        boolean cut = total > budget;
        if (cut) {
            int room = Math.max(0, budget - ELLIPSIS_WIDTH);
            kept = new ArrayList<>();
            for (Seg s : segs) {
                if (room <= 0) break;
                String t = s.text();
                int w = width(t, s.style());
                if (w <= room) {
                    kept.add(s);
                    room -= w;
                    continue;
                }
                int end = 0;
                while (end < t.length()) {
                    int cp = t.codePointAt(end);
                    int cw = charWidth(cp, s.style());
                    if (cw > room) break;
                    room -= cw;
                    end += Character.charCount(cp);
                }
                if (end > 0) kept.add(new Seg(t.substring(0, end), s.style()));
                room = 0;
            }
            // drop trailing spaces so the ellipsis hugs the text
            while (!kept.isEmpty()) {
                Seg last = kept.getLast();
                String t = last.text().stripTrailing();
                if (!t.isEmpty()) {
                    kept.set(kept.size() - 1, new Seg(t, last.style()));
                    break;
                }
                kept.removeLast();
            }
            Style style = kept.isEmpty() ? Style.empty() : kept.getLast().style();
            kept.add(new Seg(ELLIPSIS, style));
        }
        Component out = Component.space();
        for (Seg s : kept) out = out.append(Component.text(s.text()).style(s.style()));
        return out.append(Component.space());
    }

    private static List<Seg> segments(Component c) {
        List<Seg> out = new ArrayList<>();
        collect(c, Style.empty(), out);
        return out;
    }

    private static void collect(Component c, Style parent, List<Seg> out) {
        Style style = c.style().merge(parent, Style.Merge.Strategy.IF_ABSENT_ON_TARGET);
        if (c instanceof TextComponent t) {
            if (!t.content().isEmpty()) out.add(new Seg(t.content(), style));
        } else if (c.children().isEmpty()) {
            String plain = PlainTextComponentSerializer.plainText().serialize(c);
            if (!plain.isEmpty()) out.add(new Seg(plain, style));
        }
        for (Component child : c.children()) collect(child, style, out);
    }

    private static int width(String text, Style style) {
        int w = 0;
        for (int i = 0; i < text.length(); ) {
            int cp = text.codePointAt(i);
            w += charWidth(cp, style);
            i += Character.charCount(cp);
        }
        return w;
    }

    private static int charWidth(int cp, Style style) {
        int w;
        if (cp == ' ') w = 4;
        else if (cp >= 0xE000 && cp <= 0xF8FF) w = 10;   // resource-pack icon glyph (9 px + advance gap)
        else if (isWide(cp)) w = 9;
        else if (cp == '■' || cp == '★' || cp == ELLIPSIS.charAt(0)) w = 9;
        else if (cp == '▸') w = 7;
        else if (cp == '·') w = 3;
        else if ("il.,:;!|'".indexOf(cp) >= 0) w = 2;
        else if ("()[]{}".indexOf(cp) >= 0) w = cp == '{' || cp == '}' ? 5 : 4;
        else if ("jltf".indexOf(cp) >= 0) w = cp == 't' || cp == 'f' ? 4 : 3;
        else if (cp == '%' || cp == '#' || cp == '+' || cp == '=' || cp == '&' || cp == '~') w = 7;
        else if (cp == '@') w = 8;
        else if (cp == 'm' || cp == 'M' || cp == 'W') w = 9;
        else if (cp == 'w') w = 7;
        else if (cp >= 'A' && cp <= 'Z') w = 7;
        else w = 6;
        if (cp != ' ' && style.hasDecoration(TextDecoration.BOLD)) w += 1;
        return w;
    }

    private static boolean isWide(int cp) {
        return (cp >= 0x1100 && cp <= 0x11FF) || (cp >= 0x2E80 && cp <= 0xA4CF)
                || (cp >= 0xAC00 && cp <= 0xD7A3) || (cp >= 0xF900 && cp <= 0xFAFF)
                || (cp >= 0xFE30 && cp <= 0xFE6F) || (cp >= 0xFF00 && cp <= 0xFF60)
                || (cp >= 0xFFE0 && cp <= 0xFFE6) || cp >= 0x20000;
    }

    private final Scoreboard board;
    private final Objective objective;
    private final int maxLines;
    final int maxWidth;
    private final Component[] shown;
    private Component title;

    TrackerBoard(Scoreboard board, Component title, int maxLines, int maxWidth) {
        this.board = board;
        this.maxLines = maxLines;
        this.maxWidth = maxWidth;
        this.shown = new Component[maxLines];
        this.title = fit(title, maxWidth);
        this.objective = board.registerNewObjective(OBJECTIVE, Criteria.DUMMY, this.title);
        objective.numberFormat(NumberFormat.blank());
        objective.setDisplaySlot(DisplaySlot.SIDEBAR);
    }

    Scoreboard board() {
        return board;
    }

    private static String holder(int i) {
        return "resona_line_" + i;
    }

    void title(Component t) {
        Component fitted = fit(t, maxWidth);
        if (Objects.equals(fitted, title)) return;
        title = fitted;
        objective.displayName(fitted);
    }

    /** @param drawn lines that are already sized and must not be padded or cut */
    void lines(List<Component> lines, List<Component> drawn) {
        int n = Math.min(maxLines, lines.size());
        for (int i = 0; i < maxLines; i++) {
            Component c = i >= n ? null : drawn.contains(lines.get(i)) ? lines.get(i) : fit(lines.get(i), maxWidth);
            if (Objects.equals(c, shown[i])) continue;
            if (c == null) {
                board.resetScores(holder(i));
            } else {
                Score s = objective.getScore(holder(i));
                s.setScore(maxLines - i);
                s.customName(c);
            }
            shown[i] = c;
        }
    }
}
