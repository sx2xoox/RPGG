package gg.resona.social.chat;

import java.text.Normalizer;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Locale;

/**
 * Blocks a message identical (after normalization) to one of the sender's last {@code history} messages within
 * {@code windowMs}. Normalization ignores case, spacing, punctuation and repeated characters ("ㅋㅋㅋㅋ" = "ㅋㅋ"), so a
 * flood cannot be disguised by adding dots. Pure; unit-tested.
 */
public final class RepeatFilter {

    private record Entry(String text, long at) {
    }

    private final int history;
    private final long windowMs;
    private final Deque<Entry> recent = new ArrayDeque<>();

    public RepeatFilter(int history, long windowMs) {
        this.history = Math.max(1, history);
        this.windowMs = Math.max(0, windowMs);
    }

    /** True when the message is a repeat; otherwise records it and returns false. */
    public boolean repeated(String message, long now) {
        String n = normalize(message);
        recent.removeIf(e -> now - e.at() > windowMs);
        if (n.isEmpty()) return false;
        for (Entry e : recent) if (e.text().equals(n)) return true;
        recent.addLast(new Entry(n, now));
        while (recent.size() > history) recent.removeFirst();
        return false;
    }

    static String normalize(String raw) {
        String s = Normalizer.normalize(raw == null ? "" : raw, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);
        StringBuilder sb = new StringBuilder();
        int prev = -1;
        int run = 0;
        for (int i = 0; i < s.length(); ) {
            int cp = s.codePointAt(i);
            i += Character.charCount(cp);
            if (!Character.isLetterOrDigit(cp)) continue;
            if (cp == prev) {
                if (++run >= 2) continue;
            } else {
                run = 0;
            }
            prev = cp;
            sb.appendCodePoint(cp);
        }
        return sb.toString();
    }
}
