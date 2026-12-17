package gg.resona.quest.content;

import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentParser;
import gg.resona.quest.model.QuestDef;
import gg.resona.quest.model.QuestType;
import gg.resona.quest.model.Repeat;
import gg.resona.quest.model.Requirements;
import gg.resona.quest.model.Rewards;
import gg.resona.quest.model.Scene;
import gg.resona.quest.model.Stage;
import org.bukkit.configuration.ConfigurationSection;

import java.util.List;

/** {@code content/quests/*.yml}: one quest per top-level key (format: docs/modules/quest.md). */
public final class QuestParser implements ContentParser<QuestDef> {

    @Override
    public QuestDef parse(String id, ConfigurationSection s, ContentContext ctx) {
        QuestType type = ctx.enumValue(s, "type", QuestType.class, null);
        if (type == null) {
            if (!s.contains("type")) ctx.error(s, "type", "quest type missing (main, side, tutorial)");
            return null;
        }
        if (type.bounty()) {
            ctx.error(s, "type", "bounties live in content/bounties");
            return null;
        }
        String title = ctx.requireString(s, "title");
        int level = ctx.requireInt(s, "level", 1, 100);
        int chapter = ctx.integer(s, "chapter", 0);
        if (type == QuestType.MAIN && chapter <= 0) ctx.error(s, "chapter", "main quests need a chapter");
        String giver = blankToNull(s.getString("giver"));
        String turnIn = s.contains("turn_in") ? blankToNull(s.getString("turn_in")) : giver;
        if ("none".equals(turnIn)) turnIn = null;
        boolean auto = ctx.bool(s, "auto_accept", false);
        if (giver == null && !auto) ctx.warn(s, "giver", "no giver and not auto_accept: only commands can start it");
        int limit = ctx.integer(s, "time_limit", 0);
        if (limit < 0 || limit > 7 * 24 * 3600) ctx.error(s, "time_limit", "time_limit out of range [0, 604800] seconds");
        Requirements req = QuestParsing.requirements(s, ctx, level);
        List<Stage> stages = QuestParsing.stages(s, ctx);
        if (stages.isEmpty()) return null;
        Rewards rewards = QuestParsing.rewards(s, ctx);
        Repeat repeat = ctx.enumValue(s, "repeat", Repeat.class, Repeat.NONE);
        Scene offer = QuestParsing.scene(s, "offer", ctx);
        Scene progress = QuestParsing.scene(s, "progress", ctx);
        Scene complete = QuestParsing.scene(s, "complete", ctx);
        if (giver != null && !auto && offer.isEmpty()) ctx.warn(s, "offer", "a quest with a giver should say why (offer)");
        return new QuestDef(id, type, chapter, ctx.integer(s, "order", 0), title, ctx.string(s, "summary", ""),
                ctx.strings(s, "description"), giver, turnIn, level, blankToNull(s.getString("zone")), req, stages, rewards, repeat,
                ctx.bool(s, "abandonable", type != QuestType.TUTORIAL), Math.clamp(limit, 0, 7 * 24 * 3600), auto,
                offer, progress, complete, null);
    }

    static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
