package gg.resona.profession.content;

import gg.resona.core.content.ContentIssues;
import gg.resona.profession.craft.GearResolver;
import gg.resona.profession.model.BuffDef;
import gg.resona.profession.model.FishEntry;
import gg.resona.profession.model.FishTableDef;
import gg.resona.profession.model.GatheringDef;
import gg.resona.profession.model.Ingredient;
import gg.resona.profession.model.NodeDef;
import gg.resona.profession.model.PerkDef;
import gg.resona.profession.model.Profession;
import gg.resona.profession.model.ProfessionDef;
import gg.resona.profession.model.RecipeDef;
import gg.resona.profession.model.RecipeOutput;
import gg.resona.profession.model.Yield;
import org.bukkit.Material;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Cross-reference checks of the profession content against items, loot tables and zones. */
public final class ProfessionValidator {

    /** What the validator needs to know about an item definition. */
    public record ItemInfo(boolean gear, boolean consumable) {
    }

    public interface Lookup {
        /** Null for an unknown item id. */
        ItemInfo item(String id);

        boolean lootTable(String id);

        /** Canonical zone id for an id or alias, null when unknown. */
        String zone(String idOrAlias);
    }

    private ProfessionValidator() {
    }

    public static void validate(Map<String, ProfessionDef> professions, Map<String, GatheringDef> gathering,
                                Map<String, RecipeDef> recipes, Map<String, BuffDef> buffs, Lookup l, ContentIssues issues) {
        Set<String> perkIds = new HashSet<>();
        Map<Material, String> stationOwner = new HashMap<>();
        for (Profession p : Profession.VALUES) {
            ProfessionDef d = professions.get(p.id());
            if (d == null) {
                issues.error("professions:" + p.id(), "profession is not defined");
                continue;
            }
            for (Material m : d.stations()) {
                String prev = stationOwner.putIfAbsent(m, d.id());
                if (prev != null) issues.error("professions:" + d.id() + ".stations", m.getKey().getKey() + " is already a station of " + prev);
            }
            for (List<PerkDef> list : d.perks().values()) {
                for (PerkDef perk : list) {
                    if (!perkIds.add(perk.id())) issues.error("professions:" + p.id() + ".perks", "duplicate perk id '" + perk.id() + "'");
                }
            }
        }

        Map<String, Double> density = new HashMap<>();
        Set<String> fishZones = new HashSet<>();
        for (GatheringDef g : gathering.values()) {
            String w = "gathering_nodes:" + g.id();
            if (l.zone(g.zone()) == null) issues.error(w + ".zone", "unknown zone '" + g.zone() + "'");
            switch (g) {
                case NodeDef n -> {
                    for (Material b : n.blocks()) {
                        String key = l.zone(n.zone()) + "|" + b.name();
                        double sum = density.merge(key, n.density(), Double::sum);
                        if (sum > 1.0 + 1e-9) {
                            issues.error(w + ".density", "node densities on " + b.name().toLowerCase() + " in zone " + n.zone() + " add up to more than 1");
                        }
                    }
                    for (Yield y : n.yields()) for (String item : y.items()) stackable(w + ".yields", item, l, issues);
                }
                case FishTableDef f -> {
                    String zone = l.zone(f.zone());
                    if (zone != null && !fishZones.add(zone)) issues.error(w + ".zone", "zone " + zone + " already has a fishing table");
                    for (FishEntry e : f.fish()) stackable(w + ".fish", e.item(), l, issues);
                    for (FishEntry e : f.junk()) stackable(w + ".junk", e.item(), l, issues);
                    for (FishEntry e : f.treasure()) {
                        if (e.table() != null) {
                            if (!l.lootTable(e.table())) issues.error(w + ".treasure", "unknown loot table '" + e.table() + "'");
                        } else if (l.item(e.item()) == null) {
                            issues.error(w + ".treasure", "unknown item '" + e.item() + "'");
                        } else if (l.item(e.item()).gear()) {
                            issues.error(w + ".treasure", "gear '" + e.item() + "' needs a loot table entry (it is generated)");
                        }
                    }
                }
            }
        }

        for (RecipeDef r : recipes.values()) {
            String w = "recipes:" + r.id();
            Set<String> seen = new HashSet<>();
            for (Ingredient i : r.ingredients()) {
                if (!seen.add(i.item())) issues.error(w + ".ingredients", "duplicate ingredient '" + i.item() + "'");
                stackable(w + ".ingredients", i.item(), l, issues);
            }
            RecipeOutput o = r.output();
            if (o.classGear()) {
                for (String cls : GearResolver.classIds()) {
                    String id = GearResolver.defId(cls, o.gear(), o.band());
                    ItemInfo info = id == null ? null : l.item(id);
                    if (info == null) issues.error(w + ".output", "no " + o.gear().id() + " of band '" + o.band() + "' for class " + cls + " (" + id + ")");
                    else if (!info.gear()) issues.error(w + ".output", id + " is not gear");
                }
            } else {
                ItemInfo info = l.item(o.item());
                if (info == null) issues.error(w + ".output", "unknown item '" + o.item() + "'");
                else if (info.gear() && o.amount() != 1) issues.error(w + ".output", "gear is crafted one at a time");
                else if (!info.gear() && (o.levelMin() > 0)) issues.warn(w + ".output", "item_level is ignored for stackable outputs");
                if (o.item() != null && r.ingredients().stream().anyMatch(i -> i.item().equals(o.item()))) {
                    issues.error(w + ".output", "a recipe cannot use its own output");
                }
            }
        }

        for (BuffDef b : buffs.values()) {
            String w = "buffs:" + b.id();
            ItemInfo info = l.item(b.id());
            if (info == null) issues.error(w, "unknown item '" + b.id() + "' (the buff id is the item id)");
            else if (info.gear()) issues.error(w, "gear cannot grant a timed buff");
            else if (info.consumable()) issues.error(w, "consumable items restore health/mana on use; use category material for buff items");
        }
    }

    private static void stackable(String where, String item, Lookup l, ContentIssues issues) {
        ItemInfo info = l.item(item);
        if (info == null) issues.error(where, "unknown item '" + item + "'");
        else if (info.gear()) issues.error(where, "'" + item + "' is gear; only stackable items can be gathered or used as ingredients");
    }
}
