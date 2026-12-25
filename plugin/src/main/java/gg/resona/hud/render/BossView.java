package gg.resona.hud.render;

import net.kyori.adventure.text.Component;

import java.util.UUID;

/**
 * A boss as the HUD shows it (copied from the mob module's {@code BossBarHook.BossState}).
 *
 * @param mob        mob id; a boss with its own bar art ({@code hud.bossbar.<mob>.*}) is drawn with it, others with the common bar
 * @param phase      current phase index (0 = first)
 * @param phaseMarks HP fractions at which phases 2, 3 … start
 * @param enrageAt   wall-clock ms of the enrage timer, 0 = none
 */
public record BossView(UUID id, String mob, Component name, int level, double fraction, double shieldFraction, int phase,
                       double[] phaseMarks, boolean enraged, boolean invulnerable, long enrageAt) {

    public BossView {
        phaseMarks = phaseMarks == null ? new double[0] : phaseMarks.clone();
    }

    /** Whole percent shown on the bar: a living boss never reads 0 %, a damaged one never 100 %. */
    public int percent() {
        if (!(fraction > 0)) return 0;
        if (fraction >= 1) return 100;
        return Math.clamp((int) Math.ceil(fraction * 100 - 1e-9), 1, 99);
    }
}
