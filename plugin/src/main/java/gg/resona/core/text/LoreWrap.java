package gg.resona.core.text;

import gg.resona.item.render.TextWrap;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.flattener.ComponentFlattener;
import net.kyori.adventure.text.flattener.FlattenerListener;
import net.kyori.adventure.text.format.Style;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * Word wrap of styled tooltip lines. The client breaks a lore line wider than its tooltip limit (about 170 GUI
 * px) on its own, with no indent, so a nested "└ …" line or a "260% → 280%" pair splits into a stray fragment
 * at the left edge. This breaks such lines first, at spaces, keeping every span's style:
 * <ul>
 *   <li>"A → B" stays on one line (the arrow and its spaces never break);</li>
 *   <li>continuation lines hang under the text: the leading spaces and the tree mark "└ " of the first line
 *       become spaces, plus two more for a line without a tree mark.</li>
 * </ul>
 * Widths use {@link TextWrap}'s default-font advances. Pure.
 */
public final class LoreWrap {

    /**
     * Lore width the client never re-wraps. The client limit is 170 px; {@link TextWrap} counts every glyph at
     * least as wide as the client does (Hangul and digits exact, "·", "→", "└" wider), so 170 is safe.
     */
    public static final int WIDTH = 170;

    private LoreWrap() {
    }

    /** Every line of {@code lines} wrapped to {@link #WIDTH}. */
    public static List<Component> wrapAll(List<Component> lines) {
        List<Component> out = new ArrayList<>();
        for (Component c : lines) out.addAll(wrap(c, WIDTH));
        return out;
    }

    /** One styled line as one or more lines no wider than {@code maxWidth}, continuation lines hanging. */
    public static List<Component> wrap(Component line, int maxWidth) {
        return wrap(line, maxWidth, true);
    }

    /**
     * One styled line as one or more lines no wider than {@code maxWidth} where a break is possible.
     * {@code hanging} false: prose, continuation lines start flush (only a tree line still hangs under its text).
     */
    public static List<Component> wrap(Component line, int maxWidth, boolean hanging) {
        List<String> texts = new ArrayList<>();
        List<Style> styles = new ArrayList<>();
        flatten(line, texts, styles);
        StringBuilder all = new StringBuilder();
        for (String t : texts) all.append(t);
        String plain = all.toString();
        if (TextWrap.width(plain) <= maxWidth || plain.indexOf(' ') < 0) return List.of(line);

        // style of every char
        Style[] at = new Style[plain.length()];
        int p = 0;
        for (int i = 0; i < texts.size(); i++) {
            for (int k = 0; k < texts.get(i).length(); k++) at[p++] = styles.get(i);
        }

        int lead = 0;
        while (lead < plain.length() && plain.charAt(lead) == ' ') lead++;
        boolean tree = plain.startsWith("└ ", lead);
        String hang = " ".repeat(lead + (tree ? 3 : hanging ? 2 : 0));
        int hangWidth = TextWrap.width(hang);

        // break candidates: spaces after the leading indent, except around an arrow
        List<int[]> words = new ArrayList<>(); // [start, end) of each word incl. its leading space
        int start = 0;
        int searchFrom = lead + (tree ? 2 : 0);
        for (int i = searchFrom; i < plain.length(); i++) {
            if (plain.charAt(i) != ' ' || i == start) continue;
            if (nextIsArrow(plain, i) || prevIsArrow(plain, i)) continue;
            words.add(new int[]{start, i});
            start = i;
        }
        words.add(new int[]{start, plain.length()});
        if (words.size() == 1) return List.of(line);

        List<Component> out = new ArrayList<>();
        int lineStart = words.getFirst()[0];
        int width = TextWrap.width(plain.substring(words.getFirst()[0], words.getFirst()[1]));
        boolean first = true;
        for (int w = 1; w < words.size(); w++) {
            int[] word = words.get(w);
            int ww = TextWrap.width(plain.substring(word[0], word[1]));
            if (width + ww > maxWidth) {
                out.add(build(first ? "" : hang, plain, at, lineStart, word[0]));
                if (out.size() > 64) break; // degenerate input: never loop on a line of unbreakable words
                first = false;
                lineStart = word[0] + 1; // drop the breaking space
                width = hangWidth + ww - TextWrap.advance(' ');
            } else {
                width += ww;
            }
        }
        out.add(build(first ? "" : hang, plain, at, lineStart, plain.length()));
        return out;
    }

    private static boolean nextIsArrow(String s, int space) {
        return space + 1 < s.length() && s.charAt(space + 1) == '→';
    }

    private static boolean prevIsArrow(String s, int space) {
        return space > 0 && s.charAt(space - 1) == '→';
    }

    private static Component build(String prefix, String plain, Style[] at, int from, int to) {
        List<Component> parts = new ArrayList<>();
        if (!prefix.isEmpty()) parts.add(Component.text(prefix));
        int i = from;
        while (i < to) {
            int j = i + 1;
            while (j < to && at[j].equals(at[i])) j++;
            parts.add(Component.text(plain.substring(i, j), at[i]));
            i = j;
        }
        return Component.textOfChildren(parts.toArray(new Component[0]));
    }

    private static void flatten(Component c, List<String> texts, List<Style> styles) {
        Deque<Style> stack = new ArrayDeque<>();
        stack.push(Style.empty());
        ComponentFlattener.basic().flatten(c, new FlattenerListener() {
            @Override
            public void pushStyle(@NotNull Style style) {
                stack.push(style.merge(stack.peek(), Style.Merge.Strategy.IF_ABSENT_ON_TARGET));
            }

            @Override
            public void component(@NotNull String text) {
                if (text.isEmpty()) return;
                texts.add(text);
                styles.add(stack.peek());
            }

            @Override
            public void popStyle(@NotNull Style style) {
                if (stack.size() > 1) stack.pop();
            }
        });
    }
}
