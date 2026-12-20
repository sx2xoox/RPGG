package gg.resona.activity;

import gg.resona.activity.arena.ArenaService;
import gg.resona.activity.commission.CommissionBoard;
import gg.resona.activity.commission.Commissions;
import gg.resona.activity.explore.ExploreService;
import gg.resona.activity.fishing.FishingRecords;
import gg.resona.activity.fishing.TournamentDirector;
import gg.resona.activity.menu.ActivityMenu;
import gg.resona.activity.race.RaceService;
import org.bukkit.entity.Player;

/**
 * Public face of the activity module (registered in the service registry): the subsystems and the menu entry point.
 */
public final class ActivityService {

    public final Act act;
    public final TournamentDirector tournaments;
    public final FishingRecords fishing;
    public final Commissions commissions;
    public final ExploreService explore;
    public final RaceService races;
    public final ArenaService arena;
    public final CommissionBoard board;

    ActivityService(Act act, TournamentDirector tournaments, FishingRecords fishing, Commissions commissions,
                    ExploreService explore, RaceService races, ArenaService arena, CommissionBoard board) {
        this.act = act;
        this.tournaments = tournaments;
        this.fishing = fishing;
        this.commissions = commissions;
        this.explore = explore;
        this.races = races;
        this.arena = arena;
        this.board = board;
    }

    public void open(Player p, ActivityMenu.Tab tab) {
        open(p, tab, null);
    }

    /** {@link #open(Player, ActivityMenu.Tab)} with a back button (null = close button) at slot 45. */
    public void open(Player p, ActivityMenu.Tab tab, Runnable back) {
        if (act.session(p) == null) return;
        new ActivityMenu(p, this, tab, back).open();
    }
}
