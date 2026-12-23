package gg.resona.clazz.engine;

import java.util.Map;

/**
 * The drawn effects of the resource pack (tools/pack/art/slash_fx.py) and how each one plays.
 *
 * @param frames    drawn frames
 * @param rest      frame shown while the effect rests ({@code stay})
 * @param loop      the frames run in a circle while it rests
 * @param billboard faces the viewer
 * @param flat      lies on the ground
 */
public record Flipbook(int frames, int rest, boolean loop, boolean billboard, boolean flat) {

    private static final Flipbook ARC = new Flipbook(7, 2, false, false, false);
    private static final Flipbook SPIN = new Flipbook(6, 2, false, false, false);
    private static final Flipbook SIGIL = new Flipbook(5, 2, false, false, true);

    private static final Map<String, Flipbook> ALL = Map.ofEntries(
            Map.entry("slash_a", ARC), Map.entry("slash_b", ARC), Map.entry("cleave", ARC), Map.entry("slam", ARC),
            Map.entry("nick_a", ARC), Map.entry("nick_b", ARC), Map.entry("gust_a", ARC), Map.entry("gust_b", ARC),
            Map.entry("spin", SPIN),
            Map.entry("wave", new Flipbook(6, 4, false, false, true)),
            Map.entry("rim", new Flipbook(1, 0, false, false, true)),
            Map.entry("cone", new Flipbook(6, 3, false, false, true)),
            Map.entry("lane", new Flipbook(6, 1, false, false, false)),
            Map.entry("streak", new Flipbook(6, 1, false, false, true)),
            Map.entry("rift", new Flipbook(7, 3, false, false, true)),
            Map.entry("impact", new Flipbook(5, 1, false, true, false)),
            Map.entry("burst", new Flipbook(5, 1, false, true, false)),
            Map.entry("flare", new Flipbook(5, 1, false, true, false)),
            Map.entry("boom", new Flipbook(7, 2, false, true, false)),
            Map.entry("puff", new Flipbook(6, 2, false, true, false)),
            Map.entry("bubble", new Flipbook(5, 1, false, true, false)),
            Map.entry("bolt", new Flipbook(5, 1, false, false, false)),
            Map.entry("pillar", new Flipbook(6, 2, false, false, false)),
            Map.entry("aura", new Flipbook(6, 0, true, false, false)),
            Map.entry("zap", new Flipbook(5, 1, false, false, false)),
            Map.entry("beam", new Flipbook(4, 0, true, false, false)),
            Map.entry("chain", new Flipbook(5, 1, false, false, false)),
            Map.entry("lash_a", new Flipbook(7, 3, false, false, false)),
            Map.entry("lash_b", new Flipbook(7, 3, false, false, false)),
            Map.entry("comet", new Flipbook(3, 0, true, false, false)),
            Map.entry("dart", new Flipbook(3, 0, true, false, false)),
            Map.entry("rock", new Flipbook(1, 0, false, false, false)),
            Map.entry("ice", new Flipbook(1, 0, false, false, false)),
            Map.entry("sigil_rune", SIGIL), Map.entry("sigil_bell", SIGIL), Map.entry("sigil_clock", SIGIL),
            Map.entry("sigil_petal", SIGIL), Map.entry("sigil_hunt", SIGIL), Map.entry("sigil_snare", SIGIL));

    /** Drawings that exist as {@code _a} and its mirror {@code _b}: the bare name plays them in turn. */
    static final java.util.Set<String> PAIRS = java.util.Set.of("slash", "nick", "gust", "lash");

    public static Flipbook of(String name) {
        if (PAIRS.contains(name)) return ALL.get(name + "_a");
        return ALL.get(name);
    }

    public static Map<String, Flipbook> all() {
        return ALL;
    }

    /** A weapon's sweep around the pivot. */
    public boolean arc() {
        return this == ARC || this == SPIN;
    }

    /** Ticks the drawing lives with {@code hold} ticks per frame and {@code stay} ticks of rest. */
    public int life(int hold, int stay) {
        return loop && stay > 0 ? stay : frames * hold + stay;
    }

    /** Frame shown {@code tick} ticks after the start. */
    public int frameAt(int tick, int hold, int stay) {
        if (loop) return tick / hold % frames;
        int restFrom = rest * hold;
        if (tick < restFrom) return tick / hold;
        if (tick < restFrom + stay) return rest;
        return Math.min(frames - 1, (tick - stay) / hold);
    }
}
