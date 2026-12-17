package gg.resona.economy.shop;

import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentManager;
import gg.resona.core.content.ContentParser;
import gg.resona.core.economy.Currency;
import gg.resona.item.model.Rarity;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Parses {@code content/shops/*.yml} (format: docs/modules/economy.md §3). Item references are checked later by
 * {@link ShopValidator} once every content type is loaded.
 */
public final class ShopParser implements ContentParser<ShopDef> {

    /** Products per page of the shop grid (rows 0–3, columns 1–7). */
    public static final int PAGE_SIZE = 28;
    private static final int MAX_ENTRIES = PAGE_SIZE * 8;

    @Override
    public ShopDef parse(String id, ConfigurationSection s, ContentContext ctx) {
        String name = ctx.requireString(s, "name");
        String greeting = ctx.string(s, "greeting", "");
        boolean buys = ctx.bool(s, "buys", true);
        double sellRate = ctx.number(s, "sell_rate", 1.0);
        if (sellRate < 0 || sellRate > 5) {
            ctx.error(s, "sell_rate", "must be within 0..5");
            sellRate = Math.clamp(sellRate, 0, 5);
        }
        ConfigurationSection cats = ctx.section(s, "categories");
        List<ShopCategory> categories = new ArrayList<>();
        Set<String> entryIds = new HashSet<>();
        if (cats == null) {
            ctx.error(s, "categories", "at least one category is required");
        } else {
            for (String cid : cats.getKeys(false)) {
                ConfigurationSection c = cats.getConfigurationSection(cid);
                if (c == null) {
                    ctx.error(cats, cid, "category must be a section");
                    continue;
                }
                if (!ContentManager.ID_PATTERN.matcher(cid).matches()) ctx.error(cats, cid, "invalid category id");
                categories.add(category(cid, c, ctx, entryIds));
            }
            if (categories.isEmpty()) ctx.error(s, "categories", "at least one category is required");
            if (categories.size() > ShopDef.MAX_CATEGORIES) {
                ctx.error(s, "categories", "at most " + ShopDef.MAX_CATEGORIES + " categories (tab seats 46, 47, 51)");
                categories = new ArrayList<>(categories.subList(0, ShopDef.MAX_CATEGORIES));
            }
        }
        return new ShopDef(id, name, greeting, buys, sellRate, List.copyOf(categories));
    }

    private ShopCategory category(String cid, ConfigurationSection c, ContentContext ctx, Set<String> entryIds) {
        String name = ctx.requireString(c, "name");
        String icon = ctx.string(c, "icon", "");
        List<ShopEntry> entries = new ArrayList<>();
        ConfigurationSection es = ctx.section(c, "entries");
        if (es == null) {
            ctx.error(c, "entries", "entries required");
        } else {
            for (String eid : es.getKeys(false)) {
                ConfigurationSection e = es.getConfigurationSection(eid);
                if (e == null) {
                    ctx.error(es, eid, "entry must be a section");
                    continue;
                }
                if (!ContentManager.ID_PATTERN.matcher(eid).matches()) {
                    ctx.error(es, eid, "invalid entry id");
                    continue;
                }
                if (!entryIds.add(eid)) {
                    ctx.error(es, eid, "duplicate entry id in this shop (purchase limits are keyed by it)");
                    continue;
                }
                ShopEntry entry = entry(eid, e, ctx);
                if (entry != null) entries.add(entry);
            }
        }
        if (entries.isEmpty()) ctx.error(c, "entries", "category has no valid entries");
        if (entries.size() > MAX_ENTRIES) ctx.warn(c, "entries", entries.size() + " entries spread over many pages");
        return new ShopCategory(cid, name, icon, List.copyOf(entries));
    }

    private ShopEntry entry(String eid, ConfigurationSection e, ContentContext ctx) {
        String item = ctx.requireString(e, "item");
        if (item.isEmpty()) return null;
        boolean gear = false;
        int level = ShopEntry.PLAYER_LEVEL;
        Rarity rarity = Rarity.COMMON;
        ConfigurationSection g = ctx.section(e, "gear");
        if (g != null) {
            gear = true;
            Object lv = g.get("level", "player");
            if (lv instanceof Number n) {
                level = n.intValue();
                if (level < 1 || level > 150) {
                    ctx.error(g, "level", "item level must be within 1..150 or 'player'");
                    level = Math.clamp(level, 1, 150);
                }
            } else if (!"player".equalsIgnoreCase(String.valueOf(lv))) {
                ctx.error(g, "level", "expected an item level or 'player'");
            }
            String r = g.getString("rarity", "common");
            Rarity parsed = Rarity.parseOrNull(r);
            if (parsed == null) ctx.error(g, "rarity", "unknown rarity '" + r + "'");
            else rarity = parsed;
        }
        int amount = ctx.integer(e, "amount", 1);
        if (amount < 1 || amount > 99) {
            ctx.error(e, "amount", "must be within 1..99");
            amount = Math.clamp(amount, 1, 99);
        }
        if (gear && amount != 1) {
            ctx.error(e, "amount", "gear entries sell one instance per purchase");
            amount = 1;
        }
        Price price = price(e, "price", ctx, true);
        Price perLevel = price(e, "price_per_level", ctx, false);
        if (!gear && !perLevel.isFree()) ctx.warn(e, "price_per_level", "ignored for non-gear entries");
        if (price.isFree() && (!gear || perLevel.isFree())) ctx.error(e, "price", "an entry must cost something");
        StockLimit limit = null;
        ConfigurationSection l = ctx.section(e, "limit");
        if (l != null) {
            int n = ctx.requireInt(l, "amount", 1, 100_000);
            StockLimit.Period p = ctx.enumValue(l, "per", StockLimit.Period.class, StockLimit.Period.DAILY);
            limit = new StockLimit(n, p);
        }
        Requirement req = requirement(e, ctx);
        return new ShopEntry(eid, item, gear, amount, level, rarity, price, perLevel, limit, req);
    }

    static Price price(ConfigurationSection e, String key, ContentContext ctx, boolean required) {
        if (!e.contains(key)) {
            if (required) ctx.error(e, key, "price required");
            return Price.FREE;
        }
        Object o = e.get(key);
        if (o instanceof Number n) {
            if (n.longValue() < 0) ctx.error(e, key, "negative price");
            return Price.of(Currency.GOLD, Math.max(0, n.longValue()));
        }
        ConfigurationSection p = e.getConfigurationSection(key);
        if (p == null) {
            ctx.error(e, key, "expected a gold amount or {currency: amount}");
            return Price.FREE;
        }
        Map<Currency, Long> m = new EnumMap<>(Currency.class);
        for (String c : p.getKeys(false)) {
            Currency cur;
            try {
                cur = Currency.parse(c);
            } catch (IllegalArgumentException ex) {
                ctx.error(p, c, "unknown currency (gold, shard, bounty_token, rift_crystal)");
                continue;
            }
            Object v = p.get(c);
            if (!(v instanceof Number n) || n.longValue() < 0) {
                ctx.error(p, c, "amount must be a non-negative integer");
                continue;
            }
            m.put(cur, n.longValue());
        }
        return new Price(m);
    }

    private static Requirement requirement(ConfigurationSection e, ContentContext ctx) {
        ConfigurationSection r = ctx.section(e, "requires");
        if (r == null) return Requirement.NONE;
        int level = ctx.integer(r, "level", 0);
        if (level < 0 || level > 100) {
            ctx.error(r, "level", "must be within 0..100");
            level = Math.clamp(level, 0, 100);
        }
        Set<String> classes = new LinkedHashSet<>();
        for (String c : ctx.strings(r, "class")) classes.add(c.trim().toLowerCase(Locale.ROOT));
        String faction = null;
        int rank = 0;
        ConfigurationSection rep = ctx.section(r, "reputation");
        if (rep != null) {
            faction = ctx.requireString(rep, "faction");
            if (!faction.isEmpty() && !ContentManager.ID_PATTERN.matcher(faction).matches()) {
                ctx.error(rep, "faction", "invalid faction id");
            }
            rank = ctx.requireInt(rep, "rank", 1, 8);
            if (faction.isEmpty()) faction = null;
        }
        return new Requirement(level, Set.copyOf(classes), faction, rank);
    }
}
