package gg.resona.mob.logic;

import java.util.Arrays;

/** Per-ability cooldowns plus a shared global cooldown, in server ticks. */
public final class CooldownTracker {

    private long[] readyAt;
    private long globalReadyAt;

    public CooldownTracker(int abilities) {
        this.readyAt = new long[Math.max(0, abilities)];
    }

    /** Resizes for a new ability list (boss phase change); existing timers are kept by index. */
    public void resize(int abilities) {
        if (abilities != readyAt.length) readyAt = Arrays.copyOf(readyAt, Math.max(0, abilities));
    }

    public boolean ready(int index, long now) {
        return index >= 0 && index < readyAt.length && now >= readyAt[index] && now >= globalReadyAt;
    }

    public void trigger(int index, long now, int cooldown, int globalCooldown) {
        if (index >= 0 && index < readyAt.length) readyAt[index] = now + Math.max(0, cooldown);
        globalReadyAt = Math.max(globalReadyAt, now + Math.max(0, globalCooldown));
    }

    /** Sets the first-use delay of an ability (initial cooldown after aggro). */
    public void delay(int index, long until) {
        if (index >= 0 && index < readyAt.length) readyAt[index] = Math.max(readyAt[index], until);
    }

    public long remaining(int index, long now) {
        if (index < 0 || index >= readyAt.length) return 0;
        return Math.max(0, Math.max(readyAt[index], globalReadyAt) - now);
    }

    public void reset() {
        Arrays.fill(readyAt, 0);
        globalReadyAt = 0;
    }
}
