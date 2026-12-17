package gg.resona.combat.status;

/**
 * Read-only snapshot of an active effect for HUDs, nameplates and tooltips.
 *
 * @param potency remaining shield for SHIELD, flat per-second amount for DoT/regen, else 0
 */
public record EffectView(StatusEffectDef def, int stacks, int remainingTicks, int durationTicks, double potency) {

    public String id() {
        return def.id();
    }

    public String icon() {
        return def.icon();
    }

    /** 0..1 elapsed fraction, for cooldown-style overlays. */
    public double progress() {
        return durationTicks <= 0 ? 1 : 1.0 - (double) remainingTicks / durationTicks;
    }
}
