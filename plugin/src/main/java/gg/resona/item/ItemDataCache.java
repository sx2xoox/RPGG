package gg.resona.item;

import gg.resona.item.model.ItemData;

import java.util.LinkedHashMap;
import java.util.Map;

/** Main-thread LRU of parsed item JSON. Cached instances are shared and must never be mutated. */
final class ItemDataCache {

    private static final ItemData CORRUPT = new ItemData();

    private final Map<String, ItemData> map;

    ItemDataCache(int capacity) {
        this.map = new LinkedHashMap<>(capacity * 4 / 3 + 1, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<String, ItemData> eldest) {
                return size() > capacity;
            }
        };
    }

    /** Returns the parsed data or null if the JSON is unreadable. */
    ItemData get(String json) {
        ItemData d = map.get(json);
        if (d == null) {
            d = ItemData.fromJson(json);
            map.put(json, d == null ? CORRUPT : d);
        }
        return d == CORRUPT ? null : d;
    }

    void clear() {
        map.clear();
    }
}
