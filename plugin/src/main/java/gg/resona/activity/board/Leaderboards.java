package gg.resona.activity.board;

import gg.resona.ResonaPlugin;
import org.bukkit.Bukkit;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * Server leaderboards in one table {@code activity_leaderboard(board, holder, name, score, at)} (§10). Boards:
 * {@code race:<id>}, {@code race:<id>:open} (ms, lower is better), {@code fish:<item>} (mm), {@code arena:<season>:<mode>}
 * (rating). Writes only when a holder beats their own entry; reads are cached for 60 seconds.
 */
public final class Leaderboards {

    public static final List<String> STEPS = List.of("""
            CREATE TABLE IF NOT EXISTS activity_leaderboard (
                board VARCHAR(96) NOT NULL,
                holder VARCHAR(40) NOT NULL,
                name VARCHAR(32) NOT NULL,
                score BIGINT NOT NULL,
                at BIGINT NOT NULL,
                PRIMARY KEY (board, holder)
            )""", "CREATE INDEX activity_leaderboard_score ON activity_leaderboard (board, score)");

    public record Entry(String holder, String name, long score, long at) {
    }

    private record Cached(List<Entry> entries, long at) {
    }

    private static final long TTL = 60_000;

    private final ResonaPlugin plugin;
    private final Map<String, Cached> cache = new ConcurrentHashMap<>();

    public Leaderboards(ResonaPlugin plugin) {
        this.plugin = plugin;
    }

    /**
     * Records a score when it beats the holder's entry (or replaces it unconditionally with {@code replace}, for
     * ratings that may go down). {@code done} gets the server rank (1-based) on the main thread, or 0 when not stored.
     */
    public void submit(String board, String holder, String name, long score, boolean lowerBetter, boolean replace,
                       Consumer<Integer> done) {
        long now = System.currentTimeMillis();
        String n = name.length() > 32 ? name.substring(0, 32) : name;
        plugin.database().transaction(c -> {
            Long old = null;
            try (PreparedStatement q = c.prepareStatement("SELECT score FROM activity_leaderboard WHERE board = ? AND holder = ?")) {
                q.setString(1, board);
                q.setString(2, holder);
                try (ResultSet rs = q.executeQuery()) {
                    if (rs.next()) old = rs.getLong(1);
                }
            }
            boolean better = old == null || replace || (lowerBetter ? score < old : score > old);
            if (!better) return 0;
            if (old == null) {
                try (PreparedStatement ins = c.prepareStatement(
                        "INSERT INTO activity_leaderboard (board, holder, name, score, at) VALUES (?, ?, ?, ?, ?)")) {
                    ins.setString(1, board);
                    ins.setString(2, holder);
                    ins.setString(3, n);
                    ins.setLong(4, score);
                    ins.setLong(5, now);
                    ins.executeUpdate();
                }
            } else {
                try (PreparedStatement up = c.prepareStatement(
                        "UPDATE activity_leaderboard SET name = ?, score = ?, at = ? WHERE board = ? AND holder = ?")) {
                    up.setString(1, n);
                    up.setLong(2, score);
                    up.setLong(3, now);
                    up.setString(4, board);
                    up.setString(5, holder);
                    up.executeUpdate();
                }
            }
            try (PreparedStatement r = c.prepareStatement("SELECT COUNT(*) FROM activity_leaderboard WHERE board = ? AND score "
                    + (lowerBetter ? "<" : ">") + " ?")) {
                r.setString(1, board);
                r.setLong(2, score);
                try (ResultSet rs = r.executeQuery()) {
                    return rs.next() ? rs.getInt(1) + 1 : 1;
                }
            }
        }).whenComplete((rank, err) -> Bukkit.getScheduler().runTask(plugin, () -> {
            if (err != null) {
                plugin.getLogger().warning("Activity: leaderboard write failed for " + board + ": " + err);
                if (done != null) done.accept(0);
                return;
            }
            cache.remove(board);
            if (done != null) done.accept(rank == null ? 0 : rank);
        }));
    }

    /** Cached top entries (possibly empty while the first read is in flight; {@code ready} runs when fresh data lands). */
    public List<Entry> top(String board, int n, boolean lowerBetter, Runnable ready) {
        Cached c = cache.get(board);
        long now = System.currentTimeMillis();
        if (c != null && now - c.at() < TTL) return c.entries();
        cache.put(board, new Cached(c == null ? List.of() : c.entries(), now));
        plugin.database().async(conn -> {
            List<Entry> out = new ArrayList<>();
            try (PreparedStatement q = conn.prepareStatement("SELECT holder, name, score, at FROM activity_leaderboard WHERE board = ? ORDER BY score "
                    + (lowerBetter ? "ASC" : "DESC") + ", at ASC LIMIT " + Math.clamp(n, 1, 100))) {
                q.setString(1, board);
                try (ResultSet rs = q.executeQuery()) {
                    while (rs.next()) out.add(new Entry(rs.getString(1), rs.getString(2), rs.getLong(3), rs.getLong(4)));
                }
            }
            return out;
        }).whenComplete((list, err) -> Bukkit.getScheduler().runTask(plugin, () -> {
            if (err != null || list == null) return;
            cache.put(board, new Cached(List.copyOf(list), System.currentTimeMillis()));
            if (ready != null) ready.run();
        }));
        return c == null ? List.of() : c.entries();
    }

    /** Admin: wipes a board. */
    public void clear(String board) {
        cache.remove(board);
        plugin.database().async(c -> {
            try (PreparedStatement d = c.prepareStatement("DELETE FROM activity_leaderboard WHERE board = ?")) {
                d.setString(1, board);
                return d.executeUpdate();
            }
        });
    }
}
