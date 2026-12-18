package gg.resona.social.guild;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Guild name and tag validation. Names: complete Hangul syllables, Latin letters, digits and single inner spaces.
 * Tags: the same without spaces. Profanity and reserved words are matched on a normalized form (lower case, no spaces
 * or punctuation, common digit substitutions undone), so "ㅅ ㅂ", "s1bal" or "G M" style evasions are caught.
 * Uniqueness uses {@link #key(String)}. Pure; unit-tested.
 */
public final class GuildNameRules {

    public enum Problem { EMPTY, TOO_SHORT, TOO_LONG, CHARACTERS, SPACES, PROFANITY, RESERVED }

    private static final Pattern NAME_CHARS = Pattern.compile("[가-힣A-Za-z0-9 ]+");
    private static final Pattern TAG_CHARS = Pattern.compile("[가-힣A-Za-z0-9]+");

    private final int nameMin;
    private final int nameMax;
    private final int tagMin;
    private final int tagMax;
    private final List<String> banned;
    private final List<String> reserved;

    public GuildNameRules(int nameMin, int nameMax, int tagMin, int tagMax, List<String> banned, List<String> reserved) {
        this.nameMin = Math.max(1, nameMin);
        this.nameMax = Math.max(this.nameMin, nameMax);
        this.tagMin = Math.max(1, tagMin);
        this.tagMax = Math.max(this.tagMin, tagMax);
        this.banned = banned.stream().map(GuildNameRules::fold).filter(s -> !s.isEmpty()).distinct().toList();
        this.reserved = reserved.stream().map(GuildNameRules::fold).filter(s -> !s.isEmpty()).distinct().toList();
    }

    public int nameMin() {
        return nameMin;
    }

    public int nameMax() {
        return nameMax;
    }

    public int tagMin() {
        return tagMin;
    }

    public int tagMax() {
        return tagMax;
    }

    /** Null when valid. */
    public Problem checkName(String raw) {
        if (raw == null || raw.isBlank()) return Problem.EMPTY;
        String s = Normalizer.normalize(raw, Normalizer.Form.NFC);
        if (!s.equals(s.strip()) || s.contains("  ")) return Problem.SPACES;
        int len = s.codePointCount(0, s.length());
        if (len < nameMin) return Problem.TOO_SHORT;
        if (len > nameMax) return Problem.TOO_LONG;
        if (!NAME_CHARS.matcher(s).matches()) return Problem.CHARACTERS;
        return words(s);
    }

    /** Null when valid. */
    public Problem checkTag(String raw) {
        if (raw == null || raw.isBlank()) return Problem.EMPTY;
        String s = Normalizer.normalize(raw, Normalizer.Form.NFC);
        int len = s.codePointCount(0, s.length());
        if (s.contains(" ")) return Problem.SPACES;
        if (len < tagMin) return Problem.TOO_SHORT;
        if (len > tagMax) return Problem.TOO_LONG;
        if (!TAG_CHARS.matcher(s).matches()) return Problem.CHARACTERS;
        return words(s);
    }

    /** Free-text check for a notice (MOTD): only profanity matters. */
    public boolean clean(String text) {
        String f = fold(text);
        for (String b : banned) if (f.contains(b)) return false;
        return true;
    }

    private Problem words(String s) {
        String f = fold(s);
        for (String b : banned) if (f.contains(b)) return Problem.PROFANITY;
        for (String r : reserved) if (f.contains(r)) return Problem.RESERVED;
        return null;
    }

    /** Uniqueness key: NFC, lower case, spaces removed. */
    public static String key(String name) {
        return Normalizer.normalize(name == null ? "" : name, Normalizer.Form.NFC).toLowerCase(Locale.ROOT).replace(" ", "");
    }

    /**
     * Matching form for word lists: NFKC, lower case, digit look-alikes mapped to letters, everything that is not a
     * letter (spaces, punctuation, symbols) removed. Hangul jamo are kept so "ㅅㅂ" lists match.
     */
    static String fold(String raw) {
        if (raw == null) return "";
        String s = Normalizer.normalize(raw, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);
        StringBuilder sb = new StringBuilder(s.length());
        s.codePoints().forEach(cp -> {
            int c = switch (cp) {
                case '0' -> 'o';
                case '1', '!', '|' -> 'i';
                case '3' -> 'e';
                case '4', '@' -> 'a';
                case '5', '$' -> 's';
                case '7' -> 't';
                case '8' -> 'b';
                default -> cp;
            };
            if (Character.isLetter(c)) sb.appendCodePoint(c);
        });
        return sb.toString();
    }
}
