package gg.resona.tutorial.logic;

/**
 * When to nudge an idle player: after {@code idleMillis} without tutorial progress, at most every {@code gapMillis}
 * and {@code maxPerStep} times per step.
 */
public record ReminderPolicy(long idleMillis, long gapMillis, int maxPerStep) {

    public boolean due(long now, long lastActivity, long lastReminder, int sentThisStep) {
        if (idleMillis <= 0 || maxPerStep <= 0 || sentThisStep >= maxPerStep) return false;
        if (now - lastActivity < idleMillis) return false;
        return lastReminder <= 0 || now - lastReminder >= gapMillis;
    }
}
