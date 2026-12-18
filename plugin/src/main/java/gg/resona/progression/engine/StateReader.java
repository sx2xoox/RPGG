package gg.resona.progression.engine;

import gg.resona.core.economy.Currency;
import gg.resona.item.model.ItemCategory;
import gg.resona.profile.PlayerSession;
import gg.resona.progression.Progression;
import gg.resona.progression.achievement.AchievementCategory;
import gg.resona.progression.achievement.AchievementLogic;
import gg.resona.progression.reputation.FactionDef;

import java.util.Locale;

/** Live values of {@link gg.resona.progression.achievement.StateMetric}s for one character. */
public final class StateReader {

    private StateReader() {
    }

    public static AchievementLogic.StateSource of(Progression pg, PlayerSession s) {
        return (metric, param) -> switch (metric) {
            case LEVEL -> s.level();
            case PARAGON -> pg.paragon().paragon(s);
            case CONSTELLATION_POINTS -> pg.paragon().spent(s);
            case KEYSTONES -> pg.paragon().keystones(s).size();
            case ACHIEVEMENT_POINTS -> pg.achievements().points(s);
            case ACHIEVEMENTS -> pg.achievements().unlockedTiers(s, param == null || param.isEmpty() ? null : AchievementCategory.parse(param));
            case TITLES -> pg.titles().ownedCount(s);
            case REPUTATION_RANK -> {
                int best = 0;
                for (FactionDef f : pg.reputation().factions()) {
                    if (param != null && !param.isEmpty() && !param.equals(f.id())) continue;
                    best = Math.max(best, pg.reputation().best(s, f));
                }
                yield best;
            }
            case REPUTATION_MAXED -> {
                int n = 0;
                for (FactionDef f : pg.reputation().factions()) if (pg.reputation().best(s, f) >= f.table().ranks()) n++;
                yield n;
            }
            case CODEX_MONSTERS -> pg.codex().monstersSeen(s);
            case CODEX_MONSTER_TIERS -> pg.codex().monsterTiers(s, param);
            case CODEX_MONSTERS_COMPLETE -> pg.codex().monstersComplete(s);
            case CODEX_ITEMS -> {
                ItemCategory c = null;
                if (param != null && !param.isEmpty()) {
                    try {
                        c = ItemCategory.valueOf(param.toUpperCase(Locale.ROOT));
                    } catch (IllegalArgumentException e) {
                        yield 0;
                    }
                }
                yield pg.codex().itemsFound(s, c);
            }
            case CODEX_ZONES -> pg.codex().zones(s).size();
            case CODEX_POIS -> pg.codex().pois(s).size();
            case CODEX_LORE -> pg.codex().loreCount(s);
            case GOLD -> pg.ctx().wallet == null ? 0 : pg.ctx().wallet.balance(s, Currency.GOLD);
            case GUILD -> pg.ctx().guilds != null && pg.ctx().guilds.guild(s.player()).isPresent() ? 1 : 0;
            case PARTY_SIZE -> pg.ctx().parties == null ? 0 : pg.ctx().parties.party(s.player()).map(p -> p.size()).orElse(0);
            case FRIENDS -> pg.ctx().friends == null ? 0 : pg.ctx().friends.friends(s.player()).size();
            case SEASON_TIER -> pg.seasons().tier(s);
            case COSMETICS -> pg.ctx().plugin.services().find(gg.resona.progression.achievement.CosmeticCounter.class)
                    .map(c -> c.count(s, param == null || param.isEmpty() ? null : param)).orElse(0);
        };
    }
}
