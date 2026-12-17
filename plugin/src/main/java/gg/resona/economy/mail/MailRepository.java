package gg.resona.economy.mail;

import gg.resona.core.economy.Currency;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * SQL of {@code resona_eco_mail} and {@code resona_eco_mail_items}. Every method runs on the DB thread inside the
 * caller's transaction. Claims are conditional updates ({@code claimed = 0 → 1}) so an attachment can be taken out
 * exactly once, however many clicks or servers race for it.
 */
public final class MailRepository {

    /** Mail kinds; {@link #PLAYER} mail is returned to the sender on expiry. */
    public enum Kind { SYSTEM, PLAYER, MARKET, RETURNED, OVERFLOW, ADMIN }

    public record Attachment(long id, int index, byte[] item) {
    }

    /** A delivered mail with its unclaimed attachments. */
    public record Mail(long id, UUID recipient, UUID sender, String senderName, Kind kind, String subject, String body,
                       Currency currency, long amount, boolean currencyClaimed, long createdAt, long deliverAt, long expiresAt,
                       long readAt, List<Attachment> attachments) {

        public boolean unread() {
            return readAt == 0;
        }

        public boolean hasCurrency() {
            return currency != null && amount > 0 && !currencyClaimed;
        }

        /** Anything left to take. */
        public boolean hasContent() {
            return hasCurrency() || !attachments.isEmpty();
        }
    }

    /** A mail to insert. Texts are MiniMessage for system kinds and plain text for {@link Kind#PLAYER}. */
    public record Draft(UUID recipient, UUID sender, String senderName, Kind kind, String subject, String body, Currency currency,
                        long amount, long deliverAt, long expiresAt, List<byte[]> items) {
    }

    public long insert(Connection c, Draft d) throws SQLException {
        long id;
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO resona_eco_mail (recipient, sender, sender_name, kind, subject, body, currency, amount, currency_claimed, "
                        + "created_at, deliver_at, expires_at, read_at, deleted) VALUES (?, ?, ?, ?, ?, ?, ?, ?, 0, ?, ?, ?, 0, 0)",
                Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, d.recipient().toString());
            ps.setString(2, d.sender() == null ? null : d.sender().toString());
            ps.setString(3, cut(d.senderName(), 64));
            ps.setString(4, d.kind().name());
            ps.setString(5, cut(d.subject(), 512));
            ps.setString(6, cut(d.body(), 2048));
            ps.setString(7, d.currency() == null || d.amount() <= 0 ? null : d.currency().id());
            ps.setLong(8, d.currency() == null ? 0 : Math.max(0, d.amount()));
            ps.setLong(9, System.currentTimeMillis());
            ps.setLong(10, d.deliverAt());
            ps.setLong(11, d.expiresAt());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (!keys.next()) throw new SQLException("no generated mail id");
                id = keys.getLong(1);
            }
        }
        if (!d.items().isEmpty()) {
            try (PreparedStatement ps = c.prepareStatement("INSERT INTO resona_eco_mail_items (mail_id, idx, item, claimed) VALUES (?, ?, ?, 0)")) {
                int i = 0;
                for (byte[] item : d.items()) {
                    ps.setLong(1, id);
                    ps.setInt(2, i++);
                    ps.setBytes(3, item);
                    ps.addBatch();
                }
                ps.executeBatch();
            }
        }
        return id;
    }

    private static String cut(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max);
    }

    /** Delivered, unexpired, undeleted mail of an account, newest first, with unclaimed attachments. */
    public List<Mail> list(Connection c, UUID recipient, long now, int limit) throws SQLException {
        Map<Long, Mail> mails = new LinkedHashMap<>();
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT id, sender, sender_name, kind, subject, body, currency, amount, currency_claimed, created_at, deliver_at, expires_at, read_at "
                        + "FROM resona_eco_mail WHERE recipient = ? AND deleted = 0 AND deliver_at <= ? AND expires_at > ? "
                        + "ORDER BY deliver_at DESC, id DESC LIMIT ?")) {
            ps.setString(1, recipient.toString());
            ps.setLong(2, now);
            ps.setLong(3, now);
            ps.setInt(4, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    long id = rs.getLong(1);
                    String sender = rs.getString(2);
                    Kind kind;
                    try {
                        kind = Kind.valueOf(rs.getString(4));
                    } catch (IllegalArgumentException e) {
                        kind = Kind.SYSTEM;
                    }
                    String cur = rs.getString(7);
                    Currency currency = null;
                    if (cur != null) {
                        try {
                            currency = Currency.parse(cur);
                        } catch (IllegalArgumentException ignored) {
                        }
                    }
                    mails.put(id, new Mail(id, recipient, sender == null ? null : UUID.fromString(sender), rs.getString(3), kind,
                            rs.getString(5), rs.getString(6), currency, rs.getLong(8), rs.getInt(9) != 0, rs.getLong(10), rs.getLong(11),
                            rs.getLong(12), rs.getLong(13), new ArrayList<>()));
                }
            }
        }
        if (mails.isEmpty()) return List.of();
        Map<Long, List<Attachment>> att = attachments(c, mails.keySet());
        List<Mail> out = new ArrayList<>(mails.size());
        for (Mail m : mails.values()) {
            List<Attachment> a = att.getOrDefault(m.id(), List.of());
            out.add(new Mail(m.id(), m.recipient(), m.sender(), m.senderName(), m.kind(), m.subject(), m.body(), m.currency(), m.amount(),
                    m.currencyClaimed(), m.createdAt(), m.deliverAt(), m.expiresAt(), m.readAt(), List.copyOf(a)));
        }
        return out;
    }

    private Map<Long, List<Attachment>> attachments(Connection c, java.util.Collection<Long> ids) throws SQLException {
        Map<Long, List<Attachment>> out = new HashMap<>();
        List<Long> all = new ArrayList<>(ids);
        for (int from = 0; from < all.size(); from += 200) {
            List<Long> chunk = all.subList(from, Math.min(all.size(), from + 200));
            String in = String.join(",", java.util.Collections.nCopies(chunk.size(), "?"));
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT id, mail_id, idx, item FROM resona_eco_mail_items WHERE claimed = 0 AND mail_id IN (" + in + ") ORDER BY mail_id, idx")) {
                for (int i = 0; i < chunk.size(); i++) ps.setLong(i + 1, chunk.get(i));
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        out.computeIfAbsent(rs.getLong(2), k -> new ArrayList<>()).add(new Attachment(rs.getLong(1), rs.getInt(3), rs.getBytes(4)));
                    }
                }
            }
        }
        return out;
    }

    public int unreadCount(Connection c, UUID recipient, long now) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT COUNT(*) FROM resona_eco_mail WHERE recipient = ? AND deleted = 0 AND read_at = 0 AND deliver_at <= ? AND expires_at > ?")) {
            ps.setString(1, recipient.toString());
            ps.setLong(2, now);
            ps.setLong(3, now);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    public void markRead(Connection c, UUID recipient, long mailId, long now) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("UPDATE resona_eco_mail SET read_at = ? WHERE id = ? AND recipient = ? AND read_at = 0")) {
            ps.setLong(1, now);
            ps.setLong(2, mailId);
            ps.setString(3, recipient.toString());
            ps.executeUpdate();
        }
    }

    /** True when the mail belongs to the account and can still be claimed. */
    private boolean claimable(Connection c, UUID recipient, long mailId, long now) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT 1 FROM resona_eco_mail WHERE id = ? AND recipient = ? AND deleted = 0 AND deliver_at <= ? AND expires_at > ?")) {
            ps.setLong(1, mailId);
            ps.setString(2, recipient.toString());
            ps.setLong(3, now);
            ps.setLong(4, now);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    /** Unclaimed attachment ids of a mail, in attachment order. */
    public List<Long> attachmentIds(Connection c, long mailId) throws SQLException {
        List<Long> out = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT id FROM resona_eco_mail_items WHERE mail_id = ? AND claimed = 0 ORDER BY idx, id")) {
            ps.setLong(1, mailId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) out.add(rs.getLong(1));
            }
        }
        return out;
    }

    /** Claims one attachment; its bytes, or null when it was already taken or is not the account's. */
    public byte[] claimItem(Connection c, UUID recipient, long mailId, long attachmentId, long now) throws SQLException {
        if (!claimable(c, recipient, mailId, now)) return null;
        byte[] bytes;
        try (PreparedStatement ps = c.prepareStatement("SELECT item FROM resona_eco_mail_items WHERE id = ? AND mail_id = ? AND claimed = 0")) {
            ps.setLong(1, attachmentId);
            ps.setLong(2, mailId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                bytes = rs.getBytes(1);
            }
        }
        try (PreparedStatement ps = c.prepareStatement("UPDATE resona_eco_mail_items SET claimed = 1 WHERE id = ? AND claimed = 0")) {
            ps.setLong(1, attachmentId);
            if (ps.executeUpdate() != 1) return null;
        }
        markRead(c, recipient, mailId, now);
        return bytes;
    }

    /**
     * Claims the currency of a mail; {currency ordinal, amount, earned} or null. {@code earned} is 0 for
     * {@link Kind#RETURNED} mail (the sender's own gold coming back), 1 otherwise.
     */
    public long[] claimCurrency(Connection c, UUID recipient, long mailId, long now) throws SQLException {
        if (!claimable(c, recipient, mailId, now)) return null;
        String cur;
        long amount;
        boolean returned;
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT currency, amount, kind FROM resona_eco_mail WHERE id = ? AND currency_claimed = 0 AND amount > 0 AND currency IS NOT NULL")) {
            ps.setLong(1, mailId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                cur = rs.getString(1);
                amount = rs.getLong(2);
                returned = Kind.RETURNED.name().equals(rs.getString(3));
            }
        }
        Currency currency;
        try {
            currency = Currency.parse(cur);
        } catch (IllegalArgumentException e) {
            return null;
        }
        try (PreparedStatement ps = c.prepareStatement("UPDATE resona_eco_mail SET currency_claimed = 1 WHERE id = ? AND currency_claimed = 0")) {
            ps.setLong(1, mailId);
            if (ps.executeUpdate() != 1) return null;
        }
        markRead(c, recipient, mailId, now);
        return new long[]{currency.ordinal(), amount, returned ? 0 : 1};
    }

    /** Deletes a mail that has nothing left to claim. */
    public boolean deleteEmpty(Connection c, UUID recipient, long mailId) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT COUNT(*) FROM resona_eco_mail_items WHERE mail_id = ? AND claimed = 0")) {
            ps.setLong(1, mailId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next() && rs.getInt(1) > 0) return false;
            }
        }
        try (PreparedStatement ps = c.prepareStatement(
                "UPDATE resona_eco_mail SET deleted = 1 WHERE id = ? AND recipient = ? AND deleted = 0 AND (amount = 0 OR currency_claimed = 1)")) {
            ps.setLong(1, mailId);
            ps.setString(2, recipient.toString());
            if (ps.executeUpdate() != 1) return false;
        }
        deleteItems(c, mailId);
        return true;
    }

    private void deleteItems(Connection c, long mailId) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("DELETE FROM resona_eco_mail_items WHERE mail_id = ?")) {
            ps.setLong(1, mailId);
            ps.executeUpdate();
        }
    }

    /** An expired mail as seen by the cleanup job. */
    public record Expired(long id, UUID recipient, UUID sender, String senderName, Kind kind, String subject, Currency currency,
                          long amount, int items) {
    }

    public List<Expired> expired(Connection c, long now, int limit) throws SQLException {
        List<Expired> out = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT m.id, m.recipient, m.sender, m.sender_name, m.kind, m.subject, m.currency, m.amount, m.currency_claimed, "
                        + "(SELECT COUNT(*) FROM resona_eco_mail_items i WHERE i.mail_id = m.id AND i.claimed = 0) "
                        + "FROM resona_eco_mail m WHERE m.deleted = 0 AND m.expires_at <= ? ORDER BY m.expires_at LIMIT ?")) {
            ps.setLong(1, now);
            ps.setInt(2, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Kind kind;
                    try {
                        kind = Kind.valueOf(rs.getString(5));
                    } catch (IllegalArgumentException e) {
                        kind = Kind.SYSTEM;
                    }
                    Currency cur = null;
                    String cs = rs.getString(7);
                    if (cs != null && rs.getInt(9) == 0) {
                        try {
                            cur = Currency.parse(cs);
                        } catch (IllegalArgumentException ignored) {
                        }
                    }
                    String sender = rs.getString(3);
                    out.add(new Expired(rs.getLong(1), UUID.fromString(rs.getString(2)), sender == null ? null : UUID.fromString(sender),
                            rs.getString(4), kind, rs.getString(6), cur, cur == null ? 0 : rs.getLong(8), rs.getInt(10)));
                }
            }
        }
        return out;
    }

    /**
     * Ends an expired mail: player mail with something left goes back to its sender as a {@link Kind#RETURNED} mail
     * (attachments move over); everything else is deleted. Returns the id of the returned mail or 0.
     */
    public long expire(Connection c, Expired e, Draft returned) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("UPDATE resona_eco_mail SET deleted = 2 WHERE id = ? AND deleted = 0")) {
            ps.setLong(1, e.id());
            if (ps.executeUpdate() != 1) return 0;
        }
        if (returned == null) {
            deleteItems(c, e.id());
            return 0;
        }
        long id = insert(c, returned);
        try (PreparedStatement ps = c.prepareStatement("UPDATE resona_eco_mail_items SET mail_id = ? WHERE mail_id = ? AND claimed = 0")) {
            ps.setLong(1, id);
            ps.setLong(2, e.id());
            ps.executeUpdate();
        }
        deleteItems(c, e.id());
        return id;
    }

    /** Physically removes deleted/expired mail rows older than the cut-off (housekeeping). */
    public int purge(Connection c, long before) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("DELETE FROM resona_eco_mail WHERE deleted <> 0 AND expires_at < ?")) {
            ps.setLong(1, before);
            return ps.executeUpdate();
        }
    }

    /** Account uuid and current name for a (case-insensitive) player name, or null. */
    public static String[] findAccount(Connection c, String name) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT uuid, name FROM resona_accounts WHERE LOWER(name) = LOWER(?) ORDER BY last_login DESC LIMIT 1")) {
            ps.setString(1, name);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? new String[]{rs.getString(1), rs.getString(2)} : null;
            }
        }
    }
}
