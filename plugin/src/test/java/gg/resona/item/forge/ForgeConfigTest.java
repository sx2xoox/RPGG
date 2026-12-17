package gg.resona.item.forge;

import gg.resona.item.model.Rarity;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ForgeConfigTest {

    @Test
    void bundledModuleConfigMatchesDefaultsWithoutWarnings() throws Exception {
        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString(Files.readString(Path.of("src/main/resources/modules/item.yml")));
        List<String> warnings = new ArrayList<>();
        ForgeConfig parsed = ForgeConfig.parse(y.getConfigurationSection("forge"), warnings::add);
        assertTrue(warnings.isEmpty(), warnings::toString);
        assertEquals(ForgeConfig.defaults(), parsed, "modules/item.yml and the code defaults must agree");
    }

    @Test
    void invalidValuesFallBackWithWarnings() throws Exception {
        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString("""
                forge:
                  enhance:
                    gold-growth: 9
                  gems:
                    combine-chance: [1.0, 1.0]
                    rarity-socket-cap:
                      common: 2
                  salvage:
                    max-batch: 40
                    confirm-min-rarity: shiny
                """);
        List<String> warnings = new ArrayList<>();
        ForgeConfig c = ForgeConfig.parse(y.getConfigurationSection("forge"), warnings::add);
        ForgeConfig d = ForgeConfig.defaults();
        assertEquals(d.enhance().goldGrowth(), c.enhance().goldGrowth());
        assertEquals(d.gems().combineChance(), c.gems().combineChance());
        assertEquals(2, c.gems().rarityCap(Rarity.COMMON));
        assertEquals(9, c.salvage().maxBatch());
        assertEquals(Rarity.EPIC, c.salvage().confirmFrom());
        assertEquals(4, warnings.size(), warnings::toString);
    }
}
