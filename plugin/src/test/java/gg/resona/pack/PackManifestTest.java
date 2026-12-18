package gg.resona.pack;

import gg.resona.pack.check.ManifestReport;
import gg.resona.pack.check.PackManifest;
import gg.resona.pack.check.PackReference;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PackManifestTest {

    static byte[] zip(String... entries) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipOutputStream z = new ZipOutputStream(out)) {
            for (int i = 0; i < entries.length; i += 2) {
                z.putNextEntry(new ZipEntry(entries[i]));
                z.write(entries[i + 1].getBytes(StandardCharsets.UTF_8));
                z.closeEntry();
            }
        }
        return out.toByteArray();
    }

    private static final String MCMETA = "{\"pack\":{\"description\":\"x\",\"min_format\":104,\"max_format\":[105,2]}}";

    @Test
    void readsAssetIdsFromEntryNames() throws IOException {
        PackManifest m = PackManifest.read(zip(
                "pack.mcmeta", MCMETA,
                "assets/resona/items/gem/ruby_1.json", "{}",
                "assets/resona/items/skill/fireball.json", "{}",
                "assets/minecraft/items/stick.json", "{}",
                "assets/resona/models/item/gem/ruby_1.json", "{}",
                "assets/resona/equipment/belfry_heavy.json", "{}",
                "assets/resona/font/hud.json", "{}",
                "assets/resona/font/screen/body_106.json", "{}",
                "assets/resona/textures/gui/sprites/tooltip/rare_background.png", "",
                "assets/resona/textures/gui/sprites/tooltip/rare_frame.png", "",
                "assets/resona/textures/gui/sprites/tooltip/epic_background.png", "",
                "assets/resona/textures/gui/sprites/tooltip/rare_background.png.mcmeta", "{}",
                "assets/resona/items/", "",
                "readme.txt", "x"));
        assertEquals(Set.of("resona:gem/ruby_1", "resona:skill/fireball", "minecraft:stick"), m.itemModels());
        assertEquals(Set.of("resona:belfry_heavy"), m.equipment());
        assertEquals(Set.of("resona:hud", "resona:screen/body_106"), m.fonts());
        assertEquals(Set.of("resona:rare"), m.tooltipStyles(), "a style needs both background and frame");
        assertTrue(m.hasMcmeta());
        assertEquals(104, m.minFormat());
        assertEquals(105, m.maxFormat());
    }

    @Test
    void legacyPackFormatAndMissingMcmeta() throws IOException {
        PackManifest legacy = PackManifest.read(zip("pack.mcmeta", "{\"pack\":{\"pack_format\":46,\"description\":\"\"}}"));
        assertEquals(46, legacy.minFormat());
        assertEquals(46, legacy.maxFormat());
        PackManifest none = PackManifest.read(zip("assets/resona/items/a.json", "{}"));
        assertFalse(none.hasMcmeta());
        PackManifest broken = PackManifest.read(zip("pack.mcmeta", "not json"));
        assertTrue(broken.hasMcmeta());
        assertEquals(-1, broken.minFormat());
    }

    @Test
    void notAZipYieldsEmptyManifest() throws IOException {
        PackManifest m = PackManifest.read("definitely not a zip".getBytes(StandardCharsets.UTF_8));
        assertFalse(m.hasMcmeta());
        assertEquals(0, m.entries());
    }

    @Test
    void reportListsMissingIdsWithAllOrigins() throws IOException {
        PackManifest m = PackManifest.read(zip(
                "pack.mcmeta", MCMETA,
                "assets/resona/items/gem/ruby_1.json", "{}",
                "assets/resona/equipment/belfry_heavy.json", "{}",
                "assets/resona/font/hud.json", "{}",
                "assets/resona/textures/gui/sprites/tooltip/rare_background.png", "",
                "assets/resona/textures/gui/sprites/tooltip/rare_frame.png", ""));
        List<PackReference> refs = List.of(
                PackReference.model("gem/ruby_1", "items:ruby_1"),
                PackReference.model("Resona:GEM/RUBY_1", "items:ruby_1_copy"),
                PackReference.model("skill/fireball", "skills:fireball"),
                PackReference.model("skill/fireball", "skills:fireball_alt"),
                new PackReference(PackReference.Kind.EQUIPMENT, "belfry_heavy", "items:helm"),
                new PackReference(PackReference.Kind.EQUIPMENT, "deep_heavy", "items:deep"),
                new PackReference(PackReference.Kind.TOOLTIP_STYLE, "rare", "rarity:rare"),
                new PackReference(PackReference.Kind.TOOLTIP_STYLE, "mythic", "rarity:mythic"),
                new PackReference(PackReference.Kind.FONT, "resona:hud", "glyphs.json:hud.hp.frame"),
                new PackReference(PackReference.Kind.FONT, "resona:menu", "glyphs.json:menu.bg.generic_6"),
                new PackReference(PackReference.Kind.GLYPH, "hud.hp.frame", "runtime"),
                new PackReference(PackReference.Kind.GLYPH, "icon.ui.missing", "npcs:bao.icon"));
        ManifestReport r = ManifestReport.compare(m, Set.of("hud.hp.frame"), refs);
        assertEquals(10, r.checkedCount(), "distinct ids per kind: 2 models, 2 equipment, 2 styles, 2 fonts, 2 glyphs");
        assertEquals(5, r.missingCount());
        assertEquals(List.of(new ManifestReport.Missing("resona:skill/fireball", List.of("skills:fireball", "skills:fireball_alt"))),
                r.missing(PackReference.Kind.ITEM_MODEL));
        assertEquals("resona:deep_heavy", r.missing(PackReference.Kind.EQUIPMENT).getFirst().id());
        assertEquals("resona:mythic", r.missing(PackReference.Kind.TOOLTIP_STYLE).getFirst().id());
        assertEquals("resona:menu", r.missing(PackReference.Kind.FONT).getFirst().id());
        assertEquals(List.of(new ManifestReport.Missing("icon.ui.missing", List.of("npcs:bao.icon"))), r.missing(PackReference.Kind.GLYPH));
    }

    @Test
    void emptyReport() {
        ManifestReport r = ManifestReport.compare(PackManifest.EMPTY, Set.of(), List.of());
        assertEquals(0, r.checkedCount());
        assertEquals(0, r.missingCount());
        assertTrue(r.missing(PackReference.Kind.GLYPH).isEmpty());
    }

    @Test
    void referenceIdsAreNormalised() {
        assertEquals("resona:gem/ruby_1", PackReference.model(" Gem/Ruby_1 ", "o").id());
        assertEquals("minecraft:stick", PackReference.model("minecraft:stick", "o").id());
        assertEquals("Hud.Case", new PackReference(PackReference.Kind.GLYPH, " Hud.Case ", "o").id(), "glyph names are case-sensitive");
    }
}
