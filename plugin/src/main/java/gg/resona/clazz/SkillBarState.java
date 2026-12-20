package gg.resona.clazz;

import java.util.List;

/**
 * Snapshot of a character's skill bar for HUD rendering ({@link SkillService#getSkillBarState}).
 * Times are milliseconds. Immutable; take a new snapshot every frame you draw.
 *
 * @param stance         Resonance Stance is active (number keys cast)
 * @param canCast        not silenced or stunned
 * @param slots          the 5 equipped slots, index 0 = skill slot 1 (its key is {@link Slot#key})
 * @param cast           cast or channel in progress, or null
 * @param gcdRemaining   global cooldown left
 * @param gcdTotal       length of the current global cooldown
 * @param feedbackKey    lang key of the last cast failure (e.g. {@code clazz.cast.no_mana}), or null
 * @param feedbackUntil  wall-clock ms until which the feedback should stay visible
 */
public record SkillBarState(boolean stance, boolean canCast, List<Slot> slots, CastBar cast, long gcdRemaining,
                            long gcdTotal, String feedbackKey, long feedbackUntil) {

    /**
     * One equipped slot.
     *
     * @param skillId           null for an empty slot
     * @param icon              item model of the skill icon ({@code skill/<id>})
     * @param name              display name (MiniMessage-free plain text)
     * @param rank              learned rank 1..5
     * @param cooldownRemaining ms until ready (max of skill cooldown and global cooldown)
     * @param cooldownTotal     length of the running cooldown (for the sweep), 0 when ready
     * @param manaCost          mana needed at the current rank
     * @param enoughMana        current mana covers the cost
     * @param levelLocked       character level is below the skill's requirement (after a level change)
     * @param active            this slot is being cast or channelled
     * @param key               1-based number key that casts this slot in stance; {@code index + 1}, except
     *                          6 for the slot whose number is the weapon's hotbar slot when the selection
     *                          could not park outside the skill keys (see {@link StanceKeys})
     */
    public record Slot(int index, String skillId, String icon, String name, int rank, long cooldownRemaining,
                       long cooldownTotal, double manaCost, boolean enoughMana, boolean levelLocked, boolean active,
                       int key) {

        public boolean empty() {
            return skillId == null;
        }

        public boolean ready() {
            return skillId != null && cooldownRemaining <= 0 && enoughMana && !levelLocked;
        }
    }

    /**
     * @param progress 0..1 (cast: fills up; channel: remaining time drains)
     * @param channel  true for channels
     */
    public record CastBar(String skillId, String name, double progress, boolean channel) {
    }
}
