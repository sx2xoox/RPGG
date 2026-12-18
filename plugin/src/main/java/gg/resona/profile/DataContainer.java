package gg.resona.profile;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.HashMap;
import java.util.Map;

/**
 * JSON document holding all {@link DataKey} sections of an account or character.
 * Sections are decoded lazily on first access and re-encoded on save. Sections owned by modules that
 * are not loaded (e.g. disabled feature) are preserved verbatim.
 *
 * <p>Main-thread only. {@link #encode()} produces an immutable snapshot string safe to hand to the
 * database thread.
 */
public final class DataContainer {

    public static final Gson GSON = new GsonBuilder().disableHtmlEscaping().serializeSpecialFloatingPointValues().create();

    private final Map<String, JsonElement> raw = new HashMap<>();
    private final Map<String, Object> decoded = new HashMap<>();
    private boolean dirty;

    public static DataContainer decode(String json) {
        DataContainer c = new DataContainer();
        if (json != null && !json.isBlank()) {
            JsonObject o = JsonParser.parseString(json).getAsJsonObject();
            for (Map.Entry<String, JsonElement> e : o.entrySet()) c.raw.put(e.getKey(), e.getValue());
        }
        return c;
    }

    public <T> T get(DataKey<T> key) {
        Object v = decoded.get(key.id());
        if (v != null) return key.type().cast(v);
        JsonElement el = raw.get(key.id());
        T value = null;
        if (el != null) {
            try {
                value = GSON.fromJson(el, key.type());
            } catch (RuntimeException ex) {
                // Corrupt section: keep raw copy under a backup key so it can be recovered manually.
                raw.put(key.id() + ".corrupt", el);
            }
        }
        if (value == null) value = key.defaults().get();
        decoded.put(key.id(), value);
        return value;
    }

    public <T> void set(DataKey<T> key, T value) {
        decoded.put(key.id(), value);
        dirty = true;
    }

    public boolean has(DataKey<?> key) {
        return decoded.containsKey(key.id()) || raw.containsKey(key.id());
    }

    public void remove(DataKey<?> key) {
        decoded.remove(key.id());
        raw.remove(key.id());
        dirty = true;
    }

    /** Ids of the sections in this document (decoded or raw), sorted. Read-only; does not decode anything. */
    public java.util.SortedSet<String> sectionIds() {
        java.util.TreeSet<String> out = new java.util.TreeSet<>(raw.keySet());
        out.addAll(decoded.keySet());
        return out;
    }

    public void markDirty() {
        dirty = true;
    }

    public boolean isDirty() {
        return dirty;
    }

    public String encode() {
        JsonObject o = new JsonObject();
        for (Map.Entry<String, JsonElement> e : raw.entrySet()) o.add(e.getKey(), e.getValue());
        for (Map.Entry<String, Object> e : decoded.entrySet()) o.add(e.getKey(), GSON.toJsonTree(e.getValue()));
        dirty = false;
        return GSON.toJson(o);
    }
}
