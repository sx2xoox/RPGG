package gg.resona.hud.runtime;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Keeps the teams of the main scoreboard mirrored on personal (tracker) scoreboards. A player who sees a personal
 * scoreboard sees its teams, not the main board's, so without this, glow colours (item drops), name-tag visibility
 * and collision rules set by other modules on the main board would silently stop working for that player.
 *
 * <p>Once per sync the main board is snapshotted ({@code O(teams + entries)}); when nothing changed, no board is
 * touched. Changes are applied as diffs to every personal board, and new boards get a full copy. Objectives of
 * the main board are not mirrored (no module displays main-board objectives).
 */
final class TeamMirror {

    private record Props(Component displayName, Component prefix, Component suffix, TextColor color, boolean friendlyFire,
                         boolean seeInvisibles, Team.OptionStatus nameTags, Team.OptionStatus deathMessages,
                         Team.OptionStatus collision) {
        static Props of(Team t) {
            return new Props(t.displayName(), t.prefix(), t.suffix(), t.hasColor() ? t.color() : null, t.allowFriendlyFire(),
                    t.canSeeFriendlyInvisibles(), t.getOption(Team.Option.NAME_TAG_VISIBILITY), t.getOption(Team.Option.DEATH_MESSAGE_VISIBILITY),
                    t.getOption(Team.Option.COLLISION_RULE));
        }

        void apply(Team t) {
            t.displayName(displayName);
            t.prefix(prefix);
            t.suffix(suffix);
            if (color instanceof net.kyori.adventure.text.format.NamedTextColor named) t.color(named);
            else if (color == null && t.hasColor()) t.color(null);
            t.setAllowFriendlyFire(friendlyFire);
            t.setCanSeeFriendlyInvisibles(seeInvisibles);
            t.setOption(Team.Option.NAME_TAG_VISIBILITY, nameTags);
            t.setOption(Team.Option.DEATH_MESSAGE_VISIBILITY, deathMessages);
            t.setOption(Team.Option.COLLISION_RULE, collision);
        }
    }

    private record Snap(Props props, Set<String> entries) {
    }

    private Map<String, Snap> last = Map.of();

    /** Snapshot of the main board's teams. */
    private static Map<String, Snap> snapshot(Scoreboard main) {
        Map<String, Snap> out = new HashMap<>();
        for (Team t : main.getTeams()) out.put(t.getName(), new Snap(Props.of(t), Set.copyOf(t.getEntries())));
        return out;
    }

    /** Copies every team of the main board onto a fresh personal board. */
    void copyAll(Scoreboard main, Scoreboard board) {
        if (last.isEmpty()) last = snapshot(main);
        for (Map.Entry<String, Snap> e : last.entrySet()) {
            Team t = board.getTeam(e.getKey());
            if (t == null) t = board.registerNewTeam(e.getKey());
            e.getValue().props().apply(t);
            if (!e.getValue().entries().isEmpty()) t.addEntries(e.getValue().entries());
        }
    }

    /** Applies main-board changes since the last sync to every personal board. */
    void sync(Scoreboard main, Collection<Scoreboard> boards) {
        Map<String, Snap> now = snapshot(main);
        if (now.equals(last)) return;
        Map<String, Snap> before = last;
        last = now;
        if (boards.isEmpty()) return;
        for (Scoreboard b : boards) {
            for (Map.Entry<String, Snap> e : before.entrySet()) {
                if (!now.containsKey(e.getKey())) {
                    Team t = b.getTeam(e.getKey());
                    if (t != null) t.unregister();
                }
            }
            for (Map.Entry<String, Snap> e : now.entrySet()) {
                Snap old = before.get(e.getKey());
                Snap cur = e.getValue();
                if (cur.equals(old)) continue;
                Team t = b.getTeam(e.getKey());
                if (t == null) t = b.registerNewTeam(e.getKey());
                if (old == null || !Objects.equals(old.props(), cur.props())) cur.props().apply(t);
                Set<String> had = old == null ? Set.of() : old.entries();
                List<String> removed = had.stream().filter(s -> !cur.entries().contains(s)).toList();
                if (!removed.isEmpty()) t.removeEntries(removed);
                Set<String> added = new HashSet<>(cur.entries());
                added.removeAll(had);
                if (!added.isEmpty()) t.addEntries(added);
            }
        }
    }

    void forget() {
        last = Map.of();
    }
}
