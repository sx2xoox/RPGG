package gg.resona.activity.logic;

import gg.resona.core.balance.Balance;

import java.util.ArrayList;
import java.util.List;

/**
 * Hours from level 1 to 100 along each play path (GDD §0.3, docs/modules/diversity_activities.md §7). Every source
 * pays in same-level normal mobs ({@code Balance.mobXp}), so a path is one number: normal-mob equivalents per minute
 * of play. Daily-capped extras (commissions, tournaments, race first runs, arena full-rate matches) are spread over
 * a {@code sessionMinutes} play day. Pure.
 */
public final class PathPacing {

    /** Inputs. Fractions are the configured XP shares (modules/profession.yml, modules/activity.yml). */
    public record Inputs(double huntPerMinute,
                         double castsPerMinute, double fishShare, double fishXp,
                         double nodesPerMinute, double gatherXp,
                         double craftsPerMinute, double craftXp, double craftTimeShare,
                         double arenaMatchMinutes, double arenaWinXp, double arenaLossXp, int arenaFullMatches,
                         double arenaTailFactor,
                         double commissionDailyXp, double commissionWeeklyXp, double tournamentXp,
                         double sessionMinutes) {

        public static Inputs defaults(double gatherXp, double fishXp, double craftXp, double arenaWinXp, double arenaLossXp,
                                      int arenaFullMatches, double commissionDailyXp, double commissionWeeklyXp, double tournamentXp) {
            return new Inputs(7.5, 3.0, 0.85, fishXp, 4.0, gatherXp, 6.0, craftXp, 0.4,
                    4.0, arenaWinXp, arenaLossXp, arenaFullMatches, 0.25,
                    commissionDailyXp, commissionWeeklyXp, tournamentXp, 120);
        }
    }

    public record Path(String id, double perMinute, double hours) {
    }

    private PathPacing() {
    }

    /** Hours of play to reach the level cap at a steady rate of {@code perMinute} normal-mob equivalents. */
    public static double hoursToCap(double perMinute) {
        if (perMinute <= 0) return Double.POSITIVE_INFINITY;
        double minutes = 0;
        for (int l = 1; l < Balance.MAX_LEVEL; l++) {
            minutes += Balance.xpToNext(l) / (Balance.mobXp(l, Balance.MobRank.NORMAL) * perMinute);
        }
        return minutes / 60;
    }

    public static List<Path> paths(Inputs in) {
        double commissions = (in.commissionDailyXp() + in.commissionWeeklyXp() / 7) / in.sessionMinutes();
        double fishing = in.castsPerMinute() * in.fishShare() * in.fishXp() + in.tournamentXp() / in.sessionMinutes()
                + commissions / 3;
        double gathering = in.nodesPerMinute() * in.gatherXp() + commissions / 3;
        double crafting = (1 - in.craftTimeShare()) * in.nodesPerMinute() * in.gatherXp()
                + in.craftTimeShare() * in.craftsPerMinute() * in.craftXp() + commissions;
        double avg = (in.arenaWinXp() + in.arenaLossXp()) / 2;
        double matches = in.sessionMinutes() / in.arenaMatchMinutes();
        double full = Math.min(matches, in.arenaFullMatches());
        double arena = (full * avg + (matches - full) * avg * in.arenaTailFactor()) / in.sessionMinutes();
        List<Path> out = new ArrayList<>();
        out.add(new Path("hunting", in.huntPerMinute(), hoursToCap(in.huntPerMinute())));
        out.add(new Path("fishing", fishing, hoursToCap(fishing)));
        out.add(new Path("gathering", gathering, hoursToCap(gathering)));
        out.add(new Path("crafting", crafting, hoursToCap(crafting)));
        out.add(new Path("arena", arena, hoursToCap(arena)));
        return out;
    }
}
