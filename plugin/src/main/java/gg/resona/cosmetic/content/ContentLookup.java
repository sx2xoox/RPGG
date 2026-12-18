package gg.resona.cosmetic.content;

import gg.resona.economy.shop.ShopCategory;
import gg.resona.economy.shop.ShopDef;
import gg.resona.economy.shop.ShopEntry;
import gg.resona.item.loot.LootEntry;
import gg.resona.item.loot.LootPool;
import gg.resona.item.loot.LootTable;
import gg.resona.item.model.ItemDef;
import gg.resona.profession.model.RecipeDef;
import gg.resona.progression.achievement.AchievementDef;
import gg.resona.progression.reputation.FactionDef;
import gg.resona.progression.season.SeasonDef;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * {@link CosmeticValidator.Lookup} over loaded content registries. A registry that is not loaded (its module is
 * disabled) answers "yes" so a missing module never fails cosmetic content; an unknown id inside a loaded registry
 * is an error.
 */
public final class ContentLookup implements CosmeticValidator.Lookup {

    private final @Nullable Function<String, ItemDef> items;
    private final Function<String, Map<String, ?>> registries;

    /**
     * @param items      item definition by id (null when the item module is off)
     * @param registries content directory to its id map, or null when not loaded
     */
    public ContentLookup(@Nullable Function<String, ItemDef> items, Function<String, Map<String, ?>> registries) {
        this.items = items;
        this.registries = registries;
    }

    @SuppressWarnings("unchecked")
    private <T> @Nullable Map<String, T> reg(String dir) {
        return (Map<String, T>) registries.apply(dir);
    }

    @Override
    public String itemCategory(String item) {
        if (items == null) return "token";
        ItemDef d = items.apply(item);
        return d == null ? null : d.category().name().toLowerCase(Locale.ROOT);
    }

    @Override
    public Boolean tableGives(String table, String item) {
        Map<String, LootTable> t = reg("loot_tables");
        if (t == null) return true;
        if (!t.containsKey(table)) return null;
        return gives(t, table, item, new HashSet<>());
    }

    private boolean gives(Map<String, LootTable> t, String table, String item, Set<String> seen) {
        LootTable lt = t.get(table);
        if (lt == null || !seen.add(table)) return false;
        for (LootPool p : lt.pools()) {
            for (LootEntry e : p.entries()) {
                if (e instanceof LootEntry.ItemEntry ie && ie.itemId().equals(item)) return true;
                if (e instanceof LootEntry.TableEntry te && gives(t, te.tableId(), item, seen)) return true;
            }
        }
        return false;
    }

    @Override
    public Boolean shopSells(String shop, String item) {
        Map<String, ShopDef> s = reg("shops");
        if (s == null) return true;
        ShopDef d = s.get(shop);
        if (d == null) return null;
        for (ShopCategory c : d.categories()) for (ShopEntry e : c.entries()) if (item.equals(e.itemId())) return true;
        return false;
    }

    @Override
    public Boolean recipeMakes(String recipe, String item) {
        Map<String, RecipeDef> r = reg("recipes");
        if (r == null) return true;
        RecipeDef d = r.get(recipe);
        if (d == null) return null;
        return d.output() != null && item.equals(d.output().item());
    }

    @Override
    public Boolean factionGives(String faction, int rank, String item) {
        Map<String, FactionDef> f = reg("factions");
        if (f == null) return true;
        FactionDef d = f.get(faction);
        if (d == null) return null;
        for (FactionDef.ItemReward r : d.rankRewards().getOrDefault(rank, List.of())) if (item.equals(r.item())) return true;
        if (d.shop() != null && !d.shop().isEmpty()) {
            Boolean sold = shopSells(d.shop(), item);
            if (Boolean.TRUE.equals(sold)) return true;
        }
        return false;
    }

    @Override
    public Boolean seasonGives(String season, int tier, String item) {
        Map<String, SeasonDef> s = reg("seasons");
        if (s == null) return true;
        SeasonDef d = s.get(season);
        if (d == null) return null;
        for (SeasonDef.Reward r : d.rewards()) {
            if (r.tier() == tier && r.kind() == SeasonDef.RewardKind.ITEM && item.equals(r.id())) return true;
        }
        return false;
    }

    @Override
    public Integer achievementTiers(String id) {
        Map<String, AchievementDef> a = reg("achievements");
        if (a == null) return 99;
        AchievementDef d = a.get(id);
        return d == null ? null : d.tiers().size();
    }
}
