package gg.resona.cosmetic;

import gg.resona.core.content.ContentIssues;
import gg.resona.cosmetic.content.CosmeticValidator;
import gg.resona.cosmetic.model.DyeDef;
import gg.resona.cosmetic.model.PetDef;
import gg.resona.cosmetic.model.Source;
import gg.resona.item.model.Rarity;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CosmeticValidatorTest {

    /** Knows one table, shop, recipe, faction, season and achievement; each hands out only "pet_a". */
    private static final CosmeticValidator.Lookup LOOKUP = new CosmeticValidator.Lookup() {
        @Override
        public String itemCategory(String item) {
            return item.startsWith("pet_") || item.startsWith("dye_") ? "token" : item.equals("sword") ? "weapon" : null;
        }

        @Override
        public Boolean tableGives(String table, String item) {
            return table.equals("t") ? item.equals("pet_a") : null;
        }

        @Override
        public Boolean shopSells(String shop, String item) {
            return shop.equals("s") ? item.equals("pet_a") : null;
        }

        @Override
        public Boolean recipeMakes(String recipe, String item) {
            return recipe.equals("r") ? item.equals("pet_a") : null;
        }

        @Override
        public Boolean factionGives(String faction, int rank, String item) {
            return faction.equals("f") ? rank == 3 && item.equals("pet_a") : null;
        }

        @Override
        public Boolean seasonGives(String season, int tier, String item) {
            return season.equals("z") ? tier == 10 && item.equals("pet_a") : null;
        }

        @Override
        public Integer achievementTiers(String id) {
            return id.equals("a") ? 3 : null;
        }
    };

    private static PetDef pet(String id, String item, Rarity rarity, boolean hidden, Source... sources) {
        return new PetDef(id, id, List.of(), rarity, "any", item, List.of(sources), hidden, 0, "pet/" + id, List.of("pet/" + id),
                6, PetDef.Movement.WALK, 1, 0, 1, -0.5, 0.45, "");
    }

    private static Source src(Source.Type t, String ref, int n) {
        return new Source(t, ref, n, null);
    }

    @Test
    void acceptsResolvedSources() {
        ContentIssues issues = new ContentIssues();
        CosmeticValidator.validate(List.of(pet("a", "pet_a", Rarity.RARE, false,
                src(Source.Type.DROP, "t", 0), src(Source.Type.SHOP, "s", 0), src(Source.Type.CRAFT, "r", 0),
                src(Source.Type.REPUTATION, "f", 3), src(Source.Type.SEASON, "z", 10), src(Source.Type.ACHIEVEMENT, "a", 3),
                src(Source.Type.TOKENS, null, 20))), LOOKUP, issues);
        assertEquals(List.of(), issues.all().stream().map(Object::toString).toList());
    }

    @Test
    void reportsEverythingThatDoesNotHandItOut() {
        ContentIssues issues = new ContentIssues();
        CosmeticValidator.validate(List.of(
                pet("b", "pet_b", Rarity.COMMON, false, src(Source.Type.DROP, "t", 0), src(Source.Type.DROP, "nope", 0),
                        src(Source.Type.REPUTATION, "f", 4), src(Source.Type.ACHIEVEMENT, "a", 4), src(Source.Type.ACHIEVEMENT, "zz", 1)),
                pet("c", "pet_b", Rarity.COMMON, false, src(Source.Type.STARTER, null, 0)),
                pet("d", "sword", Rarity.COMMON, false, src(Source.Type.STARTER, null, 0)),
                pet("e", "missing", Rarity.COMMON, true, src(Source.Type.TOKENS, null, 10))), LOOKUP, issues);
        List<String> m = issues.all().stream().map(Object::toString).toList();
        assertTrue(m.stream().anyMatch(s -> s.contains("loot table 't' does not hand out")), m.toString());
        assertTrue(m.stream().anyMatch(s -> s.contains("unknown loot table 'nope'")), m.toString());
        assertTrue(m.stream().anyMatch(s -> s.contains("faction 'f' rank 4 does not hand out")), m.toString());
        assertTrue(m.stream().anyMatch(s -> s.contains("has only 3 tiers")), m.toString());
        assertTrue(m.stream().anyMatch(s -> s.contains("unknown achievement 'zz'")), m.toString());
        assertTrue(m.stream().anyMatch(s -> s.contains("already used by pets/b")), m.toString());
        assertTrue(m.stream().anyMatch(s -> s.startsWith("[WARN") && s.contains("should have category token")), m.toString());
        assertTrue(m.stream().anyMatch(s -> s.contains("unknown unlock item 'missing'")), m.toString());
        assertTrue(m.stream().anyMatch(s -> s.contains("hidden cosmetic cannot be exchanged")), m.toString());
    }

    @Test
    void rareCosmeticsWantTwoKindsOfSource() {
        ContentIssues issues = new ContentIssues();
        DyeDef d = new DyeDef("x", "x", List.of(), Rarity.EPIC, "any", "dye_x", List.of(src(Source.Type.TOKENS, null, 10)),
                false, 0, DyeDef.Family.RED, 0xff0000, "hp", 2);
        CosmeticValidator.validate(List.of(d), LOOKUP, issues);
        assertEquals(1, issues.all().size());
        assertTrue(issues.all().getFirst().message().contains("two different kinds"));
        assertEquals(0, issues.errorCount());
    }
}
