package gg.resona.profession.model;

import org.bukkit.Material;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Content of one profession ({@code content/professions}).
 *
 * @param stations    blocks that open this profession's crafting menu (crafting professions only)
 * @param perks       milestone (25/50/75/100) → the two choices, in display order
 * @param sparkle     RGB of the node sparkle particle (gathering)
 */
public record ProfessionDef(Profession type, String name, List<String> description, String icon, Material fallback,
                            Set<Material> stations, Map<Integer, List<PerkDef>> perks, int sparkle) {

    public static final int[] MILESTONES = {25, 50, 75, 100};

    public ProfessionDef {
        description = List.copyOf(description);
        stations = Set.copyOf(stations);
        perks = Map.copyOf(perks);
    }

    public String id() {
        return type.id();
    }

    public List<PerkDef> perksAt(int milestone) {
        return perks.getOrDefault(milestone, List.of());
    }

    public Optional<PerkDef> perk(String id) {
        for (List<PerkDef> l : perks.values()) for (PerkDef p : l) if (p.id().equals(id)) return Optional.of(p);
        return Optional.empty();
    }
}
