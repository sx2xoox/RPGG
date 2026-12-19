package gg.resona.zone.worldgen;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.persistence.PersistentDataType;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * What the zone module has generated in a world, stored in the world's persistent data container so the record lives
 * and dies with the world itself (wiping the plugin folder does not trigger a second hub).
 */
public final class BuiltState {

    private static final Gson GSON = new GsonBuilder().create();
    /** Old plain-JSON record; read when no compressed one exists, removed on the next save. */
    private static final NamespacedKey KEY = new NamespacedKey("resona", "zone_state");
    /**
     * Gzipped JSON. NBT strings are capped at 65,535 UTF-8 bytes, and the structure footprints of a few regions pass
     * that, after which the world's saved data silently stops being written; byte arrays have no such cap.
     */
    private static final NamespacedKey KEY_GZ = new NamespacedKey("resona", "zone_state_gz");

    /** Generated hub: center and ground level the plan was made for. */
    public static final class Hub {
        public int x;
        public int z;
        public int baseY;
        public int version;
        public long builtAt;
    }

    /** Generated shrine: resolved floor position and the palette signature it was built with. */
    public static final class Shrine {
        public int x;
        public int floorY;
        public int z;
        public String signature;
        public long builtAt;
    }

    /**
     * A structure placed by the site build planner (gg.resona.zone.build.StructureService): which plan version it was
     * built from, where (so a changed plan can restore the old footprint first) and how far the build got.
     */
    public static final class Structure {
        public String planner;
        public int version;
        public String signature;
        /** Inclusive footprint {minX, minZ, maxX, maxZ} and vertical range of the cells. */
        public int[] bbox;
        public int minY;
        public int maxY;
        /**
         * Columns the build wrote (cells and terrain ops), base64 of a bit set over {@link #bbox} indexed
         * {@code (z - minZ) * width + (x - minX)}; a rebuild restores only these. Null on records from before it existed.
         */
        public String footprint;
        /** planned | building | done */
        public String phase;
        /** Cells handled so far (resume point while building). */
        public long cells;
        public long total;
        public long builtAt;
    }

    public Hub hub;
    public Map<String, Shrine> shrines = new LinkedHashMap<>();
    public Map<String, Structure> structures = new LinkedHashMap<>();

    public static BuiltState load(World world) {
        byte[] gz = world.getPersistentDataContainer().get(KEY_GZ, PersistentDataType.BYTE_ARRAY);
        String json = gz != null ? gunzip(gz) : world.getPersistentDataContainer().get(KEY, PersistentDataType.STRING);
        if (json == null || json.isBlank()) return new BuiltState();
        try {
            BuiltState s = GSON.fromJson(json, BuiltState.class);
            if (s == null) return new BuiltState();
            if (s.shrines == null) s.shrines = new LinkedHashMap<>();
            if (s.structures == null) s.structures = new LinkedHashMap<>();
            return s;
        } catch (JsonParseException e) {
            return new BuiltState();
        }
    }

    public void save(World world) {
        world.getPersistentDataContainer().set(KEY_GZ, PersistentDataType.BYTE_ARRAY, gzip(GSON.toJson(this)));
        world.getPersistentDataContainer().remove(KEY);
    }

    static byte[] gzip(String json) {
        ByteArrayOutputStream out = new ByteArrayOutputStream(json.length() / 4 + 64);
        try (GZIPOutputStream z = new GZIPOutputStream(out)) {
            z.write(json.getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return out.toByteArray();
    }

    static String gunzip(byte[] gz) {
        try (GZIPInputStream z = new GZIPInputStream(new ByteArrayInputStream(gz))) {
            return new String(z.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            return null;
        }
    }

    public String toJson() {
        return GSON.toJson(this);
    }
}
