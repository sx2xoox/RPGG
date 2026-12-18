package gg.resona.cosmetic.ui;

import gg.resona.core.content.ContentRegistry;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.cosmetic.CosmeticService;
import gg.resona.cosmetic.model.Source;
import gg.resona.economy.shop.ShopDef;
import gg.resona.profession.model.RecipeDef;
import gg.resona.progression.achievement.AchievementDef;
import gg.resona.progression.reputation.FactionDef;
import gg.resona.progression.season.SeasonDef;
import net.kyori.adventure.text.Component;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Player-facing text of a cosmetic source ("들판 우두머리 전리품", "무구점에서 구매", …). */
public final class Sources {

    private static final Pattern ZONE_TABLE = Pattern.compile("zone_([a-z]+)_(normal|elite|boss)");

    private Sources() {
    }

    @SuppressWarnings("unchecked")
    private static <T> T find(CosmeticService svc, String dir, String id) {
        if (id == null) return null;
        ContentRegistry<?> r = svc.plugin().content().registry(dir).orElse(null);
        return r == null ? null : (T) r.find(id).orElse(null);
    }

    public static Component describe(CosmeticService svc, Source s) {
        return switch (s.type()) {
            case DROP -> Messages.get("cosmetic.source.drop", Text.ph("where", table(s.ref())));
            case SHOP -> {
                ShopDef d = find(svc, "shops", s.ref());
                yield Messages.get("cosmetic.source.shop", Text.ph("shop", d == null ? s.ref() : d.name()));
            }
            case CRAFT -> {
                RecipeDef r = find(svc, "recipes", s.ref());
                if (r == null) yield Messages.get("cosmetic.source.craft_unknown");
                yield Messages.get("cosmetic.source.craft", Text.ph("profession", Messages.get("profession.name." + r.profession().id())),
                        Text.ph("level", r.level()));
            }
            case REPUTATION -> {
                FactionDef f = find(svc, "factions", s.ref());
                yield Messages.get("cosmetic.source.reputation", Text.ph("faction", f == null ? s.ref() : f.name()),
                        Text.ph("rank", f == null ? String.valueOf(s.number()) : f.rankName(s.number())));
            }
            case SEASON -> {
                SeasonDef d = find(svc, "seasons", s.ref());
                yield Messages.get("cosmetic.source.season", Text.ph("season", d == null ? s.ref() : d.name()), Text.ph("tier", s.number()));
            }
            case ACHIEVEMENT -> {
                AchievementDef d = find(svc, "achievements", s.ref());
                yield Messages.get("cosmetic.source.achievement", Text.ph("achievement", d == null ? Component.text(s.ref()) : Text.mm(d.name())),
                        Text.ph("tier", s.number()));
            }
            case TOKENS -> Messages.get("cosmetic.source.tokens", Text.ph("cost", s.number()));
            case EVENT -> s.note() == null ? Messages.get("cosmetic.source.event") : Messages.get("cosmetic.source.event_note", Text.ph("note", s.note()));
            case STARTER -> Messages.get("cosmetic.source.starter");
        };
    }

    /** Readable name of a loot table id. */
    static Component table(String id) {
        if (id == null) return Component.empty();
        Matcher m = ZONE_TABLE.matcher(id);
        if (m.matches() && Messages.has("cosmetic.region." + m.group(1))) {
            return Messages.get("cosmetic.source.table.zone", Text.ph("region", Messages.get("cosmetic.region." + m.group(1))),
                    Text.ph("rank", Messages.get("cosmetic.source.rank." + m.group(2))));
        }
        if (Messages.has("cosmetic.source.table." + id)) return Messages.get("cosmetic.source.table." + id);
        return Messages.get("cosmetic.source.table.other");
    }
}
