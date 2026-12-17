package gg.resona.profession;

import gg.resona.profession.content.RecipeParser;
import gg.resona.profession.model.BuffDef;
import gg.resona.profession.model.FishTableDef;
import gg.resona.profession.model.GatheringDef;
import gg.resona.profession.model.NodeDef;
import gg.resona.profession.model.Profession;
import gg.resona.profession.model.ProfessionDef;
import gg.resona.profession.model.RecipeDef;
import org.bukkit.Material;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;

/**
 * Immutable lookup snapshot of the profession content, rebuilt after every content load and read by the async chunk
 * scanner, so it must never be mutated after construction.
 */
public final class ContentView {

    public static final ContentView EMPTY = new ContentView(Map.of(), Map.of(), Map.of(), Map.of(), z -> z, 0);

    private final Map<Profession, ProfessionDef> professions;
    private final Map<String, NodeDef> nodes;
    /** canonical zone → block → candidate defs (content order). */
    private final Map<String, Map<Material, List<NodeDef>>> byZone;
    /** Blocks of any indexed (promoted or sparkling) def. */
    private final Set<Material> indexedBlocks;
    private final Map<String, FishTableDef> fishByZone;
    private final Map<String, FishTableDef> fishById;
    private final Map<Profession, List<RecipeDef>> recipes;
    private final Map<String, RecipeDef> recipeById;
    private final Map<String, BuffDef> buffs;
    private final int generation;

    public ContentView(Map<String, ProfessionDef> professions, Map<String, GatheringDef> gathering, Map<String, RecipeDef> recipes,
                       Map<String, BuffDef> buffs, UnaryOperator<String> canonicalZone, int generation) {
        Map<Profession, ProfessionDef> p = new EnumMap<>(Profession.class);
        for (ProfessionDef d : professions.values()) p.put(d.type(), d);
        this.professions = Map.copyOf(p);

        Map<String, NodeDef> n = new HashMap<>();
        Map<String, Map<Material, List<NodeDef>>> z = new HashMap<>();
        Set<Material> indexed = EnumSet.noneOf(Material.class);
        Map<String, FishTableDef> fz = new HashMap<>();
        Map<String, FishTableDef> fi = new HashMap<>();
        for (GatheringDef g : gathering.values()) {
            String zone = canonicalZone.apply(g.zone());
            if (zone == null) continue;
            switch (g) {
                case NodeDef d -> {
                    n.put(d.id(), d);
                    Map<Material, List<NodeDef>> m = z.computeIfAbsent(zone, k -> new HashMap<>());
                    for (Material b : d.blocks()) m.computeIfAbsent(b, k -> new ArrayList<>()).add(d);
                    if (d.promoted() || d.sparkle()) indexed.addAll(d.blocks());
                }
                case FishTableDef f -> {
                    fz.putIfAbsent(zone, f);
                    fi.put(f.id(), f);
                }
            }
        }
        Map<String, Map<Material, List<NodeDef>>> frozen = new HashMap<>();
        for (Map.Entry<String, Map<Material, List<NodeDef>>> e : z.entrySet()) {
            Map<Material, List<NodeDef>> inner = new EnumMap<>(Material.class);
            for (Map.Entry<Material, List<NodeDef>> ie : e.getValue().entrySet()) {
                List<NodeDef> l = new ArrayList<>(ie.getValue());
                l.sort(Comparator.comparing(NodeDef::id)); // stable order independent of file layout
                inner.put(ie.getKey(), List.copyOf(l));
            }
            frozen.put(e.getKey(), java.util.Collections.unmodifiableMap(inner));
        }
        this.nodes = Map.copyOf(n);
        this.byZone = Map.copyOf(frozen);
        this.indexedBlocks = java.util.Collections.unmodifiableSet(indexed);
        this.fishByZone = Map.copyOf(fz);
        this.fishById = Map.copyOf(fi);

        Map<Profession, List<RecipeDef>> r = new EnumMap<>(Profession.class);
        for (Profession prof : Profession.VALUES) r.put(prof, new ArrayList<>());
        for (RecipeDef d : recipes.values()) r.get(d.profession()).add(d);
        Comparator<RecipeDef> order = Comparator.<RecipeDef>comparingInt(d -> {
            int i = RecipeParser.CATEGORY_ORDER.indexOf(d.category());
            return i < 0 ? 99 : i;
        }).thenComparingInt(RecipeDef::level).thenComparing(RecipeDef::id);
        Map<Profession, List<RecipeDef>> rf = new EnumMap<>(Profession.class);
        for (Map.Entry<Profession, List<RecipeDef>> e : r.entrySet()) {
            e.getValue().sort(order);
            rf.put(e.getKey(), List.copyOf(e.getValue()));
        }
        this.recipes = java.util.Collections.unmodifiableMap(rf);
        this.recipeById = Map.copyOf(recipes);
        this.buffs = Map.copyOf(buffs);
        this.generation = generation;
    }

    public ProfessionDef profession(Profession p) {
        return professions.get(p);
    }

    public Collection<NodeDef> nodes() {
        return nodes.values();
    }

    public NodeDef node(String id) {
        return nodes.get(id);
    }

    /** Candidate defs of a block type in a zone (empty when none). */
    public List<NodeDef> candidates(String zone, Material block) {
        if (zone == null) return List.of();
        Map<Material, List<NodeDef>> m = byZone.get(zone);
        if (m == null) return List.of();
        return m.getOrDefault(block, List.of());
    }

    public boolean hasNodes(String zone) {
        return zone != null && byZone.containsKey(zone);
    }

    public boolean indexed(Material block) {
        return indexedBlocks.contains(block);
    }

    public boolean anyIndexed() {
        return !indexedBlocks.isEmpty();
    }

    public FishTableDef fishTable(String zone) {
        return zone == null ? null : fishByZone.get(zone);
    }

    public Collection<FishTableDef> fishTables() {
        return fishById.values();
    }

    public List<RecipeDef> recipes(Profession p) {
        return recipes.getOrDefault(p, List.of());
    }

    public RecipeDef recipe(String id) {
        return recipeById.get(id);
    }

    public Collection<RecipeDef> allRecipes() {
        return recipeById.values();
    }

    public BuffDef buff(String itemId) {
        return itemId == null ? null : buffs.get(itemId);
    }

    public Collection<BuffDef> buffs() {
        return buffs.values();
    }

    public int generation() {
        return generation;
    }
}
