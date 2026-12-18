package gg.resona.npc;

import gg.resona.ui.world.PlateStyle;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** {@code modules/npc.yml} plate overrides, and the stall profile against the stall it is tuned for (HubPlanner.stall). */
class NpcPlateConfigTest {

    static NpcConfig bundled() throws Exception {
        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString(Files.readString(Path.of("src/main/resources/modules/npc.yml"), StandardCharsets.UTF_8));
        return NpcConfig.load(y);
    }

    static NpcConfig of(String yaml) throws Exception {
        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString(yaml);
        return NpcConfig.load(y);
    }

    @Test
    void legacyForwardStillAppliesToEveryBand() throws Exception {
        NpcConfig c = of("nameplate:\n  npc:\n    garon: {forward: 0.6}\n");
        NpcConfig.PlateOverride o = c.plateOverride("garon");
        assertEquals(0.6f, o.placement("A").forward(), 1e-6);
        assertEquals(0.6f, o.placement("D").forward(), 1e-6);
        assertEquals(1f, o.placement("C").scale(), 1e-6);
        assertTrue(o.shows("D"));
        assertEquals(0f, c.plateOverride("nobody").placement("A").forward(), 1e-6);
    }

    @Test
    void profilesMergeWithTheNpcEntry() throws Exception {
        NpcConfig c = of("""
                nameplate:
                  profiles:
                    stall:
                      bands: [A, B, C]
                      A: {forward: 0.6, lift: 0.5, scale: 0.8}
                      C: {ahead: 2.9, top: 2.95}
                  npc:
                    emi: {profile: stall}
                    masa: {profile: stall, bands: [a, b], A: {lift: 0.1}}
                """);
        NpcConfig.PlateOverride emi = c.plateOverride("emi");
        assertFalse(emi.shows("D"));
        assertEquals(0.5f, emi.placement("A").lift(), 1e-6);
        assertEquals(0.8f, emi.placement("A").scale(), 1e-6);
        assertTrue(emi.placement("C").sign());
        assertFalse(emi.placement("B").sign());
        NpcConfig.PlateOverride masa = c.plateOverride("masa");
        assertEquals(List.of("A", "B"), masa.bands());
        assertEquals(0.1f, masa.placement("A").lift(), 1e-6);
        assertTrue(masa.placement("C").sign());
    }

    // ------------------------------------------------------------------ stall geometry (blocks above the NPC's feet)

    /** Mannequin passenger point (plates ride it). */
    static final double HEAD = 1.8;
    /**
     * Counter props (anvil, brewing stand, pot at y + 2 on the barrels either side of the merchant's gap): top face,
     * the inner side of the barrel column (lateral), and the corner nearest a camera standing at 45 degrees.
     */
    static final double PROP_TOP = 2.0;
    static final double PROP_FRONT = 1.5;
    static final double PROP_INNER = 0.5;
    static final double PROP_DIAG_NEAR = Math.sqrt(2) * 1.5;
    /** Awning underside and its front edge (in front of the NPC). */
    static final double AWNING = 3.0;
    static final double AWNING_FRONT = 2.5;
    static final double EYE = 1.62;
    /** At least as wide as any stall plate (the widest is rahim's 거래소 관리인 row, about 88 px). */
    static final int MAX_PLATE_PX = 96;
    /** A head plate lifted more than this floats off the head and stops reading as the NPC's (0.64 in screens/npc/plates/fix1/r2/03). */
    static final double MAX_LIFT = 0.3;

    static double plateHeight(int px, double scale) {
        return (px + PlateStyle.GEM_RISE) * PlateStyle.PX * scale;
    }

    @Test
    void stallPlatesFitUnderTheAwningAndClearTheCounter() throws Exception {
        NpcConfig c = bundled();
        NpcConfig.PlateOverride o = c.plateOverride("emi");
        for (String id : List.of("garon", "emi", "pio", "ben", "rahim", "masa")) assertEquals(o, c.plateOverride(id), id);
        assertFalse(o.shows("D"));
        for (NpcConfig.Band b : c.bands()) {
            if (!o.shows(b.name()) || b.plateScale() <= 0) continue;
            NpcConfig.BandPlacement p = o.placement(b.name());
            double scale = b.plateScale() * p.scale();
            boolean tall = !b.name().equals("C");
            double h = plateHeight(tall ? PlateStyle.Size.TALL.height : PlateStyle.Size.SHORT.height, scale);
            if (p.sign()) {
                // hangs in front of the awning, under its edge, so no part of the stall stands between it and the street
                assertTrue(p.ahead() > AWNING_FRONT + 0.2, b.name());
                assertTrue(p.top() <= AWNING, b.name());
                assertTrue(p.top() - h > PROP_TOP, b.name());
                continue;
            }
            double bottom = HEAD + c.plateHeight() + p.lift();
            assertTrue(bottom + h <= AWNING, b.name() + " top " + (bottom + h));
            assertTrue(p.lift() >= 0 && p.lift() <= MAX_LIFT, b.name() + " lift " + p.lift());
            // nearest distance of the band (hysteresis 0.5, A from 2.2 blocks: the counter keeps the player at 1.8+)
            double d = b.name().equals("A") ? 2.2 : bands(c, b) - c.plateHysteresis();
            // straight on, where the sight line passes the props the plate is either inside the gap between them
            // or its lower edge is above their tops
            double half = MAX_PLATE_PX * PlateStyle.PX * scale / 2;
            double t = (d - PROP_FRONT) / (d - p.forward());
            boolean inside = half * t < PROP_INNER;
            boolean over = EYE + (bottom - EYE) * t >= PROP_TOP;
            assertTrue(inside || over, b.name() + " half width " + half + ", lower edge " + (EYE + (bottom - EYE) * t));
            // B and later: from 45 degrees at the middle of the band the plate's lower edge clears the prop top.
            // (A at 45 degrees and 3 blocks would need the plate 0.86 above the head; the frontal talking view wins.)
            if (!b.name().equals("A")) {
                double mid = (bands(c, b) + b.to()) / 2;
                double need = EYE + (PROP_TOP - EYE) * (mid - p.forward()) / (mid - PROP_DIAG_NEAR);
                assertTrue(bottom >= need - 1e-6, b.name() + " bottom " + bottom + " < " + need);
            }
        }
    }

    static double bands(NpcConfig c, NpcConfig.Band b) {
        double from = 0;
        for (NpcConfig.Band x : c.bands()) {
            if (x == b) return from;
            from = x.to();
        }
        return from;
    }
}
