package gg.resona.mob;

import gg.resona.mob.body.BodySpec;
import gg.resona.mob.model.EquipSpec;
import gg.resona.mob.model.Gait;
import gg.resona.mob.model.MobDef;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.EquipmentSlot;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Original mob bodies (docs/modules/mob_bodies.md): every model and equipment asset the content names is declared in
 * the resource pack sources, so a shipped body never falls back to the vanilla look by accident.
 */
class MobBodyContentTest {

    private static final Path PACK = Path.of("../resourcepack");

    private static Set<String> declared(String dir, String section) throws Exception {
        Set<String> out = new HashSet<>();
        try (Stream<Path> files = Files.list(PACK.resolve(dir))) {
            for (Path f : files.filter(p -> p.toString().endsWith(".yml")).toList()) {
                YamlConfiguration y = YamlConfiguration.loadConfiguration(f.toFile());
                ConfigurationSection s = y.getConfigurationSection(section);
                if (s != null) out.addAll(s.getKeys(false));
            }
        }
        return out;
    }

    @Test
    void bodyModelsAndShellsAreInThePack() throws Exception {
        Set<String> items = declared("items", "items");
        Set<String> equipment = declared("equipment", "equipment");
        List<String> missing = new ArrayList<>();
        for (MobDef d : BundledMobContent.get().mobs.values()) {
            BodySpec b = d.body();
            if (b != null) for (String m : b.models()) if (!items.contains(m)) missing.add(d.id() + ": model " + m);
            for (var e : d.equipment().entrySet()) {
                EquipSpec s = e.getValue();
                if (s.asset() != null && !equipment.contains(s.asset())) missing.add(d.id() + ": asset " + s.asset());
                if (s.model() != null && s.model().startsWith("mob_body/") && !items.contains(s.model())) {
                    missing.add(d.id() + ": model " + s.model());
                }
                if (e.getKey() == EquipmentSlot.BODY && s.asset() == null) missing.add(d.id() + ": body slot without asset");
            }
        }
        assertTrue(missing.isEmpty(), () -> String.join("\n", missing));
    }

    /**
     * User order 2026-12-20 ("온리 모델링만으로 자체제작"): no mob may show a vanilla body or pose.
     * Every mob hides its base, wears no equipment shell layer, and its rig has walk + attack/cast
     * frames (oozes move by contracting but still lunge with an attack frame, mob_remake.md §7).
     * Mirrors tools/pack/audit_mob_bodies.py.
     */
    @Test
    void everyMobIsAFullyCustomRig() {
        List<String> bad = new ArrayList<>();
        for (MobDef d : BundledMobContent.get().mobs.values()) {
            BodySpec b = d.body();
            if (!d.nameplate() && d.tags().contains("summoned") && gg.resona.mob.rule.RuleBook.bodies().contains(d.id())) continue; // hit box of a prop
            if (b == null || b.parts().isEmpty()) {
                bad.add(d.id() + ": no rig parts");
                continue;
            }
            if (!b.hideBase()) bad.add(d.id() + ": base not hidden (vanilla body/pose visible)");
            for (var e : d.equipment().entrySet()) {
                if (e.getValue().asset() != null) {
                    bad.add(d.id() + ": equipment shell " + e.getValue().asset() + " on " + e.getKey());
                }
            }
            BodySpec.Part main = b.parts().getFirst();
            if (main.walk().isEmpty() && d.move() != Gait.SURGE && b.bob() <= 0) bad.add(d.id() + ": no walk frames");
            if (b.parts().stream().noneMatch(p -> p.attack() != null)) {
                bad.add(d.id() + ": no attack/cast frame");
            }
        }
        assertTrue(bad.isEmpty(), () -> String.join("\n", bad));
    }

    /**
     * A hidden base still renders its equipment on the invisible vanilla bones (a floating axe, crossbow or helmet
     * beside the rig), so a rig mob carries its weapon and head in the rig itself (docs/modules/mob_bodies.md §6.11).
     * Mirrors tools/pack/audit_mob_bodies.py.
     */
    @Test
    void hiddenBasesShowNoVanillaItem() {
        List<String> bad = new ArrayList<>();
        for (MobDef d : BundledMobContent.get().mobs.values()) {
            if (d.body() != null && d.body().hideBase() && !d.equipment().isEmpty()) bad.add(d.id() + ": " + d.equipment().keySet());
        }
        assertTrue(bad.isEmpty(), () -> String.join("\n", bad));
    }

    /** User order 2026-12-24: no mob moves like a vanilla one; every movement style is in use, fliers turn with their flight. */
    @Test
    void gaitsMatchTheBodies() {
        Set<Gait> used = java.util.EnumSet.noneOf(Gait.class);
        List<String> bad = new ArrayList<>();
        for (MobDef d : BundledMobContent.get().mobs.values()) {
            used.add(d.move());
            if (d.move() == Gait.SOAR && !d.body().pitch()) bad.add(d.id() + ": soars without pitch");
            if (d.move() == Gait.SOAR && d.attack() != gg.resona.mob.model.AttackStyle.MELEE) bad.add(d.id() + ": only melee mobs can stoop");
        }
        assertTrue(bad.isEmpty(), () -> String.join("\n", bad));
        assertTrue(used.containsAll(List.of(Gait.values())), used::toString);
    }
}
