package gg.resona.adventure.model;

/**
 * Event rewards per eligible participant.
 *
 * @param xp        experience in "normal mobs of the event level" ({@code Balance.mobXp(level, NORMAL) * xp})
 * @param goldMin   gold roll lower bound (scaled by the contribution factor)
 * @param goldMax   gold roll upper bound
 * @param loot      loot table rolled per participant, or null
 * @param mapChance chance of the zone's treasure map (scaled by the contribution factor)
 */
public record RewardSpec(double xp, int goldMin, int goldMax, String loot, double mapChance) {
    public static final RewardSpec NONE = new RewardSpec(0, 0, 0, null, 0);
}
