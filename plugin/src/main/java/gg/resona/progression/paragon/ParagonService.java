package gg.resona.progression.paragon;

import gg.resona.core.economy.Currency;
import gg.resona.profile.DataKey;
import gg.resona.profile.PlayerSession;
import gg.resona.progression.Ctx;
import gg.resona.progression.ProgressionConfig;
import gg.resona.stat.Stat;
import gg.resona.stat.StatAccumulator;
import gg.resona.stat.StatProvider;

import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Paragon constellations (공명 성좌). Each paragon level is one point; points are spent on nodes connected to the
 * board's start node. Allocation is free, refunds cost gold. Contributes the allocated node stats and keystone side
 * effects as a {@link StatProvider}. Main thread only.
 */
public final class ParagonService implements StatProvider {

    public static final DataKey<ParagonData> DATA = DataKey.character("progression.paragon", ParagonData.class, ParagonData::new);
    private static final PlayerSession.Attachment<Cache> CACHE = new PlayerSession.Attachment<>("progression.paragon", Cache.class);

    /** Outcome of an allocate, refund or reset. Lang {@code progression.paragon.result.<id>}. */
    public enum Result {
        OK, UNKNOWN, LOCKED, NO_POINTS, START, MAXED, NOT_CONNECTED, EMPTY, WOULD_DISCONNECT, NO_GOLD;

        public String id() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /** Derived totals of one character, rebuilt after every change and content reload. */
    static final class Cache {
        int generation = -1;
        int spent;
        Map<Stat, Double> stats = Map.of();
        Map<Keystone, NodeDef> keystones = Map.of();
    }

    private final Ctx ctx;
    private Consumer<PlayerSession> onChange = s -> {
    };

    public ParagonService(Ctx ctx) {
        this.ctx = ctx;
    }

    /** Called after every successful change (stats, achievements, open menus). */
    public void onChange(Consumer<PlayerSession> listener) {
        this.onChange = listener;
    }

    // ------------------------------------------------------------------ queries

    public List<BoardDef> boards() {
        return ctx.content().boards();
    }

    public BoardDef board(String id) {
        return ctx.content().boardMap().get(id);
    }

    public int paragon(PlayerSession s) {
        return s.character().paragon();
    }

    public int spent(PlayerSession s) {
        return cache(s).spent;
    }

    /** Unspent points. */
    public int points(PlayerSession s) {
        return Math.max(0, paragon(s) - spent(s));
    }

    public boolean unlocked(PlayerSession s, BoardDef b) {
        return paragon(s) >= b.unlock();
    }

    public int rank(PlayerSession s, String board, String node) {
        Map<String, Integer> m = s.character().peek(DATA).boards.get(board);
        return m == null ? 0 : m.getOrDefault(node, 0);
    }

    /** Ranks allocated on a board (read-only view). */
    public Map<String, Integer> allocation(PlayerSession s, String board) {
        Map<String, Integer> m = s.character().peek(DATA).boards.get(board);
        return m == null ? Map.of() : Collections.unmodifiableMap(m);
    }

    public int spentOn(PlayerSession s, String board) {
        return BoardGraph.spent(allocation(s, board));
    }

    /** Lit keystones with their node (parameters). */
    public Map<Keystone, NodeDef> keystones(PlayerSession s) {
        return cache(s).keystones;
    }

    public Map<Stat, Double> totals(PlayerSession s) {
        return cache(s).stats;
    }

    public long refundCost(PlayerSession s) {
        ProgressionConfig c = ctx.config();
        return c.refundBase() + c.refundPerParagon() * paragon(s);
    }

    public long resetCost(PlayerSession s, String board) {
        return Math.round(refundCost(s) * (double) spentOn(s, board) * ctx.config().resetMultiplier());
    }

    // ------------------------------------------------------------------ mutations

    public Result allocate(PlayerSession s, String boardId, String node) {
        BoardDef b = board(boardId);
        if (b == null) return Result.UNKNOWN;
        if (!unlocked(s, b)) return Result.LOCKED;
        if (points(s) <= 0) return Result.NO_POINTS;
        Map<String, Integer> alloc = allocation(s, boardId);
        Result r = switch (b.graph().canAllocate(alloc, node)) {
            case OK -> Result.OK;
            case UNKNOWN -> Result.UNKNOWN;
            case START -> Result.START;
            case MAXED -> Result.MAXED;
            case NOT_CONNECTED -> Result.NOT_CONNECTED;
        };
        if (r != Result.OK) return r;
        s.character().get(DATA).boards.computeIfAbsent(boardId, k -> new HashMap<>()).merge(node, 1, Integer::sum);
        changed(s);
        return Result.OK;
    }

    public Result refund(PlayerSession s, String boardId, String node) {
        BoardDef b = board(boardId);
        if (b == null) return Result.UNKNOWN;
        Map<String, Integer> alloc = allocation(s, boardId);
        Result r = switch (b.graph().canRefund(alloc, node)) {
            case OK -> Result.OK;
            case UNKNOWN -> Result.UNKNOWN;
            case EMPTY -> Result.EMPTY;
            case WOULD_DISCONNECT -> Result.WOULD_DISCONNECT;
        };
        if (r != Result.OK) return r;
        long cost = refundCost(s);
        if (!pay(s, cost, "progression:constellation_refund")) return Result.NO_GOLD;
        Map<String, Integer> m = s.character().get(DATA).boards.get(boardId);
        int left = m.get(node) - 1;
        if (left <= 0) m.remove(node);
        else m.put(node, left);
        if (m.isEmpty()) s.character().get(DATA).boards.remove(boardId);
        changed(s);
        return Result.OK;
    }

    public Result reset(PlayerSession s, String boardId) {
        BoardDef b = board(boardId);
        if (b == null) return Result.UNKNOWN;
        if (spentOn(s, boardId) <= 0) return Result.EMPTY;
        if (!pay(s, resetCost(s, boardId), "progression:constellation_reset")) return Result.NO_GOLD;
        s.character().get(DATA).boards.remove(boardId);
        changed(s);
        return Result.OK;
    }

    /** Admin: clears every board of the character without cost. */
    public void clearAll(PlayerSession s) {
        s.character().get(DATA).boards.clear();
        changed(s);
    }

    private boolean pay(PlayerSession s, long cost, String reason) {
        if (cost <= 0 || ctx.wallet == null) return true;
        return ctx.wallet.withdraw(s, Currency.GOLD, cost, reason);
    }

    /**
     * Drops allocations the current content no longer supports (unknown boards or nodes, orphans, ranks above the
     * maximum) and, when more points are spent than the character has, clears everything for free. Returns true when
     * anything changed.
     */
    public boolean sanitize(PlayerSession s) {
        ParagonData d = s.character().peek(DATA);
        boolean changed = false;
        Map<String, Map<String, Integer>> fixed = new HashMap<>();
        for (Iterator<Map.Entry<String, Map<String, Integer>>> it = d.boards.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<String, Map<String, Integer>> e = it.next();
            BoardDef b = board(e.getKey());
            if (b == null) {
                changed = true;
                continue;
            }
            Map<String, Integer> clean = b.graph().sanitize(e.getValue());
            if (!clean.equals(e.getValue())) changed = true;
            if (!clean.isEmpty()) fixed.put(e.getKey(), new HashMap<>(clean));
        }
        int spent = 0;
        for (Map<String, Integer> m : fixed.values()) spent += BoardGraph.spent(m);
        if (spent > paragon(s)) {
            fixed.clear();
            changed = true;
        }
        if (changed) {
            ParagonData w = s.character().get(DATA);
            w.boards.clear();
            w.boards.putAll(fixed);
            ctx.plugin.getLogger().info("Progression: constellations of " + s.player().getName() + " adjusted to the current content");
        }
        s.attach(CACHE, null);
        return changed;
    }

    private void changed(PlayerSession s) {
        s.attach(CACHE, null);
        ctx.plugin.stats().markDirty(s);
        onChange.accept(s);
    }

    private Cache cache(PlayerSession s) {
        int gen = ctx.content().generation();
        Cache c = s.attachment(CACHE);
        if (c != null && c.generation == gen) return c;
        c = new Cache();
        c.generation = gen;
        Map<Stat, Double> stats = new EnumMap<>(Stat.class);
        Map<Keystone, NodeDef> keys = new EnumMap<>(Keystone.class);
        int spent = 0;
        for (Map.Entry<String, Map<String, Integer>> e : s.character().peek(DATA).boards.entrySet()) {
            BoardDef b = board(e.getKey());
            if (b == null) continue;
            for (Map.Entry<String, Integer> n : e.getValue().entrySet()) {
                NodeDef node = b.node(n.getKey());
                if (node == null || !node.allocatable()) continue;
                int rank = Math.min(n.getValue(), node.ranks());
                if (rank <= 0) continue;
                spent += rank;
                for (Map.Entry<Stat, Double> st : node.stats().entrySet()) stats.merge(st.getKey(), st.getValue() * rank, Double::sum);
                if (node.keystone() != null) keys.putIfAbsent(node.keystone(), node);
            }
        }
        c.spent = spent;
        c.stats = Map.copyOf(stats);
        c.keystones = Map.copyOf(keys);
        s.attach(CACHE, c);
        return c;
    }

    @Override
    public void contribute(PlayerSession s, StatAccumulator acc) {
        if (!s.hasCharacter()) return;
        Cache c = cache(s);
        for (Map.Entry<Stat, Double> e : c.stats.entrySet()) acc.add(e.getKey(), e.getValue());
        NodeDef bulwark = c.keystones.get(Keystone.BULWARK);
        if (bulwark != null) acc.add(Stat.MOVE_SPEED_PERCENT, -bulwark.param("slow"));
    }
}
