package gg.resona.core.content;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Immutable-after-load registry of content definitions keyed by id. Swapped atomically on reload,
 * so readers on the main thread never observe a half-loaded registry.
 */
public final class ContentRegistry<T> {

    private final String type;
    private volatile Map<String, T> entries = Map.of();

    public ContentRegistry(String type) {
        this.type = type;
    }

    public String type() {
        return type;
    }

    public Optional<T> find(String id) {
        return Optional.ofNullable(id == null ? null : entries.get(id));
    }

    public T get(String id) {
        T t = id == null ? null : entries.get(id);
        if (t == null) throw new IllegalArgumentException("Unknown " + type + " '" + id + "'");
        return t;
    }

    public boolean contains(String id) {
        return id != null && entries.containsKey(id);
    }

    public Collection<T> all() {
        return entries.values();
    }

    public Map<String, T> asMap() {
        return entries;
    }

    public int size() {
        return entries.size();
    }

    void replace(Map<String, T> next) {
        this.entries = Collections.unmodifiableMap(new LinkedHashMap<>(next));
    }
}
