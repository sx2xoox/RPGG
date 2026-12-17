package gg.resona.combat.status;

/** How a re-application changes the remaining duration (stacks are always added up to the cap). */
public enum RefreshRule {
    /** remaining = max(remaining, new duration). */
    REFRESH,
    /** remaining = min(max duration, remaining + new duration). */
    EXTEND,
    /** Duration is kept; only stacks and potency change. */
    KEEP
}
