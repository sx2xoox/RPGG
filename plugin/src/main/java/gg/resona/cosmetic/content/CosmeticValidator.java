package gg.resona.cosmetic.content;

import gg.resona.core.content.ContentIssues;
import gg.resona.cosmetic.model.CosmeticDef;
import gg.resona.cosmetic.model.Source;
import gg.resona.item.model.Rarity;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Cross-content rules of pets, mounts and dyes: the unlock item exists and is a token, every source points at
 * content that really hands out that item, and rare or better cosmetics have two different kinds of source
 * (a player who only crafts, or only fights, can still collect). Lookups return null for "unknown id".
 */
public final class CosmeticValidator {

    public interface Lookup {
        /** Category id of an item ({@code token}, {@code material}, …), null when the item does not exist. */
        @Nullable String itemCategory(String item);

        @Nullable Boolean tableGives(String table, String item);

        @Nullable Boolean shopSells(String shop, String item);

        @Nullable Boolean recipeMakes(String recipe, String item);

        /** Whether the faction hands out the item at {@code rank} (rank reward or its reputation shop). */
        @Nullable Boolean factionGives(String faction, int rank, String item);

        @Nullable Boolean seasonGives(String season, int tier, String item);

        /** Number of tiers of an achievement, null when unknown. */
        @Nullable Integer achievementTiers(String id);
    }

    private CosmeticValidator() {
    }

    public static void validate(Collection<? extends CosmeticDef> defs, Lookup lookup, ContentIssues issues) {
        Map<String, String> items = new HashMap<>();
        for (CosmeticDef d : defs) {
            String where = d.kind().id() + "s/" + d.id();
            String prev = items.putIfAbsent(d.item(), where);
            if (prev != null) issues.error(where, "unlock item '" + d.item() + "' is already used by " + prev);
            String cat = lookup.itemCategory(d.item());
            if (cat == null) issues.error(where, "unknown unlock item '" + d.item() + "'");
            else if (!cat.equals("token")) issues.warn(where, "unlock item '" + d.item() + "' should have category token, not " + cat);
            Set<String> families = new HashSet<>();
            for (Source s : d.sources()) {
                families.add(s.family());
                String problem = check(s, d.item(), lookup);
                if (problem != null) issues.error(where, problem);
            }
            if (d.rarity().ordinal() >= Rarity.RARE.ordinal() && families.size() < 2) {
                issues.warn(where, d.rarity().id() + " cosmetic should have sources of two different kinds");
            }
            if (d.hidden() && d.tokenCost() > 0) issues.error(where, "a hidden cosmetic cannot be exchanged for tokens");
        }
    }

    static @Nullable String check(Source s, String item, Lookup lookup) {
        return switch (s.type()) {
            case DROP -> verdict(lookup.tableGives(s.ref(), item), "loot table '" + s.ref() + "'");
            case SHOP -> verdict(lookup.shopSells(s.ref(), item), "shop '" + s.ref() + "'");
            case CRAFT -> verdict(lookup.recipeMakes(s.ref(), item), "recipe '" + s.ref() + "'");
            case REPUTATION -> verdict(lookup.factionGives(s.ref(), s.number(), item), "faction '" + s.ref() + "' rank " + s.number());
            case SEASON -> verdict(lookup.seasonGives(s.ref(), s.number(), item), "season '" + s.ref() + "' tier " + s.number());
            case ACHIEVEMENT -> {
                Integer tiers = lookup.achievementTiers(s.ref());
                if (tiers == null) yield "unknown achievement '" + s.ref() + "'";
                yield s.number() > tiers ? "achievement '" + s.ref() + "' has only " + tiers + " tiers" : null;
            }
            case TOKENS, EVENT, STARTER -> null;
        };
    }

    private static @Nullable String verdict(@Nullable Boolean gives, String what) {
        if (gives == null) return "unknown " + what;
        return gives ? null : what + " does not hand out the unlock item";
    }
}
