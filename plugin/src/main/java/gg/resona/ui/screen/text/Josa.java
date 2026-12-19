package gg.resona.ui.screen.text;

/**
 * Korean particles that depend on the last syllable of the word before them ("뱅가드를" / "오라클을"),
 * so screen text never needs the "을(를)" fallback. Non-Hangul endings: digits and Latin letters by
 * their Korean reading of the common cases, otherwise the consonant form.
 */
public final class Josa {

    private Josa() {
    }

    /** Final consonant index of the last Hangul syllable (0 = none, 8 = ㄹ), or -1 when the word does not end in Hangul. */
    static int coda(String word) {
        if (word == null) return -1;
        String w = word.strip();
        for (int i = w.length() - 1; i >= 0; i--) {
            char ch = w.charAt(i);
            if (ch >= 0xAC00 && ch <= 0xD7A3) return (ch - 0xAC00) % 28;
            if (Character.isLetterOrDigit(ch)) return digitOrLatin(ch);
        }
        return -1;
    }

    private static int digitOrLatin(char ch) {
        // 영(0) 일 이 삼 사 오 육 칠 팔 구: 1 3 6 7 8 0 end in a consonant (일=ㄹ). 뱅가드 'r' is consonant-final.
        return switch (Character.toLowerCase(ch)) {
            case '1', '7', '8', 'l' -> 8;
            case '0', '3', '6', 'm', 'n', 'r' -> 1;
            case '2', '4', '5', '9' -> 0;
            default -> 1;
        };
    }

    /** 을 / 를 */
    public static String object(String word) {
        return coda(word) == 0 ? "를" : "을";
    }

    /** 이 / 가 */
    public static String subject(String word) {
        return coda(word) == 0 ? "가" : "이";
    }

    /** 은 / 는 */
    public static String topic(String word) {
        return coda(word) == 0 ? "는" : "은";
    }

    /** 으로 / 로 (ㄹ takes 로) */
    public static String direction(String word) {
        int c = coda(word);
        return c == 0 || c == 8 ? "로" : "으로";
    }
}
