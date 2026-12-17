package gg.resona.economy;

import gg.resona.profile.DataKey;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Persistent player data owned by the economy module. Plain Gson POJOs (see {@link DataKey} rules). */
public final class EconomyData {
    private EconomyData() {
    }

    /** {@code economy.purchases}: vendor purchase counters per character, keyed {@code <shop>/<entry>}. */
    public static final DataKey<Purchases> PURCHASES = DataKey.character("economy.purchases", Purchases.class, Purchases::new);
    /** {@code economy.buyback}: the character's most recent vendor sales (newest first). */
    public static final DataKey<Buyback> BUYBACK = DataKey.character("economy.buyback", Buyback.class, Buyback::new);
    /** {@code economy.prefs}: account-wide UI preferences. */
    public static final DataKey<Prefs> PREFS = DataKey.account("economy.prefs", Prefs.class, Prefs::new);

    public static final class Purchases {
        public Map<String, Counter> counters = new HashMap<>();
    }

    public static final class Counter {
        /** Period number from {@link gg.resona.economy.shop.ResetClock} when {@link #count} was recorded. */
        public long period;
        public int count;

        public Counter() {
        }

        public Counter(long period, int count) {
            this.period = period;
            this.count = count;
        }
    }

    public static final class Buyback {
        public List<Sold> items = new ArrayList<>();
        /**
         * Stacks recently bought back (newest first; {@link Sold#soldAt} = buyback time). Selling one of them again pays
         * the gold but does not count as an earning or a vendor sale, so a sell / buy back loop cannot farm
         * {@code CURRENCY_EARN} / {@code SHOP_SELL} progress.
         */
        public List<Sold> rebought = new ArrayList<>();
    }

    public static final class Sold {
        /** Base64 of {@code ItemStack.serializeAsBytes()}. */
        public String item;
        /** Gold paid to the player for the whole stack; the repurchase price. */
        public long gold;
        public long soldAt;
        /** Random id so a click on a stale menu cannot buy back a different entry. */
        public String token;
    }

    public static final class Prefs {
        /** Junk sale includes common / uncommon gear. */
        public boolean junkCommon = true;
        public boolean junkUncommon = false;
        /** Market sort id. */
        public String marketSort = "price_asc";
    }
}
