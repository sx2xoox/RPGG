package gg.resona.economy.bank;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * SQL for storage ({@code resona_eco_bank_items}, {@code resona_eco_bank_pages}) and the account gold vault
 * ({@code resona_eco_vault}, {@code resona_eco_vault_audit}). Every write is conditional on the row version (or on the
 * balance), so a stale view can never overwrite or double-withdraw anything.
 */
public final class BankRepository {

    /** A stored stack. */
    public record Row(long id, int page, int slot, byte[] item, String defId, int version) {
    }

    /** A stack to write. */
    public record NewRow(int page, int slot, byte[] item, String defId) {
    }

    /** One vault history entry. */
    public record AuditEntry(long characterId, long delta, long balanceAfter, String reason, long at) {
    }

    public int pages(Connection c, String owner) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT pages FROM resona_eco_bank_pages WHERE owner = ?")) {
            ps.setString(1, owner);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    /** Sets the unlocked page count if it is still {@code expected} (0 = no row yet). */
    public boolean setPages(Connection c, String owner, int expected, int pages) throws SQLException {
        if (expected <= 0) {
            if (pages(c, owner) > 0) return false;
            try (PreparedStatement ps = c.prepareStatement("INSERT INTO resona_eco_bank_pages (owner, pages) VALUES (?, ?)")) {
                ps.setString(1, owner);
                ps.setInt(2, pages);
                return ps.executeUpdate() == 1;
            }
        }
        try (PreparedStatement ps = c.prepareStatement("UPDATE resona_eco_bank_pages SET pages = ? WHERE owner = ? AND pages = ?")) {
            ps.setInt(1, pages);
            ps.setString(2, owner);
            ps.setInt(3, expected);
            return ps.executeUpdate() == 1;
        }
    }

    public List<Row> load(Connection c, String owner) throws SQLException {
        List<Row> out = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT id, page, slot, item, item_def, version FROM resona_eco_bank_items WHERE owner = ? ORDER BY page, slot")) {
            ps.setString(1, owner);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) out.add(new Row(rs.getLong(1), rs.getInt(2), rs.getInt(3), rs.getBytes(4), rs.getString(5), rs.getInt(6)));
            }
        }
        return out;
    }

    /** Inserts a stack into an empty slot; the unique index rejects an occupied one. */
    public Row insert(Connection c, String owner, NewRow r, long now) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO resona_eco_bank_items (owner, page, slot, item, item_def, version, updated_at) VALUES (?, ?, ?, ?, ?, 0, ?)",
                Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, owner);
            ps.setInt(2, r.page());
            ps.setInt(3, r.slot());
            ps.setBytes(4, r.item());
            ps.setString(5, r.defId());
            ps.setLong(6, now);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (!keys.next()) throw new SQLException("no generated key for bank item");
                return new Row(keys.getLong(1), r.page(), r.slot(), r.item(), r.defId(), 0);
            }
        }
    }

    /** Replaces a stack's bytes if its version is unchanged; the new row or null. */
    public Row update(Connection c, String owner, Row old, byte[] item, long now) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "UPDATE resona_eco_bank_items SET item = ?, version = version + 1, updated_at = ? WHERE id = ? AND owner = ? AND version = ?")) {
            ps.setBytes(1, item);
            ps.setLong(2, now);
            ps.setLong(3, old.id());
            ps.setString(4, owner);
            ps.setInt(5, old.version());
            if (ps.executeUpdate() != 1) return null;
        }
        return new Row(old.id(), old.page(), old.slot(), item, old.defId(), old.version() + 1);
    }

    /** Removes a stack if its version is unchanged. */
    public boolean delete(Connection c, String owner, Row old) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("DELETE FROM resona_eco_bank_items WHERE id = ? AND owner = ? AND version = ?")) {
            ps.setLong(1, old.id());
            ps.setString(2, owner);
            ps.setInt(3, old.version());
            return ps.executeUpdate() == 1;
        }
    }

    /**
     * Replaces the whole storage (sorting): every old row must still be present at its version, else nothing changes.
     * Returns the new rows or null.
     */
    public List<Row> rewrite(Connection c, String owner, List<Row> old, List<NewRow> fresh, long now) throws SQLException {
        int count;
        try (PreparedStatement ps = c.prepareStatement("SELECT COUNT(*) FROM resona_eco_bank_items WHERE owner = ?")) {
            ps.setString(1, owner);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                count = rs.getInt(1);
            }
        }
        if (count != old.size()) {
            c.rollback();
            return null;
        }
        for (Row r : old) {
            if (!delete(c, owner, r)) {
                c.rollback();
                return null;
            }
        }
        List<Row> out = new ArrayList<>();
        for (NewRow r : fresh) out.add(insert(c, owner, r, now));
        return out;
    }

    // ------------------------------------------------------------------ vault

    public long vault(Connection c, UUID account) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT balance FROM resona_eco_vault WHERE account = ?")) {
            ps.setString(1, account.toString());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong(1) : 0;
            }
        }
    }

    /** Adds gold if the result stays within {@code max}; the new balance or -1. */
    public long vaultDeposit(Connection c, UUID account, long amount, long max) throws SQLException {
        long cur = vault(c, account);
        if (amount <= 0 || cur > max - amount) return -1;
        try (PreparedStatement ps = c.prepareStatement("UPDATE resona_eco_vault SET balance = balance + ? WHERE account = ? AND balance = ?")) {
            ps.setLong(1, amount);
            ps.setString(2, account.toString());
            ps.setLong(3, cur);
            if (ps.executeUpdate() == 1) return cur + amount;
        }
        if (cur != 0) return -1;
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO resona_eco_vault (account, balance) VALUES (?, ?)")) {
            ps.setString(1, account.toString());
            ps.setLong(2, amount);
            ps.executeUpdate();
        }
        return amount;
    }

    /** Takes gold if the balance covers it; the new balance or -1. */
    public long vaultWithdraw(Connection c, UUID account, long amount) throws SQLException {
        if (amount <= 0) return -1;
        try (PreparedStatement ps = c.prepareStatement("UPDATE resona_eco_vault SET balance = balance - ? WHERE account = ? AND balance >= ?")) {
            ps.setLong(1, amount);
            ps.setString(2, account.toString());
            ps.setLong(3, amount);
            if (ps.executeUpdate() != 1) return -1;
        }
        return vault(c, account);
    }

    public void audit(Connection c, UUID account, long characterId, long delta, long after, String reason, long now) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO resona_eco_vault_audit (account, character_id, delta, balance_after, reason, at) VALUES (?, ?, ?, ?, ?, ?)")) {
            ps.setString(1, account.toString());
            ps.setLong(2, characterId);
            ps.setLong(3, delta);
            ps.setLong(4, after);
            ps.setString(5, reason);
            ps.setLong(6, now);
            ps.executeUpdate();
        }
    }

    public List<AuditEntry> history(Connection c, UUID account, int limit) throws SQLException {
        List<AuditEntry> out = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT character_id, delta, balance_after, reason, at FROM resona_eco_vault_audit WHERE account = ? ORDER BY id DESC LIMIT ?")) {
            ps.setString(1, account.toString());
            ps.setInt(2, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) out.add(new AuditEntry(rs.getLong(1), rs.getLong(2), rs.getLong(3), rs.getString(4), rs.getLong(5)));
            }
        }
        return out;
    }

    public int purgeAudit(Connection c, long before) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("DELETE FROM resona_eco_vault_audit WHERE at < ?")) {
            ps.setLong(1, before);
            return ps.executeUpdate();
        }
    }
}
