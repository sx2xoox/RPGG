package gg.resona.item.render;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.logging.Logger;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Pack index lookups behind 3D helmets and class variants of armor (docs/ART.md armor design language). */
class ItemModelsTest {

    private static final Logger LOG = Logger.getLogger("test");
    private static final String HEAD = """
            {"model":{"type":"minecraft:select","property":"minecraft:display_context",
             "cases":[{"when":"gui","model":{"type":"minecraft:model","model":"resona:item/armor/h"}}],
             "fallback":{"type":"minecraft:model","model":"resona:armor_hero/h"}}}""";
    private static final String FLAT = """
            {"model":{"type":"minecraft:model","model":"resona:item/armor/c"}}""";

    @AfterEach
    void reset() {
        ItemModels.load(null, LOG);
    }

    private static byte[] pack() throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream z = new ZipOutputStream(bytes)) {
            put(z, "assets/resona/items/armor/heavy_helmet_tundra.json", HEAD);
            put(z, "assets/resona/items/armor/heavy_helmet_tundra__cantor.json", HEAD);
            put(z, "assets/resona/items/armor/heavy_chest_tundra.json", FLAT);
            put(z, "assets/resona/items/armor/heavy_chest_tundra__cantor.json", FLAT);
            put(z, "assets/resona/items/armor/broken.json", "{not json");
            put(z, "assets/resona/equipment/tundra_heavy.json", "{}");
            put(z, "assets/resona/equipment/tundra_heavy__cantor.json", "{}");
        }
        return bytes.toByteArray();
    }

    private static void put(ZipOutputStream z, String name, String body) throws IOException {
        z.putNextEntry(new ZipEntry(name));
        z.write(body.getBytes(StandardCharsets.UTF_8));
        z.closeEntry();
    }

    @Test
    void indexesHeadModelsAndClassVariants() throws IOException {
        assertEquals(5, ItemModels.load(new ByteArrayInputStream(pack()), LOG));
        assertTrue(ItemModels.isHeadModel("armor/heavy_helmet_tundra"));
        assertTrue(ItemModels.isHeadModel("armor/heavy_helmet_tundra__cantor"));
        assertFalse(ItemModels.isHeadModel("armor/heavy_chest_tundra"));
        assertFalse(ItemModels.isHeadModel("armor/broken"));
        assertEquals("armor/heavy_chest_tundra__cantor", ItemModels.classModel("armor/heavy_chest_tundra", "cantor"));
        assertEquals("armor/heavy_chest_tundra", ItemModels.classModel("armor/heavy_chest_tundra", "vanguard"));
        assertEquals("armor/heavy_chest_tundra", ItemModels.classModel("armor/heavy_chest_tundra", null));
        assertEquals("tundra_heavy__cantor", ItemModels.classAsset("tundra_heavy", "cantor"));
        assertEquals("tundra_heavy", ItemModels.classAsset("tundra_heavy", "seeker"));
        assertNull(ItemModels.classAsset(null, "cantor"));
    }

    @Test
    void noPackMeansNoVariantsAndFlatHelmets() {
        ItemModels.load(null, LOG);
        assertFalse(ItemModels.isHeadModel("armor/heavy_helmet_tundra"));
        assertEquals("armor/heavy_chest_tundra", ItemModels.classModel("armor/heavy_chest_tundra", "cantor"));
        assertEquals("tundra_heavy", ItemModels.classAsset("tundra_heavy", "cantor"));
        assertTrue(ItemModels.usable("anything"));
    }
}
