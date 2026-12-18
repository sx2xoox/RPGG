package gg.resona.progression.common;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * One value condition of an activity filter. Each alternative is an exact value, a prefix ({@code mob:*}), a suffix
 * ({@code *:refund}), a negation of any of these ({@code !boss}, {@code !poi:*}, {@code !*:refund}) or a numeric
 * comparison ({@code >=5}, {@code <3}, {@code >1}, {@code <=10}). Positive alternatives are OR-ed, negations are AND-ed:
 * {@code [elite, boss]} is "elite or boss", {@code [!mail, !*:refund]} is "neither mail nor a refund". Pure.
 */
public final class ValueMatcher {

    private enum Op {
        EQ, PREFIX, SUFFIX, NOT, NOT_PREFIX, NOT_SUFFIX, GE, GT, LE, LT;

        boolean negated() {
            return this == NOT || this == NOT_PREFIX || this == NOT_SUFFIX;
        }
    }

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
            else if (r.startsWith("!*") && r.length() > 2) { op = Op.NOT_SUFFIX; body = r.substring(2); }
            else if (r.startsWith("!") && r.endsWith("*")) { op = Op.NOT_PREFIX; body = r.substring(1, r.length() - 1); }
            else if (r.startsWith("!")) { op = Op.NOT; body = r.substring(1); }
            else if (r.startsWith("*") && r.length() > 1) { op = Op.SUFFIX; body = r.substring(1); }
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

    /**
     * Whether the value (null = absent) satisfies the matcher: every negation passes and, if there are positive
     * alternatives, at least one of them matches. A matcher of negations only also matches an absent value.
     */
    public boolean test(String value) {
        String v = value == null ? null : value.toLowerCase(Locale.ROOT);
        boolean anyPositive = false;
        boolean positiveHit = false;
        for (Alt a : alts) {
            if (a.op.negated()) {
                boolean hit = switch (a.op) {
                    case NOT -> a.text.equals(v);
                    case NOT_PREFIX -> v != null && v.startsWith(a.text);
                    default -> v != null && v.endsWith(a.text);
                };
                if (hit) return false;
                continue;
            }
            anyPositive = true;
            if (!positiveHit && matches(a, v)) positiveHit = true;
        }
        return !anyPositive || positiveHit;
    }

    private static boolean matches(Alt a, String v) {
        if (v == null) return false;
        return switch (a.op) {
            case EQ -> a.text.equals(v);
            case PREFIX -> v.startsWith(a.text);
            case SUFFIX -> v.endsWith(a.text);
            default -> {
                double d;
                try {
                    d = Double.parseDouble(v);
                } catch (NumberFormatException e) {
                    yield false;
                }
                yield switch (a.op) {
                    case GE -> d >= a.number;
                    case GT -> d > a.number;
                    case LE -> d <= a.number;
                    case LT -> d < a.number;
                    default -> false;
                };
            }
        };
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
