package gg.resona.item.loot;

import gg.resona.item.model.ItemDef;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/** Evaluates loot tables. Pure; unit-tested. Nested tables are followed up to {@link #MAX_DEPTH}. */
public final class LootRoller {

    public static final int MAX_DEPTH = 8;

    private final Function<String, LootTable> tables;

    public LootRoller(Function<String, LootTable> tables) {
        this.tables = tables;
    }

    public List<LootOutcome> roll(String tableId, LootContext ctx) {
        List<LootOutcome> out = new ArrayList<>();
        roll(tableId, ctx, out, 0);
        return out;
    }

    private void roll(String tableId, LootContext ctx, List<LootOutcome> out, int depth) {
        if (depth >= MAX_DEPTH) return;
        LootTable table = tables.apply(tableId);
        if (table == null) return;
        for (LootPool pool : table.pools()) {
            if (!pool.condition().test(ctx)) continue;
            if (pool.chance() < 1 && ctx.rng().nextDouble() >= pool.chance()) continue;
            int rolls = pool.rollsMin() >= pool.rollsMax() ? pool.rollsMin()
                    : pool.rollsMin() + ctx.rng().nextInt(pool.rollsMax() - pool.rollsMin() + 1);
            for (int i = 0; i < rolls; i++) {
                LootEntry e = pick(pool.entries(), ctx);
                if (e != null) apply(e, ctx, out, depth);
            }
        }
    }

    private LootEntry pick(List<LootEntry> entries, LootContext ctx) {
        double total = 0;
        for (LootEntry e : entries) if (e.condition().test(ctx)) total += Math.max(0, e.weight());
        if (total <= 0) return null;
        double r = ctx.rng().nextDouble() * total;
        LootEntry last = null;
        for (LootEntry e : entries) {
            if (!e.condition().test(ctx) || e.weight() <= 0) continue;
            last = e;
            r -= e.weight();
            if (r < 0) return e;
        }
        return last;
    }

    private void apply(LootEntry e, LootContext ctx, List<LootOutcome> out, int depth) {
        switch (e) {
            case LootEntry.ItemEntry it -> {
                int amount = it.amountMin() >= it.amountMax() ? it.amountMin()
                        : it.amountMin() + ctx.rng().nextInt(it.amountMax() - it.amountMin() + 1);
                if (amount > 0) out.add(new LootOutcome.ItemOutcome(it.itemId(), amount, itemLevel(ctx.level(), 0), it.rarity()));
            }
            case LootEntry.GearEntry g -> {
                String cls = ctx.classId() != null && g.classBias() > 0 && ctx.rng().nextDouble() < g.classBias()
                        ? ctx.classId() : null;
                out.add(new LootOutcome.GearOutcome(itemLevel(ctx.level(), g.levelOffset()), g.rarityBias(),
                        g.minRarity(), cls, g.category(), g.slot()));
            }
            case LootEntry.CurrencyEntry c -> {
                long base = c.min() >= c.max() ? c.min() : c.min() + ctx.rng().nextLong(c.max() - c.min() + 1);
                long amount = Math.round(base * (1 + Math.max(0, c.levelScale()) * Math.max(0, ctx.level())));
                if (amount > 0) out.add(new LootOutcome.CurrencyOutcome(c.currency(), amount));
            }
            case LootEntry.TableEntry t -> roll(t.tableId(), ctx, out, depth + 1);
            case LootEntry.NothingEntry n -> {
            }
        }
    }

    static int itemLevel(int level, int offset) {
        return Math.clamp(level + offset, 1, ItemDef.MAX_ITEM_LEVEL);
    }
}
