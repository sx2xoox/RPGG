package gg.resona.zone.build.kit;

import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.sculpt.Skin;

/**
 * Weathered copper for sculpted metal (gears, plates, armour; docs/WORLD.md §2.2): only waxed variants, picked by
 * exposure the way rain and sun age real copper — up-facing open faces keep the warm exposed tone, sides weather,
 * creases, undersides and the damp foot go verdigris, and vertical drip runs (a noise long in y) carry green down from
 * joints. Never a per-block coin flip.
 */
public final class Patina {
    private Patina() {
    }

    /** Stage ramps, fresh → green, one per copper form. */
    public static final Mat[] CUT = {Mat.of("WAXED_CUT_COPPER"), Mat.of("WAXED_EXPOSED_CUT_COPPER"),
            Mat.of("WAXED_WEATHERED_CUT_COPPER"), Mat.of("WAXED_OXIDIZED_CUT_COPPER")};
    public static final Mat[] BLOCK = {Mat.of("WAXED_COPPER_BLOCK"), Mat.of("WAXED_EXPOSED_COPPER"),
            Mat.of("WAXED_WEATHERED_COPPER"), Mat.of("WAXED_OXIDIZED_COPPER")};
    public static final Mat[] CHISELED = {Mat.of("WAXED_CHISELED_COPPER", null, null, null),
            Mat.of("WAXED_EXPOSED_CHISELED_COPPER", null, null, null), Mat.of("WAXED_WEATHERED_CHISELED_COPPER", null, null, null),
            Mat.of("WAXED_OXIDIZED_CHISELED_COPPER", null, null, null)};
    public static final Mat[] GRATE = {Mat.of("WAXED_COPPER_GRATE", null, null, null), Mat.of("WAXED_EXPOSED_COPPER_GRATE", null, null, null),
            Mat.of("WAXED_WEATHERED_COPPER_GRATE", null, null, null), Mat.of("WAXED_OXIDIZED_COPPER_GRATE", null, null, null)};

    /** Block id of a waxed copper stage for a part name: {@code ""} copper, {@code exposed_}, {@code weathered_}, {@code oxidized_}. */
    public static final String[] STAGE = {"", "EXPOSED_", "WEATHERED_", "OXIDIZED_"};

    /**
     * Age 0 (fresh) .. 3 (verdigris) of a surface cell: {@code bias} shifts the whole piece (0 = neutral, +1 one stage
     * greener), {@code groundY} is the damp foot below which everything greens.
     */
    public static int age(Skin.Cell c, long salt, double bias, int groundY) {
        double drip = Rand.patch(salt, c.x * 1.1, c.y * 0.16, c.z * 1.1, 2.2);       // vertical runs
        double blot = Rand.patch(salt + 3, c.x, c.y, c.z, 4.5);
        double a = 1.35 - 0.95 * c.ny + 1.25 * c.enclosure + 0.55 * drip + 0.35 * blot + bias;
        if (c.y <= groundY + 1) a += 1.0;
        return (int) Math.max(0, Math.min(3, Math.floor(a)));
    }

    /** A skin painting the given parts in {@code ramp} by {@link #age}. */
    public static Skin skin(Mat[] ramp, long salt, double bias, int groundY, Skin other, String... parts) {
        java.util.Set<String> mine = java.util.Set.of(parts);
        return c -> {
            if (!mine.isEmpty() && !mine.contains(c.part)) return other == null ? null : other.pick(c);
            return ramp[age(c, salt, bias, groundY)];
        };
    }
}
