package gg.resona.progression.paragon;

import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentParser;
import gg.resona.progression.common.Parse;
import gg.resona.stat.Stat;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Parses {@code content/constellations/*.yml}. The board grid is drawn as rows of space-separated tokens:
 * {@code .} empty, {@code S} start, {@code n:<tpl>} normal, {@code m:<tpl>} magic, {@code r:<id>} rare, {@code K} keystone.
 */
public final class BoardParser implements ContentParser<BoardDef> {

    public static final int MAX_SIZE = 24;
    private static final Set<String> KEYS = Set.of("name", "order", "unlock", "icon", "description", "normal", "magic",
            "rare", "keystone", "layout");

    private record Template(Map<Stat, Double> stats, int ranks, String name, List<String> description) {
    }

    @Override
    public BoardDef parse(String id, ConfigurationSection s, ContentContext ctx) {
        Parse.unknownKeys(s, KEYS, ctx);
        String name = ctx.requireString(s, "name");
        int order = ctx.integer(s, "order", 0);
        int unlock = ctx.requireInt(s, "unlock", 0, 1_000_000);
        String icon = ctx.string(s, "icon", "gui/constellation/board_" + id);
        List<String> description = Parse.lines(s, "description", ctx);

        Map<String, Template> normal = templates(s, "normal", NodeKind.NORMAL, ctx);
        Map<String, Template> magic = templates(s, "magic", NodeKind.MAGIC, ctx);
        Map<String, Template> rare = templates(s, "rare", NodeKind.RARE, ctx);

        ConfigurationSection ks = ctx.section(s, "keystone");
        Keystone keystone = null;
        Map<String, Double> kparams = new HashMap<>();
        String kname = null;
        List<String> kdesc = List.of();
        if (ks == null) {
            ctx.error(s, "keystone", "board needs a keystone section");
        } else {
            kname = ctx.requireString(ks, "name");
            kdesc = Parse.lines(ks, "description", ctx);
            keystone = Keystone.parse(ks.getString("effect"));
            if (keystone == null) {
                ctx.error(ks, "effect", "unknown keystone effect '" + ks.getString("effect") + "'");
            } else {
                Set<String> known = new HashSet<>(Set.of("name", "description", "effect"));
                for (Keystone.Param p : keystone.params()) {
                    known.add(p.name());
                    if (!ks.contains(p.name())) {
                        ctx.error(ks, p.name(), "keystone " + keystone.id() + " needs " + p.name());
                        continue;
                    }
                    double v = ctx.number(ks, p.name(), p.min());
                    if (v < p.min() || v > p.max()) ctx.error(ks, p.name(), "out of range [" + p.min() + ", " + p.max() + "]");
                    kparams.put(p.name(), v);
                }
                Parse.unknownKeys(ks, known, ctx);
            }
        }

        List<String> rows = ctx.strings(s, "layout");
        if (rows.isEmpty()) {
            ctx.error(s, "layout", "layout missing");
            return null;
        }
        if (rows.size() > MAX_SIZE) ctx.error(s, "layout", "at most " + MAX_SIZE + " rows");
        Map<String, NodeDef> nodes = new LinkedHashMap<>();
        Map<String, int[]> pos = new LinkedHashMap<>();
        Map<String, Integer> ranks = new HashMap<>();
        String start = null;
        int keystones = 0;
        Set<String> rareUsed = new HashSet<>();
        int width = -1;
        for (int y = 0; y < rows.size(); y++) {
            String[] tokens = rows.get(y).trim().split("\\s+");
            if (width < 0) width = tokens.length;
            else if (tokens.length != width) ctx.error(s, "layout", "row " + y + " has " + tokens.length + " cells, expected " + width);
            if (tokens.length > MAX_SIZE) ctx.error(s, "layout", "at most " + MAX_SIZE + " columns");
            for (int x = 0; x < tokens.length; x++) {
                String t = tokens[x];
                if (t.equals(".")) continue;
                String nid = NodeDef.id(x, y);
                NodeDef node;
                if (t.equals("S")) {
                    if (start != null) ctx.error(s, "layout", "second start node at " + nid);
                    start = nid;
                    node = new NodeDef(nid, x, y, NodeKind.START, null, null, List.of(), Map.of(), 0, null, Map.of());
                } else if (t.equals("K")) {
                    keystones++;
                    node = new NodeDef(nid, x, y, NodeKind.KEYSTONE, null, kname, kdesc, Map.of(), 1, keystone, kparams);
                } else if (t.length() > 2 && t.charAt(1) == ':') {
                    String key = t.substring(2);
                    char kind = t.charAt(0);
                    Map<String, Template> pool = kind == 'n' ? normal : kind == 'm' ? magic : kind == 'r' ? rare : null;
                    NodeKind nk = kind == 'n' ? NodeKind.NORMAL : kind == 'm' ? NodeKind.MAGIC : NodeKind.RARE;
                    Template tpl = pool == null ? null : pool.get(key);
                    if (tpl == null) {
                        ctx.error(s, "layout", "cell " + nid + ": unknown " + (pool == null ? "kind" : nk.id() + " template") + " '" + t + "'");
                        continue;
                    }
                    if (nk == NodeKind.RARE && !rareUsed.add(key)) ctx.error(s, "layout", "rare node '" + key + "' placed twice");
                    node = new NodeDef(nid, x, y, nk, key, tpl.name(), tpl.description(), tpl.stats(), tpl.ranks(), null, Map.of());
                } else {
                    ctx.error(s, "layout", "cell " + nid + ": bad token '" + t + "'");
                    continue;
                }
                nodes.put(nid, node);
                pos.put(nid, new int[]{x, y});
                ranks.put(nid, node.kind() == NodeKind.START ? 0 : node.ranks());
            }
        }
        for (String r : rare.keySet()) if (!rareUsed.contains(r)) ctx.warn(s, "rare", "rare node '" + r + "' is never placed");
        if (start == null) {
            ctx.error(s, "layout", "no start node (S)");
            return null;
        }
        if (keystones != 1) ctx.error(s, "layout", "exactly one keystone (K) needed, found " + keystones);
        BoardGraph graph = new BoardGraph(start, pos, ranks);
        Set<String> cut = graph.unreachable();
        if (!cut.isEmpty()) ctx.error(s, "layout", "nodes not connected to the start: " + new java.util.TreeSet<>(cut));
        return new BoardDef(id, name, order, unlock, icon, description, width, rows.size(), nodes, graph);
    }

    private static Map<String, Template> templates(ConfigurationSection s, String key, NodeKind kind, ContentContext ctx) {
        Map<String, Template> out = new HashMap<>();
        ConfigurationSection sec = ctx.section(s, key);
        if (sec == null) return out;
        for (String k : sec.getKeys(false)) {
            ConfigurationSection t = sec.getConfigurationSection(k);
            if (t == null) {
                ctx.error(sec, k, "expected a section");
                continue;
            }
            Parse.unknownKeys(t, kind == NodeKind.RARE ? Set.of("name", "stats", "description", "ranks") : Set.of("stats", "ranks"), ctx);
            Map<Stat, Double> stats = Parse.stats(t, "stats", ctx);
            if (stats.isEmpty()) ctx.error(t, "stats", "node template without stats");
            int ranks = ctx.integer(t, "ranks", kind.defaultRanks());
            if (ranks < 1 || ranks > 10) {
                ctx.error(t, "ranks", "ranks must be 1..10");
                ranks = Math.clamp(ranks, 1, 10);
            }
            String name = kind == NodeKind.RARE ? ctx.requireString(t, "name") : null;
            List<String> desc = kind == NodeKind.RARE ? Parse.lines(t, "description", ctx) : List.of();
            out.put(k, new Template(stats, ranks, name, desc));
        }
        return out;
    }

    /** Rows of a layout as token lists (tests, tools). */
    public static List<List<String>> tokens(List<String> rows) {
        List<List<String>> out = new ArrayList<>();
        for (String r : rows) out.add(List.of(r.trim().split("\\s+")));
        return out;
    }
}
