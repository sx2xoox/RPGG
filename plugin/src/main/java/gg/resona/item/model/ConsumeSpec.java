package gg.resona.item.model;

/**
 * Effect of a consumable on use. Restored amount = flat + percent * maximum.
 * {@code group} shares a cooldown between items (e.g. all health potions).
 */
public record ConsumeSpec(double healthFlat, double healthPercent, double manaFlat, double manaPercent,
                          double cooldownSeconds, String group, double useSeconds) {

    public boolean restoresHealth() {
        return healthFlat > 0 || healthPercent > 0;
    }

    public boolean restoresMana() {
        return manaFlat > 0 || manaPercent > 0;
    }
}
