package gg.resona.tutorial.data;

import java.util.HashSet;
import java.util.Set;

/** Account data {@code tutorial.settings}: player toggles shared by all characters. */
public final class TutorialSettings {

    /** Contextual tips (first loot, first death ...). */
    public boolean tips = true;
    /** Objective line at the top of the screen and the particle trail. */
    public boolean guidance = true;
    /** Some character of this account finished or skipped the tutorial (the offer mentions skipping). */
    public boolean veteran;
    /** Characters of this account that were paid tutorial gold or items (capped by {@code rewards.account-characters}). */
    public Set<Long> paidCharacters = new HashSet<>();
}
