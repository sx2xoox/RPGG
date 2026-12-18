package gg.resona.activity.fishing;

import gg.resona.ResonaPlugin;
import org.bukkit.Bukkit;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Tournament results of anglers who were not on the character that fished when the tournament ended (logged out,
 * switched character, or the server settled it on shutdown). One row per result in {@code activity_pending}; the
 * row is deleted in the same transaction that reads it, so a result is paid at most once
 * (docs/modules/diversity_activities.md §2, §10).
 */
public final class PendingResults {

    /** Migration step appended after the leaderboard steps of the {@code activity} module. */
    public static final String STEP = """
            CREATE TABLE IF NOT EXISTS activity_pending (
                holder VARCHAR(40) NOT NULL,
                character_id BIGINT NOT NULL,
                tournament VARCHAR(96) NOT NULL,
                place INT NOT NULL,
                score DOUBLE NOT NULL,
                catches INT NOT NULL,
                at BIGINT NOT NULL,
                PRIMARY KEY (holder, character_id, tournament, at)
            )""";

    /** One stored result. */
    public record Result(String tournament, int place, double score, int catches, long at) {
    }

    private final ResonaPlugin plugin;

    public PendingResults(ResonaPlugin plugin) {
        this.plugin = plugin;
    }

    /** Stores a result (async). Safe to call during shutdown: the database drains its queue before closing. */
    public void store(UUID player, long character, Result r) {
        plugin.database().transaction(c -> {
            try (PreparedStatement ins = c.prepareStatement("INSERT INTO activity_pending "
                    + "(holder, character_id, tournament, place, score, catches, at) VALUES (?, ?, ?, ?, ?, ?, ?)")) {
                ins.setString(1, player.toString());
                ins.setLong(2, character);
                ins.setString(3, r.tournament());
                ins.setInt(4, r.place());
                ins.setDouble(5, r.score());
                ins.setInt(6, r.catches());
                ins.setLong(7, r.at());
                ins.executeUpdate();
            }
            return null;
        }).whenComplete((v, err) -> {
            if (err != null) plugin.getLogger().warning("Activity: could not store tournament result for " + player + ": " + err);
        });
    }

    /** Reads and deletes the results of a character; {@code done} runs on the main thread (not called when empty). */
    public void claim(UUID player, long character, Consumer<List<Result>> done) {
        plugin.database().transaction(c -> {
            List<Result> out = new ArrayList<>();
            try (PreparedStatement q = c.prepareStatement("SELECT tournament, place, score, catches, at FROM activity_pending "
                    + "WHERE holder = ? AND character_id = ? ORDER BY at")) {
                q.setString(1, player.toString());
                q.setLong(2, character);
                try (ResultSet rs = q.executeQuery()) {
                    while (rs.next()) out.add(new Result(rs.getString(1), rs.getInt(2), rs.getDouble(3), rs.getInt(4), rs.getLong(5)));
                }
            }
            if (!out.isEmpty()) {
                try (PreparedStatement d = c.prepareStatement("DELETE FROM activity_pending WHERE holder = ? AND character_id = ?")) {
                    d.setString(1, player.toString());
                    d.setLong(2, character);
                    d.executeUpdate();
                }
            }
            return out;
        }).whenComplete((list, err) -> {
            if (err != null) {
                plugin.getLogger().warning("Activity: could not read tournament results for " + player + ": " + err);
                return;
            }
            if (list.isEmpty() || !plugin.isEnabled()) return;
            Bukkit.getScheduler().runTask(plugin, () -> done.accept(list));
        });
    }
}
