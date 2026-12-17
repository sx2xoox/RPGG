package gg.resona.npc.content;

import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Converts YAML values (sections, maps, lists) into plain Java maps/lists/scalars so the dialogue parsers work the
 * same on Bukkit sections and on nested list entries, and can be unit tested without a server.
 */
final class Plain {

    private Plain() {
    }

    static Object of(Object o) {
        if (o instanceof ConfigurationSection s) {
            Map<String, Object> m = new LinkedHashMap<>();
            for (String k : s.getKeys(false)) m.put(k, of(s.get(k)));
            return m;
        }
        if (o instanceof Map<?, ?> map) {
            Map<String, Object> m = new LinkedHashMap<>();
            for (Map.Entry<?, ?> e : map.entrySet()) m.put(String.valueOf(e.getKey()), of(e.getValue()));
            return m;
        }
        if (o instanceof List<?> l) {
            List<Object> out = new ArrayList<>(l.size());
            for (Object x : l) out.add(of(x));
            return out;
        }
        return o;
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> map(Object o) {
        return o instanceof Map<?, ?> ? (Map<String, Object>) o : null;
    }

    static List<?> list(Object o) {
        return o instanceof List<?> l ? l : null;
    }

    static boolean scalar(Object o) {
        return o instanceof String || o instanceof Number || o instanceof Boolean;
    }

    static String str(Object o) {
        return o == null ? null : String.valueOf(o);
    }

    /** Strings of a scalar or a list of scalars, null when the value is neither. */
    static List<String> strings(Object o) {
        if (o == null) return List.of();
        if (scalar(o)) return List.of(String.valueOf(o));
        List<?> l = list(o);
        if (l == null) return null;
        List<String> out = new ArrayList<>();
        for (Object x : l) {
            if (!scalar(x)) return null;
            out.add(String.valueOf(x));
        }
        return out;
    }

    /** Flat string arguments of a provider condition / hook action: scalar → {value: ...}, map → its scalar entries. */
    static Map<String, String> args(Object o) {
        Map<String, String> out = new LinkedHashMap<>();
        if (o == null) return out;
        if (scalar(o)) {
            out.put("value", String.valueOf(o));
            return out;
        }
        Map<String, Object> m = map(o);
        if (m != null) {
            for (Map.Entry<String, Object> e : m.entrySet()) {
                if (scalar(e.getValue())) out.put(e.getKey(), String.valueOf(e.getValue()));
                else {
                    List<String> l = strings(e.getValue());
                    if (l != null) out.put(e.getKey(), String.join(",", l));
                }
            }
        }
        return out;
    }

    static Integer integer(Object o) {
        if (o instanceof Integer || o instanceof Long || o instanceof Short) return ((Number) o).intValue();
        if (o instanceof String s) {
            try {
                return Integer.parseInt(s.strip());
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return null;
    }

    static Double number(Object o) {
        if (o instanceof Number n) return n.doubleValue();
        return null;
    }
}
