package gg.resona.economy.market;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** SQL for {@code resona_eco_listings} and {@code resona_eco_sales}. */
public final class MarketRepository {

    /** A listing row (state-independent). */
    public record Row(long id, UUID seller, long sellerChar, String sellerName, byte[] item, String defId, int rarity, int itemLevel,
                      int requiredLevel, int amount, long price, long fee, long createdAt, long expiresAt, ListingState state) {
    }

    /** A sale for the price history. */
    public record Sale(String defId, int rarity, long unitPrice, long soldAt) {
    }

    private static final String COLUMNS = "id, seller, seller_char, seller_name, item, item_def, rarity, ilvl, req_level, amount, price, fee, "
            + "created_at, expires_at, state";

    public long insert(Connection c, Row r) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO resona_eco_listings (seller, seller_char, seller_name, item, item_def, rarity, ilvl, req_level, amount, price, fee, "
                        + "created_at, expires_at, state, closed_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 0)",
                Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, r.seller().toString());
            ps.setLong(2, r.sellerChar());
            ps.setString(3, r.sellerName());
            ps.setBytes(4, r.item());
            ps.setString(5, r.defId());
            ps.setInt(6, r.rarity());
            ps.setInt(7, r.itemLevel());
            ps.setInt(8, r.requiredLevel());
            ps.setInt(9, r.amount());
            ps.setLong(10, r.price());
            ps.setLong(11, r.fee());
            ps.setLong(12, r.createdAt());
            ps.setLong(13, r.expiresAt());
            ps.setString(14, ListingState.ACTIVE.name());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (!keys.next()) throw new SQLException("no generated key for listing");
                return keys.getLong(1);
            }
        }
    }

    private static Row read(ResultSet rs) throws SQLException {
        return new Row(rs.getLong(1), UUID.fromString(rs.getString(2)), rs.getLong(3), rs.getString(4), rs.getBytes(5), rs.getString(6),
                rs.getInt(7), rs.getInt(8), rs.getInt(9), rs.getInt(10), rs.getLong(11), rs.getLong(12), rs.getLong(13), rs.getLong(14),
                ListingState.parse(rs.getString(15)));
    }

    public List<Row> active(Connection c) throws SQLException {
        List<Row> out = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement("SELECT " + COLUMNS + " FROM resona_eco_listings WHERE state = ? ORDER BY id")) {
            ps.setString(1, ListingState.ACTIVE.name());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) out.add(read(rs));
            }
        }
        return out;
    }

    public Row find(Connection c, long id) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT " + COLUMNS + " FROM resona_eco_listings WHERE id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? read(rs) : null;
            }
        }
    }

    /**
     * Moves an ACTIVE listing to a terminal state. Exactly one of concurrent buy / cancel / expire wins; the others get
     * false. {@code price} guards against buying a listing whose price is not the one the buyer saw.
     */
    public boolean close(Connection c, long id, ListingState to, UUID buyer, long price, long now) throws SQLException {
        ListingState.ACTIVE.to(to);
        String sql = "UPDATE resona_eco_listings SET state = ?, buyer = ?, closed_at = ? WHERE id = ? AND state = ?"
                + (price > 0 ? " AND price = ?" : "");
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, to.name());
            ps.setString(2, buyer == null ? null : buyer.toString());
            ps.setLong(3, now);
            ps.setLong(4, id);
            ps.setString(5, ListingState.ACTIVE.name());
            if (price > 0) ps.setLong(6, price);
            return ps.executeUpdate() == 1;
        }
    }

    public void sale(Connection c, String defId, int rarity, long unitPrice, int amount, long now) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO resona_eco_sales (item_def, rarity, unit_price, amount, sold_at) VALUES (?, ?, ?, ?, ?)")) {
            ps.setString(1, defId);
            ps.setInt(2, rarity);
            ps.setLong(3, unitPrice);
            ps.setInt(4, amount);
            ps.setLong(5, now);
            ps.executeUpdate();
        }
    }

    /** Sales since {@code since}, oldest first. */
    public List<Sale> sales(Connection c, long since) throws SQLException {
        List<Sale> out = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT item_def, rarity, unit_price, sold_at FROM resona_eco_sales WHERE sold_at >= ? ORDER BY sold_at, id")) {
            ps.setLong(1, since);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) out.add(new Sale(rs.getString(1), rs.getInt(2), rs.getLong(3), rs.getLong(4)));
            }
        }
        return out;
    }

    /** Housekeeping: closed listings and old sales. */
    public int purge(Connection c, long closedBefore, long salesBefore) throws SQLException {
        int n;
        try (PreparedStatement ps = c.prepareStatement("DELETE FROM resona_eco_listings WHERE state <> ? AND closed_at > 0 AND closed_at < ?")) {
            ps.setString(1, ListingState.ACTIVE.name());
            ps.setLong(2, closedBefore);
            n = ps.executeUpdate();
        }
        try (PreparedStatement ps = c.prepareStatement("DELETE FROM resona_eco_sales WHERE sold_at < ?")) {
            ps.setLong(1, salesBefore);
            n += ps.executeUpdate();
        }
        return n;
    }
}
