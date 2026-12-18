package gg.resona.tutorial.data;

/** Account data {@code tutorial.settings}: player toggles shared by all characters. */
public final class TutorialSettings {

    /** Contextual tips (first loot, first death ...). */
    public boolean tips = true;
    /** Objective line at the top of the screen and the particle trail. */
    public boolean guidance = true;
    /** Some character of this account finished or skipped the tutorial (the offer mentions skipping). */
    public boolean veteran;
}
