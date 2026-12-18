package gg.resona.quest.content;

import gg.resona.core.content.ContentContext;
import gg.resona.item.model.Rarity;
import gg.resona.quest.model.DialogueRef;
import gg.resona.quest.model.Objective;
import gg.resona.quest.model.ObjectiveType;
import gg.resona.quest.model.Requirements;
import gg.resona.quest.model.RewardItem;
import gg.resona.quest.model.Rewards;
import gg.resona.quest.model.Scene;
import gg.resona.quest.model.SceneChoice;
import gg.resona.quest.model.Stage;
import gg.resona.quest.model.Target;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * YAML pieces shared by quests and bounties (format: docs/modules/quest.md). Problems are recorded on the context;
 * a broken piece is left out and the rest of the entry still loads, so one typo does not hide a whole chapter.
 */
public final class QuestParsing {

    public static final Set<String> RANKS = Set.of("normal", "elite", "champion", "boss", "world_boss");
    public static final Set<String> SOURCES = Set.of("loot", "npc", "salvage", "gem_combine", "quest", "craft", "gather", "market", "mail");
    public static final int MAX_OBJECTIVES = 6;
    public static final int MAX_STAGES = 12;
    public static final int MAX_COUNT = 10_000;
    /** Flags a quest sets are namespaced so they never collide with an NPC's own dialogue flags. */
    public static final String FLAG_PREFIX = "quest.";
    private static final Pattern ID = Pattern.compile("[a-z0-9_]+(\\.[a-z0-9_]+)*");
    private static final Pattern KEY = Pattern.compile("[a-z0-9_]+(:[a-z0-9_.]+)?");

    private QuestParsing() {
    }

    // ------------------------------------------------------------------ stages and objectives

    /** Stages of an entry: {@code stages:} list, or a single stage from top-level {@code objectives:}. */
    public static List<Stage> stages(ConfigurationSection s, ContentContext ctx) {
        List<Stage> out = new ArrayList<>();
        if (s.contains("stages")) {
            List<ConfigurationSection> list = ctx.sectionList(s, "stages");
            if (list.isEmpty()) ctx.error(s, "stages", "expected a list of stages");
            Set<String> ids = new LinkedHashSet<>();
            for (int i = 0; i < list.size(); i++) {
                Stage st = stage(list.get(i), "s" + (i + 1), ctx);
                if (st == null) continue;
                if (!ids.add(st.id())) ctx.error(list.get(i), "id", "duplicate stage id '" + st.id() + "'");
                out.add(st);
            }
        } else if (s.contains("objectives")) {
            Stage st = stage(s, "s1", ctx);
            if (st != null) out.add(st);
        } else {
            ctx.error(s, "stages", "a quest needs stages (or objectives)");
        }
        if (out.size() > MAX_STAGES) ctx.error(s, "stages", "at most " + MAX_STAGES + " stages");
        if (!out.isEmpty() && out.getFirst().when() != null) {
            ctx.error(s, "stages", "the first stage cannot have a 'when' condition (it starts on accept)");
            Stage f = out.getFirst();
            out.set(0, new Stage(f.id(), f.objectives(), f.ordered(), f.journal(), f.startDialogue(), f.endDialogue(), f.marker()));
        }
        return out;
    }

    private static Stage stage(ConfigurationSection s, String defId, ContentContext ctx) {
        String id = ctx.string(s, "id", defId);
        if (!ID.matcher(id).matches()) {
            ctx.error(s, "id", "invalid stage id '" + id + "'");
            id = defId;
        }
        List<ConfigurationSection> list = ctx.sectionList(s, "objectives");
        if (list.isEmpty()) {
            ctx.error(s, "objectives", "a stage needs at least one objective");
            return null;
        }
        if (list.size() > MAX_OBJECTIVES) ctx.error(s, "objectives", "at most " + MAX_OBJECTIVES + " objectives per stage");
        List<Objective> objectives = new ArrayList<>();
        for (int i = 0; i < Math.min(list.size(), MAX_OBJECTIVES); i++) {
            Objective o = objective(list.get(i), id + "_" + (i + 1), ctx);
            if (o != null) objectives.add(o);
        }
        if (objectives.isEmpty()) return null;
        return new Stage(id, objectives, ctx.bool(s, "ordered", false), ctx.string(s, "journal", ""),
                dialogueRef(s, "start_dialogue", ctx), dialogueRef(s, "end_dialogue", ctx), target(s, "marker", ctx),
                condition(s, ctx));
    }

    /** {@code when: {flags: {quest.x: 2}, no_flags: [quest.y]}} — exact flag values. */
    private static gg.resona.quest.model.StageCondition condition(ConfigurationSection s, ContentContext ctx) {
        if (!s.contains("when")) return null;
        ConfigurationSection w = ctx.section(s, "when");
        if (w == null) return null;
        for (String k : w.getKeys(false)) {
            if (!k.equals("flags") && !k.equals("no_flags")) ctx.warn(w, k, "unknown key (flags, no_flags)");
        }
        Map<String, Integer> flags = flags(w, "flags", ctx, false);
        List<String> no = ctx.strings(w, "no_flags");
        for (String k : flags.keySet()) if (!k.startsWith("quest.")) ctx.warn(w, "flags", "stage condition flag '" + k + "' is not a quest.* flag");
        if (flags.isEmpty() && no.isEmpty()) {
            ctx.error(w, "flags", "empty stage condition");
            return null;
        }
        return new gg.resona.quest.model.StageCondition(flags, no);
    }

    public static Objective objective(ConfigurationSection s, String id, ContentContext ctx) {
        ObjectiveType type = ctx.enumValue(s, "type", ObjectiveType.class, null);
        if (type == null) {
            if (!s.contains("type")) ctx.error(s, "type", "objective type missing");
            return null;
        }
        Set<String> keys = new LinkedHashSet<>();
        keys.addAll(ctx.strings(s, "id"));
        keys.addAll(ctx.strings(s, "ids"));
        Set<String> zones = new LinkedHashSet<>();
        switch (type) {
            case KILL -> {
                keys.addAll(ctx.strings(s, "mob"));
                keys.addAll(ctx.strings(s, "mobs"));
                zones.addAll(ctx.strings(s, "zone"));
                zones.addAll(ctx.strings(s, "zones"));
            }
            case COLLECT -> {
                keys.addAll(ctx.strings(s, "item"));
                keys.addAll(ctx.strings(s, "items"));
            }
            case TALK -> keys.addAll(ctx.strings(s, "npc"));
            case REACH -> {
                keys.addAll(ctx.strings(s, "zone"));
                for (String p : ctx.strings(s, "poi")) keys.add("poi:" + p);
            }
            case INTERACT -> {
                for (String w : ctx.strings(s, "waystone")) keys.add("waystone:" + w);
            }
            case CRAFT -> {
                keys.addAll(ctx.strings(s, "recipe"));
                keys.addAll(ctx.strings(s, "recipes"));
            }
            case GATHER -> {
                keys.addAll(ctx.strings(s, "node"));
                keys.addAll(ctx.strings(s, "nodes"));
            }
            case DUNGEON_CLEAR -> {
                keys.addAll(ctx.strings(s, "dungeon"));
                keys.addAll(ctx.strings(s, "dungeons"));
            }
            case SKILL_CAST -> {
                keys.addAll(ctx.strings(s, "skill"));
                keys.addAll(ctx.strings(s, "skills"));
            }
            case ENHANCE -> {
                keys.addAll(ctx.strings(s, "item"));
                keys.addAll(ctx.strings(s, "items"));
            }
            case LEVEL_UP -> {
            }
        }
        for (String k : keys) {
            if (!KEY.matcher(k).matches()) ctx.error(s, "id", "invalid key '" + k + "'");
        }
        Set<String> ranks = new LinkedHashSet<>();
        ranks.addAll(lower(ctx.strings(s, "rank")));
        ranks.addAll(lower(ctx.strings(s, "ranks")));
        for (String r : ranks) if (!RANKS.contains(r)) ctx.error(s, "rank", "unknown rank '" + r + "' (" + RANKS + ")");
        Set<String> tags = new LinkedHashSet<>(ctx.strings(s, "tag"));
        tags.addAll(ctx.strings(s, "tags"));
        Set<String> sources = new LinkedHashSet<>(lower(ctx.strings(s, "source")));
        sources.addAll(lower(ctx.strings(s, "sources")));
        for (String src : sources) if (!SOURCES.contains(src)) ctx.warn(s, "source", "unknown pickup source '" + src + "'");

        int count = ctx.integer(s, "count", 1);
        if (count < 1 || count > MAX_COUNT) {
            ctx.error(s, "count", "count " + count + " out of range [1, " + MAX_COUNT + "]");
            count = Math.clamp(count, 1, MAX_COUNT);
        }
        int level = ctx.integer(s, "level", 0);
        Objective.CollectMode mode = ctx.enumValue(s, "mode", Objective.CollectMode.class, Objective.CollectMode.INVENTORY);
        boolean consume = ctx.bool(s, "consume", false);
        double chance = ctx.number(s, "chance", 1.0);
        if (!(chance > 0 && chance <= 1)) {
            ctx.error(s, "chance", "chance must be in (0, 1]");
            chance = 1;
        }
        String text = ctx.requireString(s, "text");
        Target marker = target(s, "marker", ctx);
        Scene scene = s.contains("scene") ? scene(s, "scene", ctx) : null;
        boolean shared = ctx.bool(s, "shared", true);

        switch (type) {
            case KILL, INTERACT, SKILL_CAST, CRAFT, GATHER, DUNGEON_CLEAR, ENHANCE -> {
            }
            case COLLECT -> {
                if (keys.isEmpty()) ctx.error(s, "item", "collect objectives name the item(s)");
                if (consume && mode == Objective.CollectMode.PICKED) ctx.error(s, "consume", "only inventory-counted items can be taken back");
            }
            case TALK -> {
                if (keys.size() != 1) ctx.error(s, "npc", "talk objectives name exactly one NPC");
                // a scene is seen once: its stance (flags, reputation) must not be paid again by a higher count
                if (scene != null) count = 1;
            }
            case REACH -> {
                if (keys.isEmpty()) ctx.error(s, "zone", "reach objectives name a zone or a poi");
            }
            case LEVEL_UP -> {
                if (level < 2) ctx.error(s, "level", "level_up objectives need level >= 2");
                count = 1;
            }
        }
        if (type == ObjectiveType.ENHANCE && level < 1) ctx.error(s, "level", "enhance objectives need level >= 1");
        if (type == ObjectiveType.DUNGEON_CLEAR && level < 0) ctx.error(s, "level", "tier must be >= 0");
        if (scene != null && type != ObjectiveType.TALK) ctx.error(s, "scene", "only talk objectives have a scene");
        if (chance < 1 && type != ObjectiveType.KILL) ctx.error(s, "chance", "chance is only for kill objectives");
        if (!ranks.isEmpty() && type != ObjectiveType.KILL) ctx.error(s, "rank", "rank filters are only for kill objectives");
        return new Objective(id, type, keys, ranks, zones, tags, sources, count, level, mode, consume, chance, text, marker, scene, shared);
    }

    private static List<String> lower(List<String> in) {
        List<String> out = new ArrayList<>(in.size());
        for (String s : in) out.add(s.trim().toLowerCase(Locale.ROOT));
        return out;
    }

    // ------------------------------------------------------------------ targets, dialogue refs, scenes

    public static Target target(ConfigurationSection s, String key, ContentContext ctx) {
        if (!s.contains(key)) return null;
        ConfigurationSection t = ctx.section(s, key);
        if (t == null) return null;
        if (t.contains("npc")) return Target.npc(ctx.requireString(t, "npc"));
        if (t.contains("poi")) return Target.poi(ctx.requireString(t, "poi"));
        if (t.contains("waystone")) return Target.waystone(ctx.requireString(t, "waystone"));
        if (t.contains("location")) {
            List<?> xz = t.getList("location");
            if (xz != null && xz.size() == 2 && xz.get(0) instanceof Number x && xz.get(1) instanceof Number z) {
                return Target.at(x.doubleValue(), z.doubleValue());
            }
            ctx.error(t, "location", "expected [x, z]");
            return null;
        }
        ctx.error(s, key, "marker needs npc, poi, waystone or location");
        return null;
    }

    private static DialogueRef dialogueRef(ConfigurationSection s, String key, ContentContext ctx) {
        if (!s.contains(key)) return null;
        ConfigurationSection d = ctx.section(s, key);
        if (d == null) return null;
        String npc = ctx.requireString(d, "npc");
        String dialogue = ctx.string(d, "dialogue", npc);
        String node = d.getString("node");
        if (npc.isEmpty()) return null;
        return new DialogueRef(npc, dialogue, node);
    }

    /** A scene: a list of lines, or {@code {npc, lines, choices}}. Missing key = empty scene. */
    public static Scene scene(ConfigurationSection s, String key, ContentContext ctx) {
        if (!s.contains(key)) return Scene.EMPTY;
        if (s.isList(key) || s.isString(key)) return new Scene(null, ctx.strings(s, key), List.of());
        ConfigurationSection sc = ctx.section(s, key);
        if (sc == null) return Scene.EMPTY;
        List<String> lines = ctx.strings(sc, "lines");
        List<SceneChoice> choices = new ArrayList<>();
        for (ConfigurationSection c : ctx.sectionList(sc, "choices")) {
            String label = ctx.requireString(c, "label");
            if (label.isEmpty()) continue;
            Map<String, Integer> flags = flags(c, "flags", ctx, true);
            Map<String, Integer> rep = intMap(c, "reputation", ctx);
            Rewards pay = rewards(c, ctx);
            if (!pay.choice().isEmpty()) ctx.error(c, "rewards", "a scene choice cannot offer a choice of items (it already is one)");
            if (pay.tokens() > 0 || !pay.reputation().isEmpty() || !pay.flags().isEmpty()) {
                ctx.warn(c, "rewards", "scene choice rewards pay xp, gold, items and titles; use the choice's own flags and reputation");
            }
            choices.add(new SceneChoice(label, ctx.string(c, "tooltip", ""), ctx.strings(c, "reply"), flags, rep, pay));
        }
        if (choices.size() > 4) ctx.error(sc, "choices", "at most 4 choices (the dialogue screen shows 4 responses)");
        if (lines.isEmpty()) ctx.error(sc, "lines", "a scene needs lines");
        return new Scene(sc.getString("npc"), lines, choices.size() > 4 ? choices.subList(0, 4) : choices);
    }

    // ------------------------------------------------------------------ requirements and rewards

    /** {@code requires:} block; {@code defaultLevel} is the minimum level when it does not name one (the quest's level). */
    public static Requirements requirements(ConfigurationSection s, ContentContext ctx, int defaultLevel) {
        int def = Math.clamp(defaultLevel, 1, 100);
        Requirements none = def <= 1 ? Requirements.NONE
                : new Requirements(def, 0, List.of(), Map.of(), List.of(), Set.of());
        if (!s.contains("requires")) return none;
        ConfigurationSection r = ctx.section(s, "requires");
        if (r == null) return none;
        int level = ctx.integer(r, "level", def);
        int max = ctx.integer(r, "max_level", 0);
        if (level < 1 || level > 100) ctx.error(r, "level", "level out of range [1, 100]");
        if (max != 0 && max < level) ctx.error(r, "max_level", "max_level below level");
        Set<String> classes = new LinkedHashSet<>(ctx.strings(r, "classes"));
        return new Requirements(Math.clamp(level, 1, 100), Math.max(0, max), ctx.strings(r, "quests"), flags(r, "flags", ctx, false),
                ctx.strings(r, "no_flags"), classes);
    }

    public static Rewards rewards(ConfigurationSection s, ContentContext ctx) {
        if (!s.contains("rewards")) return Rewards.NONE;
        ConfigurationSection r = ctx.section(s, "rewards");
        if (r == null) return Rewards.NONE;
        long xp = nonNegative(r, "xp", ctx);
        double share = ctx.number(r, "xp_share", 0);
        if (share < 0 || share > 3) {
            ctx.error(r, "xp_share", "xp_share out of range [0, 3]");
            share = Math.clamp(share, 0, 3);
        }
        long gold = nonNegative(r, "gold", ctx);
        long perLevel = nonNegative(r, "gold_per_level", ctx);
        long tokens = nonNegative(r, "tokens", ctx);
        List<RewardItem> items = items(r, "items", ctx);
        List<RewardItem> choice = items(r, "choice", ctx);
        if (choice.size() == 1) ctx.warn(r, "choice", "a choice of one item; use items");
        if (choice.size() > 16) ctx.error(r, "choice", "at most 16 items to choose from (the list is filtered by class)");
        return new Rewards(xp, share, gold, perLevel, tokens, items, choice, intMap(r, "reputation", ctx), flags(r, "flags", ctx, true),
                ctx.strings(r, "titles"));
    }

    private static long nonNegative(ConfigurationSection s, String key, ContentContext ctx) {
        if (!s.contains(key)) return 0;
        Object o = s.get(key);
        if (!(o instanceof Number n) || n.doubleValue() != Math.rint(n.doubleValue())) {
            ctx.error(s, key, "expected a whole number");
            return 0;
        }
        long v = n.longValue();
        if (v < 0) {
            ctx.error(s, key, "must not be negative");
            return 0;
        }
        return v;
    }

    /** Item list: {@code [{item, amount, rarity, item_level}]} or {@code ["id", "id:3"]}. */
    private static List<RewardItem> items(ConfigurationSection s, String key, ContentContext ctx) {
        List<RewardItem> out = new ArrayList<>();
        if (!s.contains(key)) return out;
        List<?> raw = s.getList(key);
        if (raw == null) {
            ctx.error(s, key, "expected a list of items");
            return out;
        }
        boolean strings = raw.stream().allMatch(o -> o instanceof String);
        if (strings) {
            for (Object o : raw) {
                String str = ((String) o).trim();
                int colon = str.lastIndexOf(':');
                int amount = 1;
                String id = str;
                if (colon > 0) {
                    id = str.substring(0, colon);
                    try {
                        amount = Integer.parseInt(str.substring(colon + 1));
                    } catch (NumberFormatException e) {
                        ctx.error(s, key, "bad amount in '" + str + "'");
                    }
                }
                out.add(new RewardItem(id, amount, null, 0));
            }
            return out;
        }
        for (ConfigurationSection i : ctx.sectionList(s, key)) {
            String id = ctx.requireString(i, "item");
            if (id.isEmpty()) continue;
            int amount = ctx.integer(i, "amount", 1);
            if (amount < 1 || amount > 999) ctx.error(i, "amount", "amount out of range [1, 999]");
            Rarity rarity = i.contains("rarity") ? ctx.enumValue(i, "rarity", Rarity.class, null) : null;
            int ilvl = ctx.integer(i, "item_level", 0);
            out.add(new RewardItem(id, Math.clamp(amount, 1, 999), rarity, Math.clamp(ilvl, 0, 200)));
        }
        return out;
    }

    /**
     * Flag map. YAML keys with dots ({@code quest.ch1.sided: 1}) are nested sections to Bukkit, so the leaves are
     * read with their full path. {@code setting} maps must use the {@value #FLAG_PREFIX} namespace.
     */
    public static Map<String, Integer> flags(ConfigurationSection s, String key, ContentContext ctx, boolean setting) {
        Map<String, Integer> out = new LinkedHashMap<>();
        if (!s.contains(key)) return out;
        ConfigurationSection f = ctx.section(s, key);
        if (f == null) return out;
        for (String k : f.getKeys(true)) {
            if (f.isConfigurationSection(k)) continue;
            if (!f.isInt(k)) {
                ctx.error(f, k, "flag values are whole numbers");
                continue;
            }
            int v = f.getInt(k);
            if (v < 0 || v > 1_000_000) {
                ctx.error(f, k, "flag value out of range [0, 1000000]");
                continue;
            }
            if (setting && !k.startsWith(FLAG_PREFIX)) {
                ctx.error(f, k, "flags set by quests start with '" + FLAG_PREFIX + "'");
                continue;
            }
            out.put(k, v);
        }
        return out;
    }

    private static Map<String, Integer> intMap(ConfigurationSection s, String key, ContentContext ctx) {
        Map<String, Integer> out = new LinkedHashMap<>();
        if (!s.contains(key)) return out;
        ConfigurationSection m = ctx.section(s, key);
        if (m == null) return out;
        for (String k : m.getKeys(false)) {
            if (!m.isInt(k)) {
                ctx.error(m, k, "expected a whole number");
                continue;
            }
            int v = m.getInt(k);
            if (v == 0) continue;
            out.put(k, v);
        }
        return out;
    }
}
