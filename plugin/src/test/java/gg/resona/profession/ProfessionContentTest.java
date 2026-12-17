package gg.resona.profession;

import gg.resona.core.content.ContentIssues;
import gg.resona.item.model.ItemCategory;
import gg.resona.item.model.ItemDef;
import gg.resona.profession.model.BuffDef;
import gg.resona.profession.model.BuffKind;
import gg.resona.profession.model.FishTableDef;
import gg.resona.profession.model.GatheringDef;
import gg.resona.profession.model.Ingredient;
import gg.resona.profession.model.NodeDef;
import gg.resona.profession.model.Profession;
import gg.resona.profession.model.ProfessionDef;
import gg.resona.profession.model.RecipeDef;
import gg.resona.profession.model.Yield;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProfessionContentTest {

    static final List<String> FIELD_ZONES = List.of("whispering_fields", "rustwood", "glass_dunes", "hushed_tundra", "ashen_mire",
            "hollow_deep", "fallen_belfry");

    private final BundledProfessionContent c = BundledProfessionContent.get();

    @Test
    void bundledContentHasNoIssues() {
        List<ContentIssues.Issue> all = c.issues.all();
        assertTrue(all.isEmpty(), () -> all.stream().map(Object::toString).collect(Collectors.joining("\n")));
        List<ContentIssues.Issue> items = c.itemIssues.all();
        assertTrue(items.isEmpty(), () -> items.stream().map(Object::toString).collect(Collectors.joining("\n")));
    }

    @Test
    void everyProfessionHasTwoPerksPerMilestone() {
        assertEquals(8, c.professions.size());
        for (Profession p : Profession.VALUES) {
            ProfessionDef d = c.professions.get(p.id());
            assertNotNull(d, p.id());
            for (int m : ProfessionDef.MILESTONES) assertEquals(2, d.perksAt(m).size(), p.id() + " " + m);
            assertEquals(p.crafting(), !d.stations().isEmpty(), p.id());
        }
    }

    @Test
    void everyFieldZoneHasNodesOfEachGatheringProfessionAndAFishingTable() {
        for (String zone : FIELD_ZONES) {
            Set<Profession> seen = new HashSet<>();
            boolean fish = false;
            for (GatheringDef g : c.gathering.values()) {
                if (!g.zone().equals(zone)) continue;
                if (g instanceof NodeDef n) seen.add(n.profession());
                if (g instanceof FishTableDef) fish = true;
            }
            assertEquals(Set.of(Profession.MINING, Profession.WOODCUTTING, Profession.HERBALISM), seen, zone);
            assertTrue(fish, zone + " fishing");
        }
        assertTrue(c.gathering.values().stream().anyMatch(g -> g instanceof FishTableDef && g.zone().equals("lumen_harbor")),
                "the hub harbour has a fishing table");
    }

    @Test
    void eightTiersPerGatheringProfession() {
        Map<Profession, Set<Integer>> tiers = new EnumMap<>(Profession.class);
        for (GatheringDef g : c.gathering.values()) {
            if (g instanceof NodeDef n) tiers.computeIfAbsent(n.profession(), k -> new HashSet<>()).add(n.tier());
            if (g instanceof FishTableDef f) tiers.computeIfAbsent(Profession.FISHING, k -> new HashSet<>()).add(f.tier());
        }
        Set<Integer> all = Set.of(1, 2, 3, 4, 5, 6, 7, 8);
        assertEquals(all, tiers.get(Profession.MINING));
        assertEquals(all, tiers.get(Profession.WOODCUTTING));
        assertEquals(all, tiers.get(Profession.HERBALISM));
        assertEquals(Set.of(1, 2, 3, 4, 5, 6, 7), tiers.get(Profession.FISHING));
    }

    @Test
    void nodesGetHarderAndPayMoreWithTier() {
        for (Profession p : List.of(Profession.MINING, Profession.WOODCUTTING, Profession.HERBALISM)) {
            List<NodeDef> nodes = c.gathering.values().stream().filter(g -> g instanceof NodeDef n && n.profession() == p)
                    .map(g -> (NodeDef) g).sorted(java.util.Comparator.comparingInt(NodeDef::tier)).toList();
            for (int i = 1; i < nodes.size(); i++) {
                NodeDef a = nodes.get(i - 1), b = nodes.get(i);
                assertTrue(b.level() > a.level(), b.id());
                assertTrue(b.xp() > a.xp(), b.id());
                assertTrue(b.respawnSeconds() >= a.respawnSeconds(), b.id());
            }
            for (NodeDef n : nodes) {
                assertTrue(n.yields().stream().anyMatch(y -> !y.rare() && y.chance() >= 1), n.id());
                for (Yield y : n.yields()) for (String item : y.items()) assertNotNull(c.items.get(item), n.id() + " " + item);
            }
        }
    }

    @Test
    void enoughRecipesForEveryCraftingProfession() {
        assertTrue(c.recipes.size() >= 60, "recipes " + c.recipes.size());
        Map<Profession, Long> per = c.recipes.values().stream().collect(Collectors.groupingBy(RecipeDef::profession, Collectors.counting()));
        for (Profession p : Profession.VALUES) {
            if (p.crafting()) assertTrue(per.getOrDefault(p, 0L) >= 15, p.id() + " " + per.get(p));
        }
        // every crafting profession can start at level 1
        for (Profession p : Profession.VALUES) {
            if (!p.crafting()) continue;
            assertTrue(c.recipes.values().stream().anyMatch(r -> r.profession() == p && r.level() == 1), p.id());
        }
    }

    @Test
    void recipeIngredientsAreObtainable() {
        // every ingredient is gathered, fished, crafted, or a drop already in the item content
        Set<String> produced = new HashSet<>();
        for (GatheringDef g : c.gathering.values()) {
            if (g instanceof NodeDef n) n.yields().forEach(y -> produced.addAll(y.items()));
            if (g instanceof FishTableDef f) {
                f.fish().forEach(e -> produced.add(e.item()));
                f.junk().forEach(e -> produced.add(e.item()));
            }
        }
        for (RecipeDef r : c.recipes.values()) if (r.output().item() != null) produced.add(r.output().item());
        for (RecipeDef r : c.recipes.values()) {
            for (Ingredient i : r.ingredients()) {
                ItemDef d = c.items.get(i.item());
                assertNotNull(d, r.id() + " " + i.item());
                boolean profItem = d.tags().contains("ore") || d.tags().contains("ingot") || d.tags().contains("herb")
                        || d.tags().contains("wood") || d.tags().contains("fish") || d.tags().contains("rough_gem");
                if (profItem) assertTrue(produced.contains(i.item()), r.id() + " uses " + i.item() + " which nothing produces");
            }
        }
    }

    @Test
    void ingredientTiersNeverExceedTheRecipeLevel() {
        Map<String, Integer> gatherLevel = new java.util.HashMap<>();
        for (GatheringDef g : c.gathering.values()) {
            if (g instanceof NodeDef n) for (Yield y : n.yields()) if (!y.rare()) for (String i : y.items()) gatherLevel.merge(i, n.level(), Math::min);
        }
        for (RecipeDef r : c.recipes.values()) {
            for (Ingredient i : r.ingredients()) {
                Integer l = gatherLevel.get(i.item());
                if (l != null) assertTrue(l <= r.level() + 2, r.id() + " needs " + i.item() + " (gathered at " + l + ")");
            }
        }
    }

    @Test
    void buffItemsMatchTheirBuffs() {
        assertFalse(c.buffs.isEmpty());
        for (BuffDef b : c.buffs.values()) {
            ItemDef d = c.items.get(b.id());
            assertNotNull(d, b.id());
            assertEquals(ItemCategory.MATERIAL, d.category(), b.id());
            assertTrue(d.tags().contains(b.kind() == BuffKind.FOOD ? "food" : "elixir"), b.id());
            assertTrue(c.recipes.values().stream().anyMatch(r -> b.id().equals(r.output().item())), b.id() + " is craftable");
            // the tooltip line states the same numbers as the buff
            String desc = String.join(" ", d.description());
            assertTrue(desc.contains("30분"), b.id());
            for (var e : b.stats().entrySet()) {
                double v = e.getValue();
                String shown = e.getKey().format() == gg.resona.stat.Stat.Format.PERCENT
                        ? (trim(v * 100) + "%") : trim(v);
                assertTrue(desc.contains("+" + shown), b.id() + " description lacks +" + shown);
            }
        }
        long food = c.buffs.values().stream().filter(b -> b.kind() == BuffKind.FOOD).count();
        long elixir = c.buffs.values().stream().filter(b -> b.kind() == BuffKind.ELIXIR).count();
        assertTrue(food >= 16 && elixir >= 16, food + " / " + elixir);
    }

    private static String trim(double v) {
        return new java.math.BigDecimal(v).round(new java.math.MathContext(6)).stripTrailingZeros().toPlainString();
    }

    @Test
    void newItemNamesAvoidSlopWords() {
        List<String> banned = List.of("찬란", "신비", "영원", "불멸", "궁극", "태초", "전설적", "경이", "무한", "정수", "에센스", "에테르",
                "크리스탈", "소울", "다크", "섀도우", "에너지", "파워", "오라");
        for (ItemDef d : c.items.values()) {
            if (!d.tags().contains("material") && !d.tags().contains("food") && !d.tags().contains("elixir") && !d.tags().contains("tool")) continue;
            for (String w : banned) assertFalse(d.name().contains(w), d.id() + " " + d.name());
        }
    }
}
