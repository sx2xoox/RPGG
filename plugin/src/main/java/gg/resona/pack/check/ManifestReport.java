package gg.resona.pack.check;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Comparison of references against a pack: per kind, how many distinct ids were checked and which are missing
 * (each with every origin that refers to it, sorted). Glyphs are compared with the glyph table
 * ({@code glyphs.json}), everything else with the {@link PackManifest}.
 */
public record ManifestReport(Map<PackReference.Kind, Integer> checked, Map<PackReference.Kind, List<Missing>> missing) {

    /** A missing id and the origins that reference it. */
    public record Missing(String id, List<String> origins) {
    }

    public static ManifestReport compare(PackManifest pack, Set<String> glyphs, Collection<PackReference> refs) {
        Map<PackReference.Kind, Map<String, Set<String>>> byKind = new EnumMap<>(PackReference.Kind.class);
        for (PackReference r : refs) {
            byKind.computeIfAbsent(r.kind(), k -> new TreeMap<>()).computeIfAbsent(r.id(), k -> new TreeSet<>()).add(r.origin());
        }
        Map<PackReference.Kind, Integer> checked = new EnumMap<>(PackReference.Kind.class);
        Map<PackReference.Kind, List<Missing>> missing = new EnumMap<>(PackReference.Kind.class);
        for (var e : byKind.entrySet()) {
            PackReference.Kind kind = e.getKey();
            checked.put(kind, e.getValue().size());
            List<Missing> out = new ArrayList<>();
            for (var ref : e.getValue().entrySet()) {
                boolean present = kind == PackReference.Kind.GLYPH ? glyphs.contains(ref.getKey()) : pack.has(kind, ref.getKey());
                if (!present) out.add(new Missing(ref.getKey(), List.copyOf(ref.getValue())));
            }
            if (!out.isEmpty()) missing.put(kind, List.copyOf(out));
        }
        return new ManifestReport(Map.copyOf(checked), Map.copyOf(missing));
    }

    public int missingCount() {
        int n = 0;
        for (List<Missing> l : missing.values()) n += l.size();
        return n;
    }

    public int checkedCount() {
        int n = 0;
        for (int c : checked.values()) n += c;
        return n;
    }

    public List<Missing> missing(PackReference.Kind kind) {
        return missing.getOrDefault(kind, List.of());
    }
}
