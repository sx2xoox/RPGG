package gg.resona.tutorial.data;

/** Overall tutorial state of a character. */
public enum Status {
    /** Not started (new characters get the offer dialog; older ones may start it from {@code /튜토리얼}). */
    NONE,
    /** In progress at {@link TutorialData#step}. */
    ACTIVE,
    /** Finished every step. */
    COMPLETED,
    /** Skipped by the player. */
    SKIPPED;

    public boolean finished() {
        return this == COMPLETED || this == SKIPPED;
    }
}
