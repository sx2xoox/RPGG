package gg.resona.adventure.model;

import java.util.Locale;

/** Kinds of open-world events (docs/modules/diversity_world.md §2.1). */
public enum EventType {
    SHARD_FALL, DISCORD_INVASION, CARAVAN_ESCORT, RARE_MONSTER, WANDERING_MERCHANT;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** True for events with fights, participation and rewards (the merchant only sells). */
    public boolean rewarded() {
        return this != WANDERING_MERCHANT;
    }
}
