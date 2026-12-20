package gg.resona.finale.logic;

/**
 * The Velkar fight's clock: a silent toll every ten seconds, counted the way the bellwardens count (the last keeper
 * rang forty-one before the bell broke). The forty-second toll is the hard enrage, so {@link #ENRAGE_SECONDS} must equal
 * {@code boss.enrage} in {@code content/mobs/11_velkar.yml} (checked by a test).
 */
public final class TollClock {

    /** Ticks between two tolls. */
    public static final int TOLL_TICKS = 200;
    /** The toll that enrages Velkar. */
    public static final int LAST = 42;
    public static final int ENRAGE_SECONDS = LAST * TOLL_TICKS / 20;

    private static final String[] TENS = {"", "열", "스물", "서른", "마흔"};
    private static final String[] UNITS = {"", "한", "두", "세", "네", "다섯", "여섯", "일곱", "여덟", "아홉"};

    private TollClock() {
    }

    /** Tolls rung after {@code elapsedTicks} of fighting (0 … {@link #LAST}). */
    public static int toll(long elapsedTicks) {
        if (elapsedTicks <= 0) return 0;
        return (int) Math.min(LAST, elapsedTicks / TOLL_TICKS);
    }

    /** Whether the fight calls this toll out (every tenth, then each one from thirty-five on). */
    public static boolean announced(int toll) {
        return toll > 0 && toll <= LAST && (toll % 10 == 0 || toll >= 35);
    }

    /** Native Korean count before "번째": 첫, 두, 열, 스무, 스물한, 서른다섯, 마흔두. */
    public static String ordinal(int n) {
        if (n < 1 || n > 49) throw new IllegalArgumentException("toll out of range: " + n);
        if (n == 1) return "첫";
        if (n == 20) return "스무";
        return TENS[n / 10] + UNITS[n % 10];
    }
}
