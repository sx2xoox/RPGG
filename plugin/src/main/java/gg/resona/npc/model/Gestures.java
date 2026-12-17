package gg.resona.npc.model;

/**
 * Idle behaviour.
 *
 * @param swingMin ticks between arm swings (a smith hammering), 0 = never
 * @param swingMax upper bound of the random interval
 * @param glance   looks around now and then while nobody is near
 * @param nod      short crouch nod when a conversation starts
 */
public record Gestures(int swingMin, int swingMax, boolean glance, boolean nod) {

    public static final Gestures DEFAULT = new Gestures(0, 0, true, true);

    public boolean swings() {
        return swingMin > 0;
    }
}
