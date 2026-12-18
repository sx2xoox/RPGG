package gg.resona.progression.common;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * One value condition of an activity filter. Alternatives are OR-ed; each alternative is an exact value,
 * a prefix ({@code mob:*}), a negation ({@code !boss}, {@code !poi:*}) or a numeric comparison ({@code >=5}, {@code <3}, {@code >1},
 * {@code <=10}). Pure.
 */
public final class ValueMatcher {

    private enum Op { EQ, PREFIX, NOT, NOT_PREFIX, GE, GT, LE, LT }

    private record Alt(Op op, String text, double number) {
    }

    private final List<Alt> alts;
    private final String source;

    private ValueMatcher(List<Alt> alts, String source) {
        this.alts = List.copyOf(alts);
        this.source = source;
    }

    /** Parses alternatives; returns null and fills {@code problem[0]} when one is malformed. */
    public static ValueMatcher parse(List<String> raw, String[] problem) {
        List<Alt> out = new ArrayList<>();
        for (String r0 : raw) {
            String r = r0 == null ? "" : r0.trim().toLowerCase(Locale.ROOT);
            if (r.isEmpty()) {
                problem[0] = "empty value";
                return null;
            }
            Op op;
            String body;
            if (r.startsWith(">=")) { op = Op.GE; body = r.substring(2); }
            else if (r.startsWith("<=")) { op = Op.LE; body = r.substring(2); }
            else if (r.startsWith(">")) { op = Op.GT; body = r.substring(1); }
            else if (r.startsWith("<")) { op = Op.LT; body = r.substring(1); }
            else if (r.startsWith("!") && r.endsWith("*")) { op = Op.NOT_PREFIX; body = r.substring(1, r.length() - 1); }
            else if (r.startsWith("!")) { op = Op.NOT; body = r.substring(1); }
            else if (r.endsWith("*")) { op = Op.PREFIX; body = r.substring(0, r.length() - 1); }
            else { op = Op.EQ; body = r; }
            double num = Double.NaN;
            if (op == Op.GE || op == Op.LE || op == Op.GT || op == Op.LT) {
                try {
                    num = Double.parseDouble(body.trim());
                } catch (NumberFormatException e) {
                    problem[0] = "'" + r0 + "' is not a number comparison";
                    return null;
                }
            }
            out.add(new Alt(op, body.trim(), num));
        }
        if (out.isEmpty()) {
            problem[0] = "no values";
            return null;
        }
        return new ValueMatcher(out, String.join("|", raw));
    }

    public static ValueMatcher of(String... raw) {
        String[] p = new String[1];
        ValueMatcher m = parse(List.of(raw), p);
        if (m == null) throw new IllegalArgumentException(p[0]);
        return m;
    }

    /** Whether the value (null = absent) satisfies any alternative. A negation alone also matches an absent value. */
    public boolean test(String value) {
        String v = value == null ? null : value.toLowerCase(Locale.ROOT);
        for (Alt a : alts) {
            switch (a.op) {
                case EQ -> {
                    if (a.text.equals(v)) return true;
                }
                case PREFIX -> {
                    if (v != null && v.startsWith(a.text)) return true;
                }
                case NOT -> {
                    if (!a.text.equals(v)) return true;
                }
                case NOT_PREFIX -> {
                    if (v == null || !v.startsWith(a.text)) return true;
                }
                default -> {
                    if (v == null) continue;
                    double d;
                    try {
                        d = Double.parseDouble(v);
                    } catch (NumberFormatException e) {
                        continue;
                    }
                    boolean ok = switch (a.op) {
                        case GE -> d >= a.number;
                        case GT -> d > a.number;
                        case LE -> d <= a.number;
                        case LT -> d < a.number;
                        default -> false;
                    };
                    if (ok) return true;
                }
            }
        }
        return false;
    }

    /** Exact values (EQ alternatives only), for content cross-checks. */
    public List<String> exactValues() {
        List<String> out = new ArrayList<>();
        for (Alt a : alts) if (a.op == Op.EQ) out.add(a.text);
        return out;
    }

    @Override
    public String toString() {
        return source;
    }
}
