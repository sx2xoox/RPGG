package gg.resona.economy;

import java.util.List;

/**
 * DDL of the economy tables ({@code Database.migrate("economy", STEPS)}). Steps are append-only: never edit a released
 * step, add a new one.
 *
 * <ul>
 *   <li>{@code resona_eco_mail} / {@code resona_eco_mail_items}: account mailboxes, attachments claimed once.</li>
 *   <li>{@code resona_eco_bank_items}: stored stacks, owner {@code c:<character id>} or {@code a:<account uuid>};
 *       a unique (owner, page, slot) index makes two stacks in one slot impossible.</li>
 *   <li>{@code resona_eco_bank_pages}: unlocked pages per owner.</li>
 *   <li>{@code resona_eco_vault} / {@code resona_eco_vault_audit}: account gold vault and its history.</li>
 *   <li>{@code resona_eco_listings}: market listings (state ACTIVE → SOLD | CANCELLED | EXPIRED).</li>
 *   <li>{@code resona_eco_sales}: completed sales for price history.</li>
 * </ul>
 */
public final class EconomySchema {

    private EconomySchema() {
    }

    public static final List<String> STEPS = List.of(
            """
            CREATE TABLE IF NOT EXISTS resona_eco_mail (
              id {AUTO_ID},
              recipient VARCHAR(36) NOT NULL,
              sender VARCHAR(36),
              sender_name VARCHAR(64) NOT NULL,
              kind VARCHAR(16) NOT NULL,
              subject VARCHAR(512) NOT NULL,
              body VARCHAR(2048) NOT NULL,
              currency VARCHAR(16),
              amount BIGINT NOT NULL DEFAULT 0,
              currency_claimed INT NOT NULL DEFAULT 0,
              created_at BIGINT NOT NULL,
              deliver_at BIGINT NOT NULL,
              expires_at BIGINT NOT NULL,
              read_at BIGINT NOT NULL DEFAULT 0,
              deleted INT NOT NULL DEFAULT 0
            );
            CREATE INDEX idx_eco_mail_recipient ON resona_eco_mail(recipient, deleted, deliver_at);
            CREATE INDEX idx_eco_mail_expiry ON resona_eco_mail(deleted, expires_at);
            CREATE TABLE IF NOT EXISTS resona_eco_mail_items (
              id {AUTO_ID},
              mail_id BIGINT NOT NULL,
              idx INT NOT NULL,
              item {BLOB} NOT NULL,
              claimed INT NOT NULL DEFAULT 0
            );
            CREATE INDEX idx_eco_mail_items_mail ON resona_eco_mail_items(mail_id, claimed);
            CREATE TABLE IF NOT EXISTS resona_eco_bank_items (
              id {AUTO_ID},
              owner VARCHAR(48) NOT NULL,
              page INT NOT NULL,
              slot INT NOT NULL,
              item {BLOB} NOT NULL,
              item_def VARCHAR(64),
              version INT NOT NULL DEFAULT 0,
              updated_at BIGINT NOT NULL
            );
            CREATE UNIQUE INDEX ux_eco_bank_slot ON resona_eco_bank_items(owner, page, slot);
            CREATE TABLE IF NOT EXISTS resona_eco_bank_pages (
              owner VARCHAR(48) PRIMARY KEY,
              pages INT NOT NULL
            );
            CREATE TABLE IF NOT EXISTS resona_eco_vault (
              account VARCHAR(36) PRIMARY KEY,
              balance BIGINT NOT NULL
            );
            CREATE TABLE IF NOT EXISTS resona_eco_vault_audit (
              id {AUTO_ID},
              account VARCHAR(36) NOT NULL,
              character_id BIGINT NOT NULL,
              delta BIGINT NOT NULL,
              balance_after BIGINT NOT NULL,
              reason VARCHAR(32) NOT NULL,
              at BIGINT NOT NULL
            );
            CREATE INDEX idx_eco_vault_audit ON resona_eco_vault_audit(account, at);
            CREATE TABLE IF NOT EXISTS resona_eco_listings (
              id {AUTO_ID},
              seller VARCHAR(36) NOT NULL,
              seller_char BIGINT NOT NULL,
              seller_name VARCHAR(32) NOT NULL,
              item {BLOB} NOT NULL,
              item_def VARCHAR(64) NOT NULL,
              rarity INT NOT NULL,
              ilvl INT NOT NULL,
              req_level INT NOT NULL,
              amount INT NOT NULL,
              price BIGINT NOT NULL,
              fee BIGINT NOT NULL,
              created_at BIGINT NOT NULL,
              expires_at BIGINT NOT NULL,
              state VARCHAR(12) NOT NULL,
              buyer VARCHAR(36),
              closed_at BIGINT NOT NULL DEFAULT 0
            );
            CREATE INDEX idx_eco_listings_state ON resona_eco_listings(state, expires_at);
            CREATE INDEX idx_eco_listings_seller ON resona_eco_listings(seller_char, state);
            CREATE TABLE IF NOT EXISTS resona_eco_sales (
              id {AUTO_ID},
              item_def VARCHAR(64) NOT NULL,
              rarity INT NOT NULL,
              unit_price BIGINT NOT NULL,
              amount INT NOT NULL,
              sold_at BIGINT NOT NULL
            );
            CREATE INDEX idx_eco_sales_def ON resona_eco_sales(item_def, rarity, sold_at)
            """
    );
}
