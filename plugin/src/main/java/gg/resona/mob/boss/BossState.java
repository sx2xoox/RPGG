package gg.resona.mob.boss;

import gg.resona.mob.logic.PhaseTracker;
import gg.resona.mob.model.BossSpec;

import java.util.HashSet;
import java.util.Set;

/** Per-boss runtime state (phase, enrage timer, arena occupancy, bar viewers). Main thread. */
public final class BossState {

    public final BossSpec spec;
    public final PhaseTracker phases;
    public final boolean worldBoss;
    /** Tick combat started (first damage from a player), -1 while idle. */
    public long fightStart = -1;
    public boolean hardEnraged;
    /** Last tick a valid player was inside the arena. */
    public long lastOccupiedTick;
    public final Set<java.util.UUID> viewers = new HashSet<>();
    /** World bosses: wall-clock expiry. */
    public long expiresAtMillis;
    /** The boss's own way of fighting, or null. */
    public gg.resona.mob.rule.Rule rule;
    public String lastBarSig = "";

    public BossState(BossSpec spec, boolean worldBoss) {
        this.spec = spec;
        this.worldBoss = worldBoss;
        double[] t = new double[spec.phases().size()];
        for (int i = 0; i < t.length; i++) t[i] = spec.phases().get(i).at();
        this.phases = new PhaseTracker(t);
    }

    public int phase() {
        return phases.current();
    }
}
