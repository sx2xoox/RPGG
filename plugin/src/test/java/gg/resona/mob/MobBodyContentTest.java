package gg.resona.mob;

import gg.resona.mob.body.BodySpec;
import gg.resona.mob.model.EquipSpec;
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
}
