package gg.resona.quest.content;

import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentParser;
import gg.resona.quest.QuestConfig;
import gg.resona.quest.model.BountyInfo;
import gg.resona.quest.model.QuestDef;
import gg.resona.quest.model.QuestType;
import gg.resona.quest.model.Repeat;
import gg.resona.quest.model.Requirements;
import gg.resona.quest.model.Rewards;
import gg.resona.quest.model.Scene;
import gg.resona.quest.model.Stage;
import org.bukkit.configuration.ConfigurationSection;

import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

/**
 * {@code content/bounties/*.yml}: bounty pool entries, compiled into quests of type {@code daily_bounty} /
 * {@code weekly_bounty} handed out and taken back by the board NPC. Gold, XP and tokens not given in the entry come
 * from the config's per-kind defaults (scaled by the player's level when the bounty is taken).
 */
public final class BountyParser implements ContentParser<QuestDef> {

    private final Supplier<QuestConfig> config;

    public BountyParser(Supplier<QuestConfig> config) {
        this.config = config;
    }

    @Override
    public QuestDef parse(String id, ConfigurationSection s, ContentContext ctx) {
        QuestConfig cfg = config.get();
        String kindRaw = ctx.requireString(s, "kind").toLowerCase(Locale.ROOT);
        QuestType type = switch (kindRaw) {
            case "daily" -> QuestType.DAILY_BOUNTY;
            case "weekly" -> QuestType.WEEKLY_BOUNTY;
            default -> null;
        };
        if (type == null) {
            if (!kindRaw.isEmpty()) ctx.error(s, "kind", "kind must be daily or weekly");
            return null;
        }
        String zone = ctx.requireString(s, "zone");
        List<?> levels = s.getList("levels");
        int min = 1, max = 0;
        if (levels != null && levels.size() == 2 && levels.get(0) instanceof Number a && levels.get(1) instanceof Number b) {
            min = a.intValue();
            max = b.intValue();
        } else {
            ctx.error(s, "levels", "expected [min, max] player levels");
        }
        if (min < 1 || max < min || max > 100) ctx.error(s, "levels", "levels out of range");
        int weight = ctx.integer(s, "weight", 10);
        if (weight < 1 || weight > 1000) ctx.error(s, "weight", "weight out of range [1, 1000]");
        String group = ctx.string(s, "group", id);
        List<Stage> stages = QuestParsing.stages(s, ctx);
        if (stages.isEmpty()) return null;
        QuestConfig.BountyRewards def = type == QuestType.DAILY_BOUNTY ? cfg.daily() : cfg.weekly();
        Rewards r = QuestParsing.rewards(s, ctx);
        ConfigurationSection rs = s.getConfigurationSection("rewards");
        boolean hasGold = rs != null && (rs.contains("gold") || rs.contains("gold_per_level"));
        boolean hasXp = rs != null && (rs.contains("xp") || rs.contains("xp_share"));
        boolean hasTokens = rs != null && rs.contains("tokens");
        Rewards rewards = new Rewards(hasXp ? r.xp() : 0, hasXp ? r.xpShare() : def.xpShare(),
                hasGold ? r.gold() : def.gold(), hasGold ? r.goldPerLevel() : def.goldPerLevel(),
                hasTokens ? r.tokens() : def.tokens(), r.items(), r.choice(), r.reputation(), r.flags(), r.titles());
        int limit = ctx.integer(s, "time_limit", 0);
        if (limit < 0 || limit > 7 * 24 * 3600) ctx.error(s, "time_limit", "time_limit out of range");
        String board = cfg.boardNpc();
        Requirements req = new Requirements(Math.max(1, min), 0, List.of(), java.util.Map.of(), List.of(), java.util.Set.of());
        return new QuestDef(id, type, 0, ctx.integer(s, "order", 0), ctx.requireString(s, "title"), ctx.string(s, "summary", ""),
                ctx.strings(s, "description"), board, board, Math.max(1, min), zone, req, stages, rewards, Repeat.NONE, true,
                Math.clamp(limit, 0, 7 * 24 * 3600), false, Scene.EMPTY, Scene.EMPTY, QuestParsing.scene(s, "complete", ctx),
                new BountyInfo(Math.max(1, min), Math.max(min, max), Math.clamp(weight, 1, 1000), group));
    }
}
