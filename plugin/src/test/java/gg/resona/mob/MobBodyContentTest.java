package gg.resona.mob;

import gg.resona.mob.body.BodySpec;
import gg.resona.mob.model.EquipSpec;
import gg.resona.mob.model.AttackStyle;
import gg.resona.mob.model.MobDef;
import gg.resona.mob.runtime.MobFactory;
import gg.resona.combat.Element;
import org.bukkit.Material;
import org.bukkit.entity.AbstractSkeleton;
import org.bukkit.entity.Pillager;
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
     * frames (squash oozes move by squash; the clockwork beetle and hush echo have no attack pose).
     * Mirrors tools/pack/audit_mob_bodies.py.
     */
    @Test
    void everyMobIsAFullyCustomRig() {
        Set<String> noAttackPose = Set.of("rust_ooze", "rust_ooze_verdigris", "ember_ooze",
                "ember_ooze_swollen", "null_ooze", "null_ooze_clear", "clockwork_beetle", "hush_echo");
        List<String> bad = new ArrayList<>();
        for (MobDef d : BundledMobContent.get().mobs.values()) {
            BodySpec b = d.body();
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
            if (main.walk().isEmpty() && !b.squash() && b.bob() <= 0) bad.add(d.id() + ": no walk frames");
            if (b.parts().stream().noneMatch(p -> p.attack() != null) && !noAttackPose.contains(d.id())) {
                bad.add(d.id() + ": no attack/cast frame");
            }
        }
        assertTrue(bad.isEmpty(), () -> String.join("\n", bad));
    }

    /**
     * A hidden base still renders its equipment on the invisible vanilla bones (a floating axe, crossbow or helmet
     * beside the rig), so a rig mob carries its weapon and head in the rig itself (docs/modules/mob_bodies.md §6.11).
     * The only equipment left is a plain bow / crossbow for the vanilla ranged goals, which MobFactory draws with the
     * empty {@code mob/hidden} model; mobs the brain shoots for do not need even that.
     * Mirrors tools/pack/audit_mob_bodies.py.
     */
    @Test
    void hiddenBasesShowNoVanillaItem() throws Exception {
        Set<String> items = declared("items", "items");
        List<String> bad = new ArrayList<>();
        boolean launcher = false;
        for (MobDef d : BundledMobContent.get().mobs.values()) {
            BodySpec b = d.body();
            if (b == null || !b.hideBase()) continue;
            Class<?> type = d.entity().getEntityClass();
            boolean vanillaRanged = d.attack() == AttackStyle.RANGED && d.attackElement() == Element.PHYSICAL
                    && type != null && (AbstractSkeleton.class.isAssignableFrom(type) || Pillager.class.isAssignableFrom(type));
            for (var e : d.equipment().entrySet()) {
                EquipSpec s = e.getValue();
                Material m = s.material() == null ? null : Material.matchMaterial(s.material());
                if (m == null || !MobFactory.keptOnHiddenBase(e.getKey(), m) || s.model() != null || s.item() != null) {
                    bad.add(d.id() + ": " + e.getKey() + " item on a hidden base (carry it in the rig instead)");
                } else if (!vanillaRanged) {
                    bad.add(d.id() + ": " + e.getKey() + " launcher kept but no vanilla ranged goal uses it");
                } else {
                    launcher = true;
                }
            }
        }
        if (launcher && !items.contains(MobFactory.HIDDEN_MODEL)) bad.add("pack lacks " + MobFactory.HIDDEN_MODEL);
        assertTrue(bad.isEmpty(), () -> String.join("\n", bad));
    }
}
