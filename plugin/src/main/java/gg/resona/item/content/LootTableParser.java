package gg.resona.item.content;

import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentParser;
import gg.resona.core.economy.Currency;
import gg.resona.item.loot.LootCondition;
import gg.resona.item.loot.LootEntry;
import gg.resona.item.loot.LootPool;
import gg.resona.item.loot.LootTable;
import gg.resona.item.model.EquipSlot;
import gg.resona.item.model.ItemCategory;
import gg.resona.item.model.Rarity;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Parses {@code content/loot_tables/*.yml}. */
public final class LootTableParser implements ContentParser<LootTable> {

    private static final Set<String> CLASSES = Set.of("vanguard", "seeker", "arcanist", "cantor", "lasher", "dancer");

    @Override
    public LootTable parse(String id, ConfigurationSection s, ContentContext ctx) {
        List<LootPool> pools = new ArrayList<>();
        List<ConfigurationSection> ps = ctx.sectionList(s, "pools");
        if (ps.isEmpty()) ctx.error(s, "pools", "a loot table needs at least one pool");
        for (ConfigurationSection p : ps) {
            int[] rolls = Parse.range(ctx, p, "rolls", 1, 1, 0, 20);
            double chance = ctx.number(p, "chance", 1.0);
            if (chance <= 0 || chance > 1) ctx.error(p, "chance", "chance must be in (0, 1]");
            List<LootEntry> entries = new ArrayList<>();
            for (ConfigurationSection e : ctx.sectionList(p, "entries")) {
                LootEntry entry = entry(e, ctx);
                if (entry != null) entries.add(entry);
            }
            if (entries.isEmpty()) ctx.error(p, "entries", "a pool needs at least one entry");
            pools.add(new LootPool(rolls[0], rolls[1], Math.clamp(chance, 0, 1), condition(p, ctx), List.copyOf(entries)));
        }
        return new LootTable(id, List.copyOf(pools));
    }

    private LootEntry entry(ConfigurationSection e, ContentContext ctx) {
        String type = Parse.lower(ctx.requireString(e, "type"));
        double weight = ctx.number(e, "weight", 1);
        if (weight < 0) ctx.error(e, "weight", "negative weight");
        LootCondition cond = condition(e, ctx);
        switch (type) {
            case "item" -> {
                String item = ctx.requireString(e, "id");
                int[] amount = Parse.range(ctx, e, "amount", 1, 1, 1, 99);
                Rarity rarity = ctx.enumValue(e, "rarity", Rarity.class, null);
                return new LootEntry.ItemEntry(item, amount[0], amount[1], rarity, weight, cond);
            }
            case "gear" -> {
                int offset = ctx.integer(e, "level_offset", 0);
                double bias = ctx.number(e, "rarity_bias", 0);
                if (bias < 0 || bias > 5) ctx.error(e, "rarity_bias", "must be 0..5");
                Rarity min = ctx.enumValue(e, "min_rarity", Rarity.class, null);
                double classBias = ctx.number(e, "class_bias", 0.5);
                if (classBias < 0 || classBias > 1) ctx.error(e, "class_bias", "must be 0..1");
                ItemCategory cat = ctx.enumValue(e, "category", ItemCategory.class, null);
                if (cat != null && !cat.isGear()) ctx.error(e, "category", "gear entries need a gear category");
                EquipSlot slot = ctx.enumValue(e, "slot", EquipSlot.class, null);
                return new LootEntry.GearEntry(offset, bias, min, Math.clamp(classBias, 0, 1), cat, slot, weight, cond);
            }
            case "currency", "gold" -> {
                Currency currency = Currency.GOLD;
                if ("currency".equals(type)) {
                    String raw = ctx.requireString(e, "currency");
                    try {
                        currency = Currency.parse(raw);
                    } catch (IllegalArgumentException ex) {
                        ctx.error(e, "currency", "unknown currency '" + raw + "'");
                    }
                }
                long min = ctx.integer(e, "min", 1), max = ctx.integer(e, "max", (int) min);
                if (min < 0 || max < min) ctx.error(e, "min", "invalid amount range");
                double scale = ctx.number(e, "level_scale", 0);
                if (scale < 0) ctx.error(e, "level_scale", "negative scale");
                return new LootEntry.CurrencyEntry(currency, Math.max(0, min), Math.max(min, max), scale, weight, cond);
            }
            case "table" -> {
                return new LootEntry.TableEntry(ctx.requireString(e, "id"), weight, cond);
            }
            case "nothing" -> {
                return new LootEntry.NothingEntry(weight, cond);
            }
            default -> {
                ctx.error(e, "type", "unknown entry type '" + type + "' (item, gear, currency, gold, table, nothing)");
                return null;
            }
        }
    }

    private LootCondition condition(ConfigurationSection s, ContentContext ctx) {
        int min = ctx.integer(s, "min_level", 0);
        int max = ctx.integer(s, "max_level", Integer.MAX_VALUE);
        if (max < min) ctx.error(s, "max_level", "max_level < min_level");
        Set<String> classes = new LinkedHashSet<>();
        for (String c : ctx.strings(s, "class")) {
            String cl = Parse.lower(c);
            if (!CLASSES.contains(cl)) ctx.error(s, "class", "unknown class '" + c + "'");
            else classes.add(cl);
        }
        if (min == 0 && max == Integer.MAX_VALUE && classes.isEmpty()) return LootCondition.NONE;
        return new LootCondition(min, max, Set.copyOf(classes));
    }
}
