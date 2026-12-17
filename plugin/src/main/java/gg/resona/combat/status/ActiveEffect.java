package gg.resona.combat.status;

import gg.resona.combat.Combatant;

/**
 * Runtime instance of a status effect on one entity. Pure bookkeeping (no Bukkit calls) so stacking,
 * refresh and pulse timing are unit-tested.
 */
public final class ActiveEffect {

    private final StatusEffectDef def;
    private int stacks;
    private int remaining;
    private int duration;
    private double potency;
    private Combatant source;
    private String skill;
    private int age;

    public ActiveEffect(StatusEffectDef def, int durationTicks, int stacks, double potency, Combatant source, String skill) {
        this.def = def;
        this.stacks = Math.clamp(stacks, 1, def.maxStacks());
        this.remaining = Math.clamp(durationTicks, 1, def.maxDurationTicks() <= 0 ? Integer.MAX_VALUE : def.maxDurationTicks());
        this.duration = this.remaining;
        this.potency = Math.max(0, potency);
        this.source = source;
        this.skill = skill;
    }

    /**
     * Re-application. Stacks are added up to the cap, duration follows the definition's refresh rule,
     * potency keeps the stronger value and the newest source takes credit when it is at least as strong.
     */
    public void reapply(int durationTicks, int addStacks, double newPotency, Combatant newSource, String newSkill) {
        stacks = Math.min(def.maxStacks(), stacks + Math.max(1, addStacks));
        int cap = def.maxDurationTicks() <= 0 ? Integer.MAX_VALUE : def.maxDurationTicks();
        int before = remaining;
        switch (def.refresh()) {
            case REFRESH -> remaining = Math.min(cap, Math.max(remaining, durationTicks));
            case EXTEND -> remaining = (int) Math.min(cap, (long) remaining + durationTicks);
            case KEEP -> {
            }
        }
        // A refreshed effect restarts its HUD timer; an untouched one keeps its original length.
        if (remaining > before) duration = remaining;
        if (newPotency >= potency) {
            potency = Math.max(0, newPotency);
            if (newSource != null) source = newSource;
            if (newSkill != null) skill = newSkill;
        } else if (source == null && newSource != null) {
            source = newSource;
        }
    }

    /**
     * Advances one tick.
     * @return true when a pulse is due on this tick (every {@code tickInterval} ticks after application)
     */
    public boolean tick() {
        age++;
        remaining--;
        return age % def.tickInterval() == 0;
    }

    public boolean expired() {
        return remaining <= 0;
    }

    public StatusEffectDef def() {
        return def;
    }

    public int stacks() {
        return stacks;
    }

    public void stacks(int s) {
        stacks = Math.clamp(s, 1, def.maxStacks());
    }

    public int remaining() {
        return remaining;
    }

    /** Duration of the current application (for HUD progress), ≥ remaining. */
    public int duration() {
        return Math.max(duration, remaining);
    }

    public double potency() {
        return potency;
    }

    public void potency(double p) {
        potency = Math.max(0, p);
    }

    public Combatant source() {
        return source;
    }

    public String skill() {
        return skill;
    }

    /** Magnitude × stacks. */
    public double strength() {
        return def.magnitude() * stacks;
    }
}
