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
    /** Counter prop top (anvil, brewing stand, pot on the counter at y + 2), 0.5-1.5 in front of the NPC. */
    static final double PROP_TOP = 2.0;
    static final double PROP_FRONT = 1.5;
    /** Awning underside and its front edge (in front of the NPC). */
    static final double AWNING = 3.0;
    static final double AWNING_FRONT = 2.5;
    static final double EYE = 1.62;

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
            // nearest distance of the band (hysteresis 0.5, A from 2.2 blocks: the counter keeps the player at 1.8+)
            double d = b.name().equals("A") ? 2.2 : bands(c, b) - c.plateHysteresis();
            double need = EYE + (PROP_TOP - EYE) * (d - p.forward()) / (d - PROP_FRONT);
            assertTrue(bottom >= need - 1e-6, b.name() + " bottom " + bottom + " < " + need);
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
