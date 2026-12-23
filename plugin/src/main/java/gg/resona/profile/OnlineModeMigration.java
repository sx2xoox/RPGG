package gg.resona.profile;

import com.destroystokyo.paper.profile.PlayerProfile;
import gg.resona.data.Database;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.Bukkit;

/**
 * Moves accounts made while the server ran in offline mode onto the players' real (Mojang) UUIDs once the server
 * runs in online mode. Offline UUIDs are {@code nameUUIDFromBytes("OfflinePlayer:" + name)}, so an account whose
 * stored UUID is the offline UUID of its own name is an offline account. At startup, before any module loads its
 * caches, each such name is looked up; when it is a real account the RESONA data (account, characters, bank, mail,
 * vault, market, guild membership, friends, rift records, leaderboards) is rewritten to the new UUID in one
 * transaction. Names with no real account are left alone (they cannot join in online mode anyway). Runs on every
 * start in online mode but only finds work right after the switch; a migrated account no longer matches.
 */
public final class OnlineModeMigration {

    /** {@code table, column, prefix}: every column that holds an account UUID (prefix for keyed strings). */
    static final String[][] COLUMNS = {
            {"resona_characters", "account", ""},
            {"resona_social_guild_members", "account", ""},
            {"resona_social_mutes", "account", ""},
            {"resona_social_friend_ops", "target", ""},
            {"resona_social_friend_ops", "source", ""},
            {"adventure_map_claims", "player", ""},
            {"resona_eco_mail", "recipient", ""},
            {"resona_eco_mail", "sender", ""},
            {"resona_eco_vault", "account", ""},
            {"resona_eco_vault_audit", "account", ""},
            {"resona_eco_listings", "seller", ""},
            {"resona_eco_listings", "buyer", ""},
            {"resona_eco_bank_items", "owner", "a:"},
            {"resona_eco_bank_pages", "owner", "a:"},
            {"resona_rift_best", "account", ""},
            {"activity_leaderboard", "holder", ""},
            {"activity_pending", "holder", ""},
    };

    private OnlineModeMigration() {}

    public static UUID offlineUuid(String name) {
        return UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8));
    }

    /** True when players join with Mojang UUIDs: online mode, or behind a proxy that is in online mode. */
    public static boolean onlineUuids() {
        if (Bukkit.getOnlineMode()) return true;
        try {
            return Bukkit.getServer().getServerConfig().isProxyOnlineMode();
        } catch (Throwable t) {
            return false;
        }
    }

    public static void run(Database db, Logger log) {
        if (!onlineUuids()) return;
        try {
            Map<UUID, String> offline = db.runSync(OnlineModeMigration::offlineAccounts);
            if (offline.isEmpty()) return;
            log.info("[migration] " + offline.size() + " account(s) from offline mode; looking up their real UUIDs");
            Map<UUID, UUID> moves = new LinkedHashMap<>();
            for (Map.Entry<UUID, String> e : offline.entrySet()) {
                UUID real = lookup(e.getValue());
                if (real == null) {
                    log.info("[migration] " + e.getValue() + ": no Mojang account, left as is");
                } else if (!real.equals(e.getKey())) {
                    moves.put(e.getKey(), real);
                }
            }
            for (Map.Entry<UUID, UUID> m : moves.entrySet()) {
                String name = offline.get(m.getKey());
                String result = db.runSync(c -> move(c, m.getKey(), m.getValue()));
                log.info("[migration] " + name + " " + m.getKey() + " -> " + m.getValue() + ": " + result);
            }
        } catch (Exception ex) {
            log.log(Level.SEVERE, "[migration] offline-to-online account migration failed; nothing was lost, it retries next start", ex);
        }
    }

    static Map<UUID, String> offlineAccounts(Connection c) throws SQLException {
        Map<UUID, String> out = new LinkedHashMap<>();
        try (ResultSet table = c.getMetaData().getTables(null, null, "resona_accounts", null)) {
            if (!table.next()) return out; // the very first start: the tables come later
        }
        try (PreparedStatement ps = c.prepareStatement("SELECT uuid, name FROM resona_accounts");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                UUID id;
                try {
                    id = UUID.fromString(rs.getString(1));
                } catch (IllegalArgumentException bad) {
                    continue;
                }
                String name = rs.getString(2);
                if (name != null && id.equals(offlineUuid(name))) out.put(id, name);
            }
        }
        return out;
    }

    private static UUID lookup(String name) {
        try {
            PlayerProfile p = Bukkit.createProfile(null, name);
            if (!p.complete(false, true)) return null;
            UUID id = p.getId();
            return id == null || id.equals(offlineUuid(name)) ? null : id;
        } catch (Exception ex) {
            return null;
        }
    }

    /**
     * Rewrites {@code from} to {@code to} in one transaction. An empty account already made under {@code to} (the
     * player joined once before this ran) is replaced; one with characters is kept and the move is skipped.
     */
    static String move(Connection c, UUID from, UUID to) throws SQLException {
        String f = from.toString(), t = to.toString();
        boolean auto = c.getAutoCommit();
        c.setAutoCommit(false);
        try {
            if (exists(c, "SELECT 1 FROM resona_accounts WHERE uuid = ?", t)) {
                if (exists(c, "SELECT 1 FROM resona_characters WHERE account = ? AND deleted = 0", t)) {
                    c.rollback();
                    return "skipped, the real account already has characters";
                }
                update(c, "DELETE FROM resona_characters WHERE account = ?", t);
                update(c, "DELETE FROM resona_accounts WHERE uuid = ?", t);
            }
            update(c, "UPDATE resona_accounts SET uuid = ? WHERE uuid = ?", t, f);
            List<String> missing = new ArrayList<>();
            for (String[] col : COLUMNS) {
                try {
                    update(c, "UPDATE " + col[0] + " SET " + col[1] + " = ? WHERE " + col[1] + " = ?", col[2] + t, col[2] + f);
                } catch (SQLException ex) {
                    missing.add(col[0] + "." + col[1]);
                }
            }
            c.commit();
            return missing.isEmpty() ? "moved" : "moved (skipped " + String.join(", ", missing) + ")";
        } catch (SQLException | RuntimeException ex) {
            c.rollback();
            throw ex;
        } finally {
            c.setAutoCommit(auto);
        }
    }

    private static boolean exists(Connection c, String sql, String arg) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, arg);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    private static int update(Connection c, String sql, String... args) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            for (int i = 0; i < args.length; i++) ps.setString(i + 1, args[i]);
            return ps.executeUpdate();
        }
    }
}
