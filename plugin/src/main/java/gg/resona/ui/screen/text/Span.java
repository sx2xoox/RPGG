package gg.resona.ui.screen.text;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.flattener.ComponentFlattener;
import net.kyori.adventure.text.flattener.FlattenerListener;
import net.kyori.adventure.text.format.Style;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * A run of screen text with one color and weight. Screen text supports color and bold only (the line
 * fonts carry position, so font changes such as inline glyphs are dropped).
 */
public record Span(String text, TextColor color, boolean bold) {

    public Span {
        if (text == null) text = "";
    }

    public static Span of(String text, TextColor color) {
        return new Span(text, color, false);
    }

    /** Same style, different text. */
    public Span with(String newText) {
        return new Span(newText, color, bold);
    }

    public boolean sameStyle(Span o) {
        return bold == o.bold && java.util.Objects.equals(color, o.color);
    }

    private record Ctx(TextColor color, boolean bold, boolean foreignFont) {
    }

    /**
     * Flattens a component (MiniMessage output with {@code <c:...>} colors, {@code <b>}, {@code <newline>})
     * into spans. Text in another font ({@code <glyph:...>}, {@code <space:...>}) is dropped because the
     * screen line fonts own vertical placement. Uncolored text gets {@code defaultColor}.
     */
    public static List<Span> of(Component component, TextColor defaultColor) {
        List<Span> out = new ArrayList<>();
        Deque<Ctx> stack = new ArrayDeque<>();
        stack.push(new Ctx(defaultColor, false, false));
        ComponentFlattener.basic().flatten(component, new FlattenerListener() {
            @Override
            public void pushStyle(@NotNull Style style) {
                Ctx p = stack.peek();
                TextDecoration.State b = style.decoration(TextDecoration.BOLD);
                stack.push(new Ctx(style.color() != null ? style.color() : p.color(),
                        b == TextDecoration.State.NOT_SET ? p.bold() : b == TextDecoration.State.TRUE,
                        p.foreignFont() || style.font() != null));
            }

            @Override
            public void component(@NotNull String text) {
                Ctx c = stack.peek();
                if (c.foreignFont() || text.isEmpty()) return;
                Span s = new Span(text, c.color(), c.bold());
                if (!out.isEmpty() && out.getLast().sameStyle(s)) out.set(out.size() - 1, s.with(out.getLast().text() + text));
                else out.add(s);
            }

            @Override
            public void popStyle(@NotNull Style style) {
                if (stack.size() > 1) stack.pop();
            }
        });
        return out;
    }

    /** Concatenated text. */
    public static String plain(List<Span> spans) {
        StringBuilder sb = new StringBuilder();
        for (Span s : spans) sb.append(s.text());
        return sb.toString();
    }
}
