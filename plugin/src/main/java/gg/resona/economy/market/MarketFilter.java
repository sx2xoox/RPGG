package gg.resona.economy.market;

import gg.resona.item.model.EquipSlot;
import gg.resona.item.model.ItemCategory;
import gg.resona.item.model.Rarity;

import java.util.Comparator;
import java.util.Locale;
import java.util.function.Predicate;

/**
 * Market browse filter (pure). Every field is optional: {@code null} / 0 / blank means "any".
 *
 * @param tab      category tab
 * @param classId  usable by this class (items without a class list fit every class)
 * @param slot     equipment slot
 * @param rarity   minimum rarity
 * @param minLevel lowest item level (inclusive, 0 = any)
 * @param maxLevel highest item level (inclusive, 0 = any)
 * @param query    case-insensitive part of the item name
 * @param sort     order
 */
public record MarketFilter(Tab tab, String classId, EquipSlot slot, Rarity rarity, int minLevel, int maxLevel, String query, Sort sort)
        implements Predicate<Listing> {

    /** Category tabs (market window column 0). */
    public enum Tab {
        ALL, WEAPON, ARMOR, ACCESSORY, OTHER;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        public boolean matches(ItemCategory c) {
            return switch (this) {
                case ALL -> true;
                case WEAPON -> c == ItemCategory.WEAPON;
                case ARMOR -> c == ItemCategory.ARMOR;
                case ACCESSORY -> c == ItemCategory.ACCESSORY || c == ItemCategory.RELIC;
                case OTHER -> c == null || !c.isGear();
            };
        }
    }

    /** Orders; ties go to the older listing (first come, first served). */
    public enum Sort {
        PRICE_ASC, PRICE_DESC, NEWEST, LEVEL;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        public Sort next() {
            return values()[(ordinal() + 1) % values().length];
        }

        public static Sort parse(String s) {
            if (s == null) return PRICE_ASC;
            try {
                return valueOf(s.toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                return PRICE_ASC;
            }
        }

        public Comparator<Listing> comparator() {
            Comparator<Listing> c = switch (this) {
                case PRICE_ASC -> Comparator.comparingLong(Listing::unitPrice);
                case PRICE_DESC -> Comparator.comparingLong(Listing::unitPrice).reversed();
                case NEWEST -> Comparator.comparingLong(Listing::createdAt).reversed();
                case LEVEL -> Comparator.comparingInt(Listing::itemLevel).reversed().thenComparingLong(Listing::unitPrice);
            };
            return c.thenComparingLong(Listing::createdAt).thenComparingLong(Listing::id);
        }
    }

    public static final MarketFilter NONE = new MarketFilter(Tab.ALL, null, null, null, 0, 0, null, Sort.PRICE_ASC);

    public MarketFilter {
        if (tab == null) tab = Tab.ALL;
        if (sort == null) sort = Sort.PRICE_ASC;
        if (minLevel < 0) minLevel = 0;
        if (maxLevel < 0) maxLevel = 0;
        if (minLevel > 0 && maxLevel > 0 && minLevel > maxLevel) {
            int t = minLevel;
            minLevel = maxLevel;
            maxLevel = t;
        }
        query = query == null ? null : query.strip();
        if (query != null && query.isEmpty()) query = null;
        if (classId != null && classId.isBlank()) classId = null;
    }

    @Override
    public boolean test(Listing l) {
        if (!tab.matches(l.category())) return false;
        if (classId != null && l.classes() != null && !l.classes().isEmpty() && !l.classes().contains(classId)) return false;
        if (slot != null && l.slot() != slot) return false;
        if (rarity != null && (l.rarity() == null || l.rarity().ordinal() < rarity.ordinal())) return false;
        if (minLevel > 0 && l.itemLevel() < minLevel) return false;
        if (maxLevel > 0 && l.itemLevel() > maxLevel) return false;
        if (query != null) {
            String name = l.name() == null ? "" : l.name();
            if (!normalize(name).contains(normalize(query))) return false;
        }
        return true;
    }

    /** Lower case without spaces, so "강철 검" finds "강철검". */
    static String normalize(String s) {
        StringBuilder b = new StringBuilder(s.length());
        s.toLowerCase(Locale.ROOT).codePoints().filter(cp -> !Character.isWhitespace(cp)).forEach(b::appendCodePoint);
        return b.toString();
    }

    /** True when anything besides the tab and the sort is set. */
    public boolean narrowed() {
        return classId != null || slot != null || rarity != null || minLevel > 0 || maxLevel > 0 || query != null;
    }

    public MarketFilter withTab(Tab t) {
        return new MarketFilter(t, classId, slot, rarity, minLevel, maxLevel, query, sort);
    }

    public MarketFilter withClass(String c) {
        return new MarketFilter(tab, c, slot, rarity, minLevel, maxLevel, query, sort);
    }

    public MarketFilter withSlot(EquipSlot s) {
        return new MarketFilter(tab, classId, s, rarity, minLevel, maxLevel, query, sort);
    }

    public MarketFilter withRarity(Rarity r) {
        return new MarketFilter(tab, classId, slot, r, minLevel, maxLevel, query, sort);
    }

    public MarketFilter withLevels(int min, int max) {
        return new MarketFilter(tab, classId, slot, rarity, min, max, query, sort);
    }

    public MarketFilter withQuery(String q) {
        return new MarketFilter(tab, classId, slot, rarity, minLevel, maxLevel, q, sort);
    }

    public MarketFilter withSort(Sort s) {
        return new MarketFilter(tab, classId, slot, rarity, minLevel, maxLevel, query, s);
    }

    public MarketFilter cleared() {
        return new MarketFilter(tab, null, null, null, 0, 0, null, sort);
    }

    /**
     * Parses a level range typed by a player: {@code "10-40"}, {@code "10~40"}, {@code "30"} (exactly 30),
     * {@code "30-"} (30 and above), {@code "-30"} (up to 30). Returns {min, max} (0 = open) or null.
     */
    public static int[] parseLevels(String raw) {
        if (raw == null) return null;
        String s = raw.strip().replace('~', '-').replace(" ", "");
        if (s.isEmpty()) return new int[]{0, 0};
        try {
            int dash = s.indexOf('-');
            if (dash < 0) {
                int v = Integer.parseInt(s);
                return v < 1 || v > 999 ? null : new int[]{v, v};
            }
            String a = s.substring(0, dash);
            String b = s.substring(dash + 1);
            int min = a.isEmpty() ? 0 : Integer.parseInt(a);
            int max = b.isEmpty() ? 0 : Integer.parseInt(b);
            if (min < 0 || max < 0 || min > 999 || max > 999 || (min == 0 && max == 0)) return null;
            return new int[]{min, max};
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
