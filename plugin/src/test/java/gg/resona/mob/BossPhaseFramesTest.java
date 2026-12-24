package gg.resona.mob;

import gg.resona.mob.body.BodyFrames;
import gg.resona.mob.body.BodySpec;
import gg.resona.mob.model.BossPhase;
import gg.resona.mob.model.BossSpec;
import gg.resona.mob.model.MobDef;
import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Per-phase body frames ({@code boss.phases[].frames}, docs/modules/mob.md §3.3): merge, pick, and Velkar's set. */
class BossPhaseFramesTest {

    private static final BodySpec.Part PART = new BodySpec.Part("k", 0, 0, 0, 1, List.of("k_a", "k_b"), "k_atk", 0);

    /** The frame shown with no in-between frames in the pack. */
    private static String show(BodySpec.Part p, BodySpec.Frames over, boolean moving, int step, boolean attacking, boolean casting) {
        return BodyFrames.of(p, over, m -> false).at(moving, step / 2.0, casting, false, attacking ? 0 : -1, 0, 6);
    }

    @Test
    void overrideFramesWinAndCastBeatsAttack() {
        BodySpec.Frames castOnly = new BodySpec.Frames(null, List.of(), null, "k_cast");
        assertEquals("k", show(PART, castOnly, false, 0, false, false));
        assertEquals("k_b", show(PART, castOnly, true, 1, false, false));
        assertEquals("k_atk", show(PART, castOnly, false, 0, true, false));
        assertEquals("k_cast", show(PART, castOnly, false, 0, true, true));
        BodySpec.Frames p2 = new BodySpec.Frames("k2", List.of("k2_a", "k2_b"), "k2_atk", null);
        assertEquals("k2", show(PART, p2, false, 0, false, false));
        assertEquals("k2_a", show(PART, p2, true, 2, false, false));
        assertEquals("k2_atk", show(PART, p2, false, 0, true, true));   // no cast frame: attack pose
        assertEquals("k", show(PART, null, false, 0, false, true));     // no override: the part's own
    }

    @Test
    void phasesMergeCumulativelyPerPart() {
        BodySpec.Frames cast = new BodySpec.Frames(null, List.of(), null, "k_cast");
        BodySpec.Frames p2 = new BodySpec.Frames("k2", List.of("k2_a"), "k2_atk", null);
        BossSpec spec = new BossSpec(20, 15, 0, 1, 0.05, BossBar.Color.PURPLE, BossBar.Overlay.PROGRESS, List.of(
                new BossPhase(1.0, List.of(), "", 0, 0, 0, List.of(cast)),
                new BossPhase(0.6, List.of(), "", 0, 0, 0, Arrays.asList(p2, null)),
                new BossPhase(0.3, List.of(), "", 0, 0, 0)), "");
        assertEquals(List.of(cast), spec.framesThrough(0));
        List<BodySpec.Frames> two = spec.framesThrough(1);
        assertEquals(2, two.size());
        assertEquals(new BodySpec.Frames("k2", List.of("k2_a"), "k2_atk", "k_cast"), two.get(0));
        assertNull(two.get(1));
        assertEquals(two, spec.framesThrough(2));
        assertEquals(two, spec.framesThrough(9));
    }

    @Test
    void velkarSwapsToThePhaseTwoRigAndItsFramesAreInThePack() throws Exception {
        MobDef v = BundledMobContent.get().mobs.get("velkar");
        assertNotNull(v);
        assertNotNull(v.boss());
        BodySpec.Frames p1 = v.boss().framesThrough(0).get(0);
        assertEquals("mob_body/velkar_rm_cast", p1.cast());
        BodySpec.Frames p2 = v.boss().framesThrough(1).get(0);
        assertEquals("mob_body/velkar_rm_p2", p2.model());
        assertEquals("mob_body/velkar_rm_p2_atk", p2.attack());
        assertEquals("mob_body/velkar_rm_p2_cast", p2.cast());
        assertTrue(p2.walk().contains("mob_body/velkar_rm_p2_a") && p2.walk().contains("mob_body/velkar_rm_p2_b"));
        assertEquals("mob_body/velkar_rm_p2_a", show(v.body().parts().get(0), p2, true, 0, false, false));

        Set<String> declared = new HashSet<>();
        try (Stream<Path> files = Files.list(Path.of("../resourcepack/items"))) {
            for (Path f : files.filter(p -> p.toString().endsWith(".yml")).toList()) {
                ConfigurationSection s = YamlConfiguration.loadConfiguration(f.toFile()).getConfigurationSection("items");
                if (s != null) declared.addAll(s.getKeys(false));
            }
        }
        List<String> missing = new ArrayList<>();
        for (MobDef d : BundledMobContent.get().mobs.values()) {
            if (d.boss() == null) continue;
            for (BossPhase ph : d.boss().phases()) {
                for (BodySpec.Frames f : ph.frames()) {
                    if (f == null) continue;
                    for (String m : f.models()) if (!declared.contains(m)) missing.add(d.id() + ": " + m);
                }
            }
        }
        assertTrue(missing.isEmpty(), () -> String.join("\n", missing));
    }

    @Test
    void aPhaseCanStartHoveringAndLaterPhasesKeepIt() {
        BossSpec spec = new BossSpec(20, 15, 0, 1, 0.05, BossBar.Color.PURPLE, BossBar.Overlay.PROGRESS, List.of(
                new BossPhase(1.0, List.of(), "", 0, 0, 0),
                new BossPhase(0.6, List.of(), "", 0, 0, 0, List.of(), 0.12),
                new BossPhase(0.3, List.of(), "", 0, 0, 0)), "");
        assertEquals(0.0, spec.bobThrough(0, 0), 1e-9);
        assertEquals(0.05, spec.bobThrough(0, 0.05), 1e-9);
        assertEquals(0.12, spec.bobThrough(1, 0), 1e-9);
        assertEquals(0.12, spec.bobThrough(2, 0), 1e-9);
    }

    @Test
    void velkarFloatsHigherFromPhaseTwo() {
        MobDef v = BundledMobContent.get().mobs.get("velkar");
        assertTrue(v.boss().bobThrough(0, v.body().bob()) > 0);
        assertTrue(v.boss().bobThrough(1, v.body().bob()) > v.boss().bobThrough(0, v.body().bob()));
    }
}
