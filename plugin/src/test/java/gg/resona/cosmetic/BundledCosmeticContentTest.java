package gg.resona.cosmetic;

import gg.resona.core.content.ContentIssues;
import gg.resona.cosmetic.content.CosmeticValidator;
import gg.resona.cosmetic.model.CosmeticDef;
import gg.resona.cosmetic.model.DyeDef;
import gg.resona.cosmetic.model.MountDef;
import gg.resona.cosmetic.model.PetDef;
import gg.resona.cosmetic.model.Source;
import gg.resona.cosmetic.wardrobe.AppearanceCatalog;
import gg.resona.item.model.ItemCategory;
import gg.resona.item.model.ItemDef;
import gg.resona.progression.achievement.AchievementDef;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The shipped pets, mounts and dyes parse cleanly and every earn source resolves against the real content. */
class BundledCosmeticContentTest {

    private static final BundledCosmeticContent C = BundledCosmeticContent.get();

    private static List<CosmeticDef> all() {
        List<CosmeticDef> out = new ArrayList<>();
        out.addAll(C.pets.values());
        out.addAll(C.mounts.values());
        out.addAll(C.dyes.values());
        return out;
    }

    @Test
    void parsesWithoutIssues() {
        assertEquals(List.of(), C.issues.all().stream().map(Object::toString).toList());
        assertEquals(10, C.pets.size());
        assertEquals(6, C.mounts.size());
        assertEquals(18, C.dyes.size());
    }

    @Test
    void everySourceResolvesAgainstBundledContent() {
        ContentIssues issues = new ContentIssues();
        CosmeticValidator.validate(all(), C.lookup(), issues);
        assertEquals(List.of(), issues.all().stream().map(Object::toString).toList());
    }

    @Test
    void unlockItemsAreTokensThatNameTheirCosmetic() {
        for (CosmeticDef d : all()) {
            ItemDef item = C.items.get(d.item());
            assertTrue(item != null, d.id() + ": missing item " + d.item());
            assertEquals(ItemCategory.TOKEN, item.category(), d.item());
            assertEquals(d.kind().id() + "_" + d.id(), d.item(), "unlock item id follows <kind>_<id>");
            assertTrue(item.model() != null && item.model().equals("cosmetic/" + d.kind().id() + "/" + d.id()), d.item() + " model");
        }
    }

    @Test
    void everyCosmeticHasAnEarnPathWithoutMoney() {
        // Never pay-to-win: something besides a gold shop must hand out each one, except the common starter mount.
        for (CosmeticDef d : all()) {
            boolean other = d.sources().stream().anyMatch(s -> s.type() != Source.Type.SHOP);
            if (!other) assertTrue(d instanceof MountDef m && m.rarity().ordinal() == 0, d.id() + " is only sold");
        }
    }

    @Test
    void mountsShareOneSpeedAndPetsStayAwayFromTheOwner() {
        CosmeticConfig cfg = CosmeticConfig.defaults();
        for (MountDef m : C.mounts.values()) assertTrue(m.stride().size() >= 2, m.id() + " needs two stride frames");
        // one shared speed: about 11 blocks/s, faster than a sprint (5.6) and under vanilla's fastest horse (14.2)
        double bps = MountDef.blocksPerSecond(cfg.mountSpeed());
        assertTrue(bps > 9 && bps < 13, "shared mount speed " + bps);
        // a jump on flat ground must not reach the rider's safe fall distance (3 blocks), or hopping would hurt
        assertTrue(cfg.mountJump() <= 0.6, "shared jump " + cfg.mountJump());
        for (PetDef p : C.pets.values()) {
            assertTrue(Math.hypot(p.side(), p.back()) >= 0.5, p.id());
            assertTrue(p.frames().size() >= 1, p.id());
        }
    }

    @Test
    void dyeColoursComeFromThePalette() throws Exception {
        YamlConfiguration pal = new YamlConfiguration();
        pal.loadFromString(Files.readString(Path.of("../resourcepack/palette.yml"), StandardCharsets.UTF_8));
        Set<Integer> seen = new HashSet<>();
        for (DyeDef d : C.dyes.values()) {
            List<String> ramp = ramp(pal, d.ramp());
            assertTrue(ramp != null, d.id() + ": unknown ramp " + d.ramp());
            assertTrue(d.tone() < ramp.size(), d.id() + ": tone out of ramp");
            int want = Integer.parseInt(ramp.get(d.tone()).substring(1), 16);
            assertEquals(want, d.color(), d.id() + " colour must equal " + d.ramp() + "." + d.tone());
            assertTrue(seen.add(d.color()), d.id() + " duplicates another dye colour");
        }
    }

    private static List<String> ramp(YamlConfiguration pal, String name) {
        for (String group : pal.getKeys(false)) {
            ConfigurationSection g = pal.getConfigurationSection(group);
            if (g != null && g.isList(name)) return g.getStringList(name);
        }
        return null;
    }

    @Test
    void collectionAchievementGoalsAreReachable() {
        @SuppressWarnings("unchecked")
        Map<String, AchievementDef> ach = (Map<String, AchievementDef>) C.registries.get("achievements");
        AppearanceCatalog catalog = AppearanceCatalog.build(C.items.values());
        Map<String, Integer> totals = Map.of("appearances", catalog.size(), "dyes", C.dyes.size(), "pets", C.pets.size(),
                "mounts", C.mounts.size());
        for (String id : List.of("coll_wardrobe", "coll_dyes", "coll_pets", "coll_mounts")) {
            AchievementDef a = ach.get(id);
            assertTrue(a != null, id);
            String param = id.equals("coll_wardrobe") ? "appearances" : id.substring(5);
            long top = a.tiers().get(a.tiers().size() - 1).goal();
            assertTrue(top <= totals.get(param), id + " top goal " + top + " > " + totals.get(param));
        }
    }

    @Test
    void appearanceCatalogGroupsSharedModels() {
        AppearanceCatalog catalog = AppearanceCatalog.build(C.items.values());
        assertTrue(catalog.size() > 100, "catalog " + catalog.size());
        int items = 0;
        for (var a : catalog.all()) {
            items += a.items().size();
            assertTrue(a.kind().startsWith("weapon:") || a.slot().isArmor(), a.id());
            for (String i : a.items()) assertEquals(a, catalog.ofItem(i));
            assertTrue(a.kind().equals(a.kind().toLowerCase(Locale.ROOT)));
        }
        assertTrue(items >= catalog.size());
    }
}
