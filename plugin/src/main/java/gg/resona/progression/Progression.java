package gg.resona.progression;

import gg.resona.profile.PlayerSession;
import gg.resona.progression.achievement.AchievementService;
import gg.resona.progression.codex.CodexService;
import gg.resona.progression.paragon.ParagonService;
import gg.resona.progression.reputation.ReputationService;
import gg.resona.progression.season.SeasonService;
import gg.resona.progression.title.TitleService;
import gg.resona.progression.ui.MenuRefresher;
import org.bukkit.entity.Player;

/** The progression services together, handed to menus, listeners and commands. */
public record Progression(Ctx ctx, ParagonService paragon, CodexService codex, AchievementService achievements,
                          TitleService titles, ReputationService reputation, SeasonService seasons, MenuRefresher menus) {

    /** Refreshes the progression menu the player has open, if any, on the next tick. */
    public void refresh(PlayerSession s) {
        Player p = s.player();
        if (p.isOnline()) menus.request(p);
    }
}
