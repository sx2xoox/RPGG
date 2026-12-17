package gg.resona.item.render;

import java.util.ArrayList;
import java.util.List;

/**
 * Word wrap for tooltip text using approximate Minecraft default-font advances (Hangul/CJK 9px, ASCII ~6px,
 * space 4px). Tooltips never wrap lore on their own, so long flavor text is broken here. Pure; unit-tested.
 */
public final class TextWrap {
    private TextWrap() {
    }

    public static int advance(int cp) {
        if (cp == ' ') return 4;
        if (cp == 'i' || cp == '!' || cp == '.' || cp == ',' || cp == ':' || cp == ';' || cp == '|' || cp == '\'') return 2;
        if (cp == 'l' || cp == '`') return 3;
        if (cp == 'I' || cp == 't' || cp == '[' || cp == ']' || cp == '"' || cp == '(' || cp == ')' || cp == '*') return 4;
        if (cp == 'f' || cp == 'k' || cp == '<' || cp == '>' || cp == '{' || cp == '}') return 5;
        if (cp < 0x80) return 6;
        if (Character.UnicodeScript.of(cp) == Character.UnicodeScript.HANGUL
                || Character.UnicodeScript.of(cp) == Character.UnicodeScript.HAN) return 9;
        if (cp == '—' || cp == '…') return 8;
        if (cp == '·' || cp == '「' || cp == '」') return 4;
        return 7;
    }

    public static int width(String s) {
        int w = 0;
        for (int i = 0; i < s.length(); ) {
            int cp = s.codePointAt(i);
            w += advance(cp);
            i += Character.charCount(cp);
        }
        return w;
    }

    /** Splits each paragraph (explicit line) into lines no wider than {@code maxWidth} pixels where possible. */
    public static List<String> wrap(List<String> paragraphs, int maxWidth) {
        List<String> out = new ArrayList<>();
        for (String p : paragraphs) out.addAll(wrap(p, maxWidth));
        return out;
    }

    public static List<String> wrap(String text, int maxWidth) {
        List<String> lines = new ArrayList<>();
        if (text == null) return lines;
        String t = text.strip();
        if (t.isEmpty()) {
            lines.add("");
            return lines;
        }
        StringBuilder line = new StringBuilder();
        int lineW = 0;
        for (String word : t.split(" +")) {
            int ww = width(word);
            if (lineW > 0 && lineW + 4 + ww > maxWidth) {
                lines.add(line.toString());
                line.setLength(0);
                lineW = 0;
            }
            if (ww > maxWidth) {
                // Hard-break a single overlong word.
                for (int i = 0; i < word.length(); ) {
                    int cp = word.codePointAt(i);
                    int a = advance(cp);
                    if (lineW + a > maxWidth && lineW > 0) {
                        lines.add(line.toString());
                        line.setLength(0);
                        lineW = 0;
                    }
                    line.appendCodePoint(cp);
                    lineW += a;
                    i += Character.charCount(cp);
                }
                continue;
            }
            if (lineW > 0) {
                line.append(' ');
                lineW += 4;
            }
            line.append(word);
            lineW += ww;
        }
        if (!line.isEmpty()) lines.add(line.toString());
        return lines;
    }
}
