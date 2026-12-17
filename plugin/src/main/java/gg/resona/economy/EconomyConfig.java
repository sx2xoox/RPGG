package gg.resona.economy;

import gg.resona.economy.shop.ResetClock;
import gg.resona.item.model.Rarity;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.time.DayOfWeek;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.logging.Logger;

/** Parsed {@code modules/economy.yml}. Immutable; replaced on reload. */
public record EconomyConfig(Access access, ResetClock clock, Shop shop, Bank bank, Mail mail, Market market) {

    public record Access(boolean bankCommand, boolean mailCommand, boolean marketCommand, boolean townOnly) {
    }

    public record Shop(long confirmGold, long confirmOther, Rarity confirmSellRarity, long confirmSellGold, int buybackSize,
                       int maxQuantity) {
    }

    /** Page layout of one storage kind; {@code pagePrices[i]} opens page {@code basePages + i + 1}. */
    public record Storage(int basePages, int maxPages, List<Long> pagePrices) {
        /** Gold price of the next page after {@code unlocked}, or -1 when no more pages can be bought. */
        public long nextPagePrice(int unlocked) {
            int idx = unlocked - basePages;
            if (unlocked >= maxPages || idx < 0 || idx >= pagePrices.size()) return -1;
            return pagePrices.get(idx);
        }
    }

    public record Bank(Storage character, Storage shared, long vaultMax, int vaultAuditDays) {
    }

    public record Mail(int expireDays, long postage, long postagePerAttachment, int maxAttachments, int playerDelayMinutes,
                       int listLimit, int cleanupMinutes) {
    }

    public record Market(double listingFee, double saleTax, int durationHours, int maxListings, long minPrice, long maxPrice,
                         int historySize, int historyDays, int expireCheckSeconds, int retentionDays) {
    }

    public static EconomyConfig load(YamlConfiguration y, Logger log) {
        Access access = new Access(y.getBoolean("access.bank-command", true), y.getBoolean("access.mail-command", true),
                y.getBoolean("access.market-command", true), y.getBoolean("access.town-only", true));

        ZoneId zone;
        try {
            zone = ZoneId.of(y.getString("reset.timezone", "Asia/Seoul"));
        } catch (Exception e) {
            log.warning("economy.yml reset.timezone invalid, using Asia/Seoul: " + e.getMessage());
            zone = ZoneId.of("Asia/Seoul");
        }
        DayOfWeek day;
        try {
            day = DayOfWeek.valueOf(y.getString("reset.weekly-day", "monday").trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            log.warning("economy.yml reset.weekly-day invalid, using monday");
            day = DayOfWeek.MONDAY;
        }
        ResetClock clock = new ResetClock(zone, Math.clamp(y.getInt("reset.daily-hour", 6), 0, 23), day);

        Rarity sellRarity = Rarity.parseOrNull(y.getString("shop.confirm-sell-rarity", "epic"));
        if (sellRarity == null) {
            log.warning("economy.yml shop.confirm-sell-rarity invalid, using epic");
            sellRarity = Rarity.EPIC;
        }
        Shop shop = new Shop(Math.max(0, y.getLong("shop.confirm-gold", 5000)), Math.max(0, y.getLong("shop.confirm-other", 1)),
                sellRarity, Math.max(0, y.getLong("shop.confirm-sell-gold", 2000)),
                Math.clamp(y.getInt("shop.buyback-size", 12), 0, 36), Math.clamp(y.getInt("shop.max-quantity", 640), 1, 6400));

        Bank bank = new Bank(storage(y.getConfigurationSection("bank.character"), 1, 6, log, "bank.character"),
                storage(y.getConfigurationSection("bank.shared"), 1, 4, log, "bank.shared"),
                Math.max(0, y.getLong("bank.vault-max", 100_000_000_000L)), Math.max(1, y.getInt("bank.vault-audit-days", 180)));

        Mail mail = new Mail(Math.clamp(y.getInt("mail.expire-days", 30), 1, 365), Math.max(0, y.getLong("mail.postage", 30)),
                Math.max(0, y.getLong("mail.postage-per-attachment", 10)), Math.clamp(y.getInt("mail.max-attachments", 5), 2, 5),
                Math.clamp(y.getInt("mail.player-delay-minutes", 0), 0, 1440), Math.clamp(y.getInt("mail.list-limit", 200), 10, 1000),
                Math.clamp(y.getInt("mail.cleanup-minutes", 10), 1, 1440));

        long minPrice = Math.max(1, y.getLong("market.min-price", 1));
        long maxPrice = Math.clamp(y.getLong("market.max-price", 100_000_000_000L), minPrice, gg.resona.core.economy.WalletService.MAX_BALANCE);
        Market market = new Market(Math.clamp(y.getDouble("market.listing-fee", 0.01), 0, 0.5),
                Math.clamp(y.getDouble("market.sale-tax", 0.07), 0, 0.9), Math.clamp(y.getInt("market.duration-hours", 48), 1, 24 * 14),
                Math.clamp(y.getInt("market.max-listings", 20), 1, 200), minPrice, maxPrice,
                Math.clamp(y.getInt("market.history-size", 20), 1, 200), Math.clamp(y.getInt("market.history-days", 60), 1, 365),
                Math.clamp(y.getInt("market.expire-check-seconds", 30), 5, 3600), Math.clamp(y.getInt("market.retention-days", 30), 1, 3650));
        return new EconomyConfig(access, clock, shop, bank, mail, market);
    }

    private static Storage storage(ConfigurationSection s, int defBase, int defMax, Logger log, String path) {
        if (s == null) return new Storage(defBase, defMax, List.of());
        int base = Math.clamp(s.getInt("base-pages", defBase), 1, 50);
        int max = Math.clamp(s.getInt("max-pages", defMax), base, 50);
        List<Long> prices = new ArrayList<>();
        for (Object o : s.getList("page-prices", List.of())) {
            if (o instanceof Number n && n.longValue() >= 0) prices.add(n.longValue());
            else log.warning("economy.yml " + path + ".page-prices: ignoring '" + o + "'");
        }
        if (prices.size() < max - base) {
            log.warning("economy.yml " + path + ": " + (max - base) + " page prices expected, " + prices.size()
                    + " given; pages without a price cannot be bought");
        }
        return new Storage(base, max, List.copyOf(prices));
    }
}
