package gg.resona.hud.runtime;

import io.papermc.paper.scoreboard.numbers.NumberFormat;
import net.kyori.adventure.text.Component;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Score;
import org.bukkit.scoreboard.Scoreboard;

import java.util.List;
import java.util.Objects;

/**
 * The quest tracker: a personal scoreboard whose sidebar shows a title and up to N lines with hidden score
 * numbers ({@link NumberFormat#blank()}). Lines are fixed score holders whose display names are the line
 * components; a line is only re-sent when its component changes.
 */
final class TrackerBoard {

    static final String OBJECTIVE = "resona_tracker";

    private final Scoreboard board;
    private final Objective objective;
    private final int maxLines;
    private final Component[] shown;
    private Component title;

    TrackerBoard(Scoreboard board, Component title, int maxLines) {
        this.board = board;
        this.maxLines = maxLines;
        this.shown = new Component[maxLines];
        this.title = title;
        this.objective = board.registerNewObjective(OBJECTIVE, Criteria.DUMMY, title);
        objective.numberFormat(NumberFormat.blank());
        objective.setDisplaySlot(DisplaySlot.SIDEBAR);
    }

    Scoreboard board() {
        return board;
    }

    private static String holder(int i) {
        return "resona_line_" + i;
    }

    void title(Component t) {
        if (Objects.equals(t, title)) return;
        title = t;
        objective.displayName(t);
    }

    void lines(List<Component> lines) {
        int n = Math.min(maxLines, lines.size());
        for (int i = 0; i < maxLines; i++) {
            Component c = i < n ? lines.get(i) : null;
            if (Objects.equals(c, shown[i])) continue;
            if (c == null) {
                board.resetScores(holder(i));
            } else {
                Score s = objective.getScore(holder(i));
                s.setScore(maxLines - i);
                s.customName(c);
            }
            shown[i] = c;
        }
    }
}
