package gg.resona.progression.codex;

import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentParser;
import gg.resona.progression.common.Parse;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Parses {@code content/codex/*.yml}. Two entry types:
 * <pre>
 * lore_first_toll:
 *   type: lore
 *   title: 첫 통행세
 *   category: history
 *   source: 늙은 뱃사공 하드리
 *   text: ["...", "..."]
 *   unlocks: [{poi: first_toll}, {flag: zaha_names}, {quest: ch1.main}]
 *
 * note_echo_rat:
 *   type: monster
 *   mob: echo_rat
 *   author: 사냥꾼 오르세
 *   text: "..."
 * </pre>
 */
public final class CodexParser implements ContentParser<CodexEntry> {

    private static final Set<String> LORE_KEYS = Set.of("type", "title", "category", "source", "portrait", "order", "text", "unlocks");
    private static final Set<String> NOTE_KEYS = Set.of("type", "mob", "author", "text");

    @Override
    public CodexEntry parse(String id, ConfigurationSection s, ContentContext ctx) {
        String type = ctx.string(s, "type", "lore").trim().toLowerCase(Locale.ROOT);
        return switch (type) {
            case "lore" -> lore(id, s, ctx);
            case "monster" -> note(id, s, ctx);
            default -> {
                ctx.error(s, "type", "type must be lore or monster");
                yield null;
            }
        };
    }

    private static CodexEntry lore(String id, ConfigurationSection s, ContentContext ctx) {
        Parse.unknownKeys(s, LORE_KEYS, ctx);
        String title = ctx.requireString(s, "title");
        LoreDef.Category cat = LoreDef.Category.parse(s.getString("category"));
        if (cat == null) {
            ctx.error(s, "category", "unknown or missing category '" + s.getString("category") + "'");
            cat = LoreDef.Category.RUMORS;
        }
        List<String> text = ctx.strings(s, "text");
        if (text.isEmpty()) {
            ctx.error(s, "text", "lore without text");
            return null;
        }
        List<LoreDef.Unlock> unlocks = new ArrayList<>();
        for (ConfigurationSection u : ctx.sectionList(s, "unlocks")) {
            LoreDef.Unlock parsed = null;
            for (LoreDef.UnlockKind k : LoreDef.UnlockKind.values()) {
                String key = k.name().toLowerCase(Locale.ROOT);
                if (!u.contains(key)) continue;
                if (parsed != null) {
                    ctx.error(u, key, "one trigger per unlock entry");
                    continue;
                }
                String value = u.getString(key);
                if (value == null || value.isBlank()) {
                    ctx.error(u, key, "empty unlock value");
                    continue;
                }
                int min = ctx.integer(u, "min", 1);
                int eq = ctx.integer(u, "eq", 0);
                if (eq != 0 && k != LoreDef.UnlockKind.FLAG) ctx.warn(u, "eq", "eq only applies to flag unlocks");
                if (eq < 0) ctx.error(u, "eq", "eq must be positive");
                parsed = new LoreDef.Unlock(k, value.trim(), Math.max(1, eq > 0 ? eq : min), Math.max(0, eq));
            }
            for (String k : u.getKeys(false)) {
                if (!k.equals("min") && !k.equals("eq") && !isKind(k)) ctx.warn(u, k, "unknown key");
            }
            if (parsed == null) ctx.error(u, "poi", "unlock entry needs one of poi, zone, flag, quest, item, kill, talk");
            else unlocks.add(parsed);
        }
        return new CodexEntry(new LoreDef(id, title, cat, ctx.string(s, "source", ""), ctx.string(s, "portrait", null),
                ctx.integer(s, "order", 0), text, unlocks), null);
    }

    private static boolean isKind(String k) {
        for (LoreDef.UnlockKind u : LoreDef.UnlockKind.values()) if (u.name().toLowerCase(Locale.ROOT).equals(k)) return true;
        return false;
    }

    private static CodexEntry note(String id, ConfigurationSection s, ContentContext ctx) {
        Parse.unknownKeys(s, NOTE_KEYS, ctx);
        String mob = Parse.id(s, "mob", ctx);
        if (mob == null) {
            ctx.error(s, "mob", "mob missing");
            return null;
        }
        String author = ctx.requireString(s, "author");
        String text = Parse.text(s, "text", ctx);
        if (text.isBlank()) {
            ctx.error(s, "text", "note without text");
            return null;
        }
        return new CodexEntry(null, new MonsterNote(id, mob, author, text));
    }
}
