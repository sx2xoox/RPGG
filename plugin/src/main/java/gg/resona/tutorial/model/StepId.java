package gg.resona.tutorial.model;

import java.util.Locale;
import java.util.Optional;

/** The onboarding steps in their canonical order (GDD §7). A step without available objectives is left out. */
public enum StepId {
    /** Three-scene intro: titles and a fixed camera. */
    INTRO,
    /** Class welcome screen; the class module has already handed out the starter kit. */
    CLASS,
    /** Harbour tour: the guide and the hub facilities (content {@code tutorial_stops}). */
    GUIDE,
    /** Training yard: dummy, Resonance Stance, skills 1 and 2, dodging a telegraphed attack. */
    TRAINING,
    /** Attribute points and an accessory. */
    GROWTH,
    /** First main quest and leaving town. */
    QUEST;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public String langKey() {
        return "tutorial.step." + id() + ".name";
    }

    public static Optional<StepId> parse(String raw) {
        if (raw == null) return Optional.empty();
        try {
            return Optional.of(valueOf(raw.trim().toUpperCase(Locale.ROOT)));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
