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
    private static final Flipbook LASH = new Flipbook(7, 3, false, false, false);
    private static final Flipbook FLIGHT = new Flipbook(3, 0, true, false, false);
    private static final Flipbook SIGIL = new Flipbook(5, 2, false, false, true);

    private static final Map<String, Flipbook> ALL = Map.ofEntries(
            Map.entry("slash_a", ARC), Map.entry("slash_b", ARC), Map.entry("cleave", ARC), Map.entry("slam", ARC),
            Map.entry("nick_a", ARC), Map.entry("nick_b", ARC), Map.entry("gust_a", ARC), Map.entry("gust_b", ARC),
            Map.entry("spin", SPIN),
            // a specialization's basic attack (tools/pack/art/basic_fx.py)
            Map.entry("crag_a", ARC), Map.entry("crag_b", ARC),
            Map.entry("aegis_a", ARC), Map.entry("aegis_b", ARC),
            Map.entry("scope_a", ARC), Map.entry("scope_b", ARC),
            Map.entry("thorn_a", ARC), Map.entry("thorn_b", ARC),
            Map.entry("plume_a", ARC), Map.entry("plume_b", ARC),
            Map.entry("verdict_a", ARC), Map.entry("verdict_b", ARC),
            Map.entry("links_a", ARC), Map.entry("links_b", ARC),
            Map.entry("storm_a", ARC), Map.entry("storm_b", ARC),
            Map.entry("ribs_a", ARC), Map.entry("ribs_b", ARC),
            Map.entry("petals_a", ARC), Map.entry("petals_b", ARC),
            Map.entry("chainlash_a", LASH), Map.entry("chainlash_b", LASH), Map.entry("voltlash_a", LASH), Map.entry("voltlash_b", LASH),
            Map.entry("prism", FLIGHT), Map.entry("dial", FLIGHT), Map.entry("chime", FLIGHT), Map.entry("lance", FLIGHT),
            Map.entry("razor", FLIGHT), Map.entry("sway", FLIGHT), Map.entry("needle", FLIGHT), Map.entry("barb", FLIGHT),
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
            Map.entry("lash_a", LASH),
            Map.entry("lash_b", LASH),
            Map.entry("knife", FLIGHT), Map.entry("stab", new Flipbook(5, 1, false, false, false)),
            Map.entry("comet", FLIGHT),
            // tome and bell staff (tools/pack/art/script_fx.py)
            Map.entry("page", FLIGHT), Map.entry("hand", FLIGHT),
            Map.entry("leaves", new Flipbook(6, 0, true, false, false)),
            Map.entry("glyph", new Flipbook(5, 2, false, true, false)),
            Map.entry("toll", new Flipbook(4, 0, true, true, false)),
            Map.entry("folio", new Flipbook(5, 1, false, true, false)),
            Map.entry("dart", FLIGHT),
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

    /** Name of a sweep, whip or flight drawing as a specialization's {@code art:} gives it. */
    public static boolean sweep(String name) {
        return ALL.get(name + "_a") == ARC && ALL.get(name + "_b") == ARC;
    }

    public static boolean whip(String name) {
        return ALL.get(name + "_a") == LASH && ALL.get(name + "_b") == LASH;
    }

    public static boolean flight(String name) {
        return ALL.get(name) == FLIGHT;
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
