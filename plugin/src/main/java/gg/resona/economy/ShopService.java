package gg.resona.economy;

import gg.resona.ResonaPlugin;
import gg.resona.core.content.ContentRegistry;
import gg.resona.core.economy.Currency;
import gg.resona.core.economy.WalletService;
import gg.resona.core.event.Activity;
import gg.resona.core.event.RpgActivityEvent;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.economy.common.Funds;
import gg.resona.economy.common.InventorySpace;
import gg.resona.economy.common.ItemCodec;
import gg.resona.economy.common.Ui;
import gg.resona.economy.shop.Price;
import gg.resona.economy.shop.Requirement;
import gg.resona.economy.shop.ShopDef;
import gg.resona.economy.shop.ShopEntry;
import gg.resona.economy.shop.ShopMenu;
import gg.resona.economy.shop.StockLimit;
import gg.resona.item.ItemService;
import gg.resona.item.RpgItemView;
import gg.resona.item.model.ItemDef;
import gg.resona.item.model.Rarity;
import gg.resona.profile.PlayerSession;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Vendors: buying (fixed items or gear generated at an item level), per-character purchase limits, selling to the
 * vendor, junk sale and buyback. Everything runs on the main thread against the character's wallet and inventory, which
 * are saved together, so a crash can never split a purchase or a sale.
 *
 * <p>NPCs open shops with the action {@code shop:<id>} ({@link gg.resona.core.action.ActionRegistry}) or
 * {@link #open(Player, String)}.
 */
public final class ShopService {

    /** Checks a faction reputation requirement (registered by the progression module). */
    public interface ReputationHook {
        boolean meets(PlayerSession session, String faction, int rank);

        /** Display name of a faction (MiniMessage-free component). */
        Component factionName(String faction);
    }

    /** Result of a purchase attempt; {@code reason} is a lang key under {@code economy.shop.refuse.} when refused. */
    public record Result(boolean ok, String reason) {
        static final Result OK = new Result(true, null);

        static Result no(String reason) {
            return new Result(false, reason);
        }
    }

    private final ResonaPlugin plugin;
    private final ItemService items;
    private final WalletService wallet;
    private final ContentRegistry<ShopDef> shops;
    private volatile EconomyConfig config;
    private ReputationHook reputation;
    /** Sample instances of gear entries shown in shop windows, per {@code shop/entry@ilvl}; cleared on reload. */
    private final Map<String, ItemStack> previews = new java.util.HashMap<>();

    ShopService(ResonaPlugin plugin, ItemService items, WalletService wallet, ContentRegistry<ShopDef> shops, EconomyConfig config) {
        this.plugin = plugin;
        this.items = items;
        this.wallet = wallet;
        this.shops = shops;
        this.config = config;
    }

    void config(EconomyConfig c) {
        this.config = c;
    }

    /** Called after content (re)load. */
    void contentLoaded() {
        previews.clear();
    }

    /**
     * A sample of what a gear entry sells at an item level (shown in the shop; the real purchase rolls a new
     * instance). Cached so the tooltip does not change on every redraw. Callers must not hand it to players.
     */
    public ItemStack preview(ShopDef shop, ShopEntry e, ItemDef def, int itemLevel) {
        String key = shop.id() + "/" + e.id() + "@" + itemLevel;
        ItemStack s = previews.get(key);
        if (s == null) {
            if (previews.size() > 2048) previews.clear();
            s = items.generate(def.id(), itemLevel, e.rarity(), ThreadLocalRandom.current());
            previews.put(key, s);
        }
        return s;
    }

    public EconomyConfig config() {
        return config;
    }

    public ItemService items() {
        return items;
    }

    public WalletService wallet() {
        return wallet;
    }

    public ResonaPlugin plugin() {
        return plugin;
    }

    // ------------------------------------------------------------------ content

    public Optional<ShopDef> shop(String id) {
        return shops.find(id);
    }

    public Collection<ShopDef> shops() {
        return shops.all();
    }

    public void setReputationHook(ReputationHook hook) {
        this.reputation = hook;
    }

    public ReputationHook reputationHook() {
        return reputation;
    }

    /**
     * Opens a vendor. {@code target} is a shop id, optionally with the tab to show first: {@code outfitter/armor}.
     * False for an unknown shop or tab, or a player without a character.
     */
    public boolean open(Player player, String target) {
        return open(player, target, null);
    }

    /** {@link #open(Player, String)} with a back button (null = close button) at slot 45. */
    public boolean open(Player player, String target, Runnable back) {
        PlayerSession s = plugin.sessions().active(player);
        String[] parts = splitTarget(target);
        ShopDef def = shops.find(parts[0]).orElse(null);
        if (s == null || def == null) return false;
        int category = parts[1].isEmpty() ? 0 : def.categoryIndex(parts[1]);
        if (category < 0) return false;
        new ShopMenu(player, this, def, new ShopMenu.State(category, 0, false), back).open();
        return true;
    }

    /** Whether {@code target} ({@code <shop>} or {@code <shop>/<category>}) names an existing shop (and tab). */
    public boolean validTarget(String target) {
        String[] parts = splitTarget(target);
        ShopDef def = shops.find(parts[0]).orElse(null);
        return def != null && (parts[1].isEmpty() || def.categoryIndex(parts[1]) >= 0);
    }

    static String[] splitTarget(String target) {
        String t = target == null ? "" : target.trim().toLowerCase(java.util.Locale.ROOT);
        int i = t.indexOf('/');
        return i < 0 ? new String[]{t, ""} : new String[]{t.substring(0, i), t.substring(i + 1)};
    }

    // ------------------------------------------------------------------ queries

    /** Item level a gear entry produces for this buyer. */
    public int itemLevel(PlayerSession s, ShopEntry e) {
        ItemDef def = items.def(e.itemId()).orElse(null);
        if (def == null) return 1;
        int lv = e.gearLevel() == ShopEntry.PLAYER_LEVEL ? s.level() : e.gearLevel();
        return def.clampItemLevel(lv);
    }

    /** Price of one purchase unit for this buyer. */
    public Price unitPrice(PlayerSession s, ShopEntry e) {
        return e.unitPrice(e.gear() ? itemLevel(s, e) : 1);
    }

    /** Remaining purchases under the entry's limit (Integer.MAX_VALUE without a limit). */
    public int remaining(PlayerSession s, ShopDef shop, ShopEntry e) {
        StockLimit l = e.limit();
        if (l == null) return Integer.MAX_VALUE;
        EconomyData.Counter c = s.character().peek(EconomyData.PURCHASES).counters.get(e.counterKey(shop.id()));
        long period = config.clock().period(l.period(), System.currentTimeMillis());
        return c == null ? l.amount() : l.remaining(period, c.period, c.count);
    }

    /** Next reset of the entry's limit (epoch millis) or Long.MAX_VALUE. */
    public long nextReset(ShopEntry e) {
        return e.limit() == null ? Long.MAX_VALUE : config.clock().nextReset(e.limit().period(), System.currentTimeMillis());
    }

    /** Lang key (under {@code economy.shop.refuse.}) of the first unmet requirement, or null. */
    public String unmetRequirement(PlayerSession s, Requirement r) {
        if (r.minLevel() > 1 && s.level() < r.minLevel()) return "level";
        if (!r.classes().isEmpty() && (s.classId() == null || !r.classes().contains(s.classId()))) return "class";
        if (r.faction() != null) {
            if (reputation == null) return "reputation_unavailable";
            if (!reputation.meets(s, r.faction(), r.rank())) return "reputation";
        }
        return null;
    }

    public boolean canAfford(PlayerSession s, Price p) {
        for (Map.Entry<Currency, Long> e : p.amounts().entrySet()) if (!wallet.has(s, e.getKey(), e.getValue())) return false;
        return true;
    }

    /** Whether the price asks for a confirmation screen. */
    public boolean needsConfirm(Price total) {
        for (Map.Entry<Currency, Long> e : total.amounts().entrySet()) {
            long t = e.getKey() == Currency.GOLD ? config.shop().confirmGold() : config.shop().confirmOther();
            if (t > 0 && e.getValue() >= t) return true;
        }
        return false;
    }

    /** Most units the buyer could take right now (limit, quantity cap, stack size for shift-clicks is applied by the menu). */
    public int maxUnits(PlayerSession s, ShopDef shop, ShopEntry e) {
        int cap = config.shop().maxQuantity();
        if (e.gear()) cap = Math.min(cap, InventorySpace.emptySlots(s.player().getInventory()));
        int rem = remaining(s, shop, e);
        Price unit = unitPrice(s, e);
        long afford = Long.MAX_VALUE;
        for (Map.Entry<Currency, Long> pe : unit.amounts().entrySet()) {
            afford = Math.min(afford, wallet.balance(s, pe.getKey()) / pe.getValue());
        }
        return (int) Math.max(0, Math.min(Math.min(cap, rem), afford));
    }

    // ------------------------------------------------------------------ buying

    /**
     * Checks a purchase without performing it. {@code units} = purchase units (stack entries deliver
     * {@code units × amount} items).
     */
    public Result check(PlayerSession s, ShopDef shop, ShopEntry e, int units) {
        if (units < 1) return Result.no("quantity");
        ItemDef def = items.def(e.itemId()).orElse(null);
        if (def == null) return Result.no("unavailable");
        String req = unmetRequirement(s, e.requirement());
        if (req != null) return Result.no(req);
        if (units > config.shop().maxQuantity()) return Result.no("quantity");
        if (remaining(s, shop, e) < units) return Result.no("limit");
        Price total;
        try {
            total = unitPrice(s, e).times(units);
        } catch (ArithmeticException ex) {
            return Result.no("quantity");
        }
        if (!canAfford(s, total)) return Result.no("funds");
        if (!e.gear()) {
            long count = (long) units * e.amount();
            if (count > Integer.MAX_VALUE) return Result.no("quantity");
            if (!InventorySpace.fits(s.player().getInventory(), stackables(def, (int) count))) return Result.no("space");
        } else if (InventorySpace.emptySlots(s.player().getInventory()) < units) {
            return Result.no("space");
        }
        return Result.OK;
    }

    /** Total price of {@code units} (assumes {@link #check} passed). */
    public Price total(PlayerSession s, ShopEntry e, int units) {
        return unitPrice(s, e).times(units);
    }

    /**
     * Performs a purchase after re-checking everything. Currency is taken all-or-nothing, the limit counter is updated
     * and the items are handed over in the same tick.
     */
    public Result buy(Player player, String shopId, String entryId, int units) {
        PlayerSession s = plugin.sessions().active(player);
        ShopDef shop = shops.find(shopId).orElse(null);
        ShopEntry e = shop == null ? null : shop.entry(entryId).orElse(null);
        if (s == null || e == null) return Result.no("unavailable");
        Result r = check(s, shop, e, units);
        if (!r.ok()) return r;
        ItemDef def = items.def(e.itemId()).orElseThrow();
        Price total = total(s, e, units);
        if (!withdrawAll(s, total, "shop:" + shop.id())) return Result.no("funds");
        List<ItemStack> out;
        if (e.gear()) {
            out = new ArrayList<>();
            int ilvl = itemLevel(s, e);
            for (int i = 0; i < units; i++) out.add(items.generate(def.id(), ilvl, e.rarity(), ThreadLocalRandom.current()));
        } else {
            out = stackables(def, units * e.amount());
        }
        if (e.limit() != null) {
            long period = config.clock().period(e.limit().period(), System.currentTimeMillis());
            EconomyData.Purchases p = s.character().get(EconomyData.PURCHASES);
            EconomyData.Counter c = p.counters.get(e.counterKey(shop.id()));
            int next = c == null ? units : e.limit().after(period, c.period, c.count, units);
            p.counters.put(e.counterKey(shop.id()), new EconomyData.Counter(period, next));
            prune(p);
        }
        items.give(player, out.toArray(ItemStack[]::new));
        int count = e.gear() ? units : units * e.amount();
        RpgActivityEvent.fire(player, Activity.SHOP_BUY, def.id(), count, Map.of("shop", shop.id(),
                "currency", total.amounts().keySet().stream().findFirst().map(Currency::id).orElse("none"),
                "price", String.valueOf(total.amounts().values().stream().mapToLong(Long::longValue).sum())));
        Messages.send(player, "economy.shop.bought", Text.ph("item", Text.escape(def.name())), Text.ph("count", count),
                Text.ph("price", Ui.price(total)));
        player.playSound(Sound.sound(org.bukkit.Sound.ENTITY_EXPERIENCE_ORB_PICKUP, Sound.Source.MASTER, 0.5f, 1.2f));
        return Result.OK;
    }

    private List<ItemStack> stackables(ItemDef def, int count) {
        List<ItemStack> out = new ArrayList<>();
        int left = count;
        while (left > 0) {
            int n = Math.min(left, def.stackSize());
            out.add(items.create(def.id(), n));
            left -= n;
        }
        return out;
    }

    /** Takes every currency of a price or nothing. */
    boolean withdrawAll(PlayerSession s, Price p, String reason) {
        if (!canAfford(s, p)) return false;
        Map<Currency, Long> taken = new EnumMap<>(Currency.class);
        for (Map.Entry<Currency, Long> e : p.amounts().entrySet()) {
            if (!wallet.withdraw(s, e.getKey(), e.getValue(), reason)) {
                taken.forEach((c, v) -> Funds.restore(s, c, v));
                return false;
            }
            taken.put(e.getKey(), e.getValue());
        }
        return true;
    }

    /** Drops counters of periods that can no longer matter (keeps the document small). */
    private void prune(EconomyData.Purchases p) {
        if (p.counters.size() < 64) return;
        long now = System.currentTimeMillis();
        long day = config.clock().dailyPeriod(now);
        long week = config.clock().weeklyPeriod(now);
        p.counters.entrySet().removeIf(en -> {
            String[] k = en.getKey().split("/", 2);
            ShopDef shop = shops.find(k[0]).orElse(null);
            ShopEntry e = shop == null || k.length < 2 ? null : shop.entry(k[1]).orElse(null);
            if (e == null || e.limit() == null) return true;
            long cur = switch (e.limit().period()) {
                case DAILY -> day;
                case WEEKLY -> week;
                case LIFETIME -> en.getValue().period;
            };
            return en.getValue().period != cur;
        });
    }

    // ------------------------------------------------------------------ selling

    /** Why a stack in a player slot cannot be sold (lang key under {@code economy.shop.refuse.}), or null. */
    public String sellRefusal(Player player, ShopDef shop, int slot, ItemStack stack) {
        if (!shop.buys()) return "no_buying";
        if (stack == null || stack.isEmpty()) return "nothing";
        if (slot >= 36 && slot <= 39) return "equipped";
        RpgItemView v = items.read(stack).orElse(null);
        if (v == null) return "not_sellable";
        if (v.isGear() && slot == player.getInventory().getHeldItemSlot()) return "held";
        if (v.isLocked()) return "locked";
        if (!items.isSellable(stack)) return "not_sellable";
        if (v.def().category() == gg.resona.item.model.ItemCategory.QUEST) return "not_sellable";
        return null;
    }

    /** Gold paid for {@code amount} of the stack at this vendor. */
    public long sellPrice(ShopDef shop, ItemStack stack, int amount) {
        long unit = items.sellValue(stack);
        if (unit <= 0) return 0;
        double v = (double) unit * amount * shop.sellRate();
        return Math.max(1, (long) Math.floor(Math.min(v, WalletService.MAX_BALANCE)));
    }

    /** Whether selling this stack should ask first (precious, enhanced, socketed or expensive). */
    public boolean sellNeedsConfirm(ItemStack stack, long gold) {
        if (config.shop().confirmSellGold() > 0 && gold >= config.shop().confirmSellGold()) return true;
        RpgItemView v = items.read(stack).orElse(null);
        if (v == null || !v.isGear()) return false;
        return v.rarity().atLeast(config.shop().confirmSellRarity()) || v.enhance() > 0 || !v.gems().isEmpty() || v.isBound();
    }

    /**
     * Sells {@code amount} items from a player slot, provided the slot still holds a stack similar to
     * {@code expected} with at least that many items (protects confirmation screens against swapped slots).
     */
    public boolean sell(Player player, String shopId, int slot, ItemStack expected, int amount) {
        PlayerSession s = plugin.sessions().active(player);
        ShopDef shop = shops.find(shopId).orElse(null);
        if (s == null || shop == null) return false;
        PlayerInventory inv = player.getInventory();
        ItemStack cur = inv.getItem(slot);
        if (cur == null || cur.isEmpty() || !cur.isSimilar(expected) || cur.getAmount() < amount || amount < 1) {
            Messages.send(player, "economy.shop.refuse_msg", Text.ph("reason", Messages.get("economy.shop.refuse.changed")));
            return false;
        }
        String refusal = sellRefusal(player, shop, slot, cur);
        if (refusal != null) {
            Messages.send(player, "economy.shop.refuse_msg", Text.ph("reason", Messages.get("economy.shop.refuse." + refusal)));
            return false;
        }
        long gold = sellPrice(shop, cur, amount);
        ItemStack sold = cur.clone();
        sold.setAmount(amount);
        if (cur.getAmount() == amount) inv.setItem(slot, null);
        else cur.setAmount(cur.getAmount() - amount);
        boolean resale = consumeRebought(s, sold);
        payout(s, shop, gold, resale, "vendor_sell:" + shop.id());
        pushBuyback(s, sold, gold);
        items.inventoryChanged(player);
        String defId = items.defId(sold).orElse("vanilla");
        if (!resale) RpgActivityEvent.fire(player, Activity.SHOP_SELL, defId, amount, Map.of("shop", shop.id(), "gold", String.valueOf(gold)));
        Messages.send(player, "economy.shop.sold", Text.ph("item", Ui.name(sold)), Text.ph("count", amount),
                Text.ph("gold", Ui.amount(Currency.GOLD, gold)));
        player.playSound(Sound.sound(org.bukkit.Sound.BLOCK_AMETHYST_BLOCK_CHIME, Sound.Source.MASTER, 0.6f, 1.4f));
        return true;
    }

    /** A junk candidate: player slot and a snapshot of the stack. */
    public record JunkItem(int slot, ItemStack snapshot, long gold) {
    }

    /** Gear the junk sale would sell for the account's toggles (common / uncommon, unlocked, unbound, plain). */
    public List<JunkItem> junk(Player player, ShopDef shop, boolean common, boolean uncommon) {
        List<JunkItem> out = new ArrayList<>();
        if (!shop.buys() || (!common && !uncommon)) return out;
        PlayerInventory inv = player.getInventory();
        for (int slot = 0; slot < 36; slot++) {
            ItemStack it = inv.getItem(slot);
            if (it == null || it.isEmpty()) continue;
            RpgItemView v = items.read(it).orElse(null);
            if (v == null || !v.isGear()) continue;
            Rarity r = v.rarity();
            if (!((common && r == Rarity.COMMON) || (uncommon && r == Rarity.UNCOMMON))) continue;
            if (v.isSetItem() || v.isBound() || v.enhance() > 0 || !v.gems().isEmpty() || v.quality() >= 0) continue;
            if (sellRefusal(player, shop, slot, it) != null) continue;
            out.add(new JunkItem(slot, it.clone(), sellPrice(shop, it, it.getAmount())));
        }
        return out;
    }

    /** Sells every junk item that is still in place. Returns {count, gold}. */
    public long[] sellJunk(Player player, String shopId, boolean common, boolean uncommon) {
        PlayerSession s = plugin.sessions().active(player);
        ShopDef shop = shops.find(shopId).orElse(null);
        if (s == null || shop == null) return new long[]{0, 0};
        List<JunkItem> list = junk(player, shop, common, uncommon);
        PlayerInventory inv = player.getInventory();
        long total = 0;
        long earned = 0;
        int sold = 0;
        for (JunkItem j : list) {
            ItemStack cur = inv.getItem(j.slot());
            if (cur == null || !cur.isSimilar(j.snapshot()) || cur.getAmount() != j.snapshot().getAmount()) continue;
            inv.setItem(j.slot(), null);
            sold++;
            total += j.gold();
            pushBuyback(s, j.snapshot(), j.gold());
            if (consumeRebought(s, j.snapshot())) {
                payout(s, shop, j.gold(), true, null);
                continue;
            }
            earned += j.gold();
            RpgActivityEvent.fire(player, Activity.SHOP_SELL, items.defId(j.snapshot()).orElse("vanilla"), j.snapshot().getAmount(),
                    Map.of("shop", shop.id(), "gold", String.valueOf(j.gold())));
        }
        if (total > 0) {
            payout(s, shop, earned, false, "vendor_junk:" + shop.id());
            items.inventoryChanged(player);
            player.playSound(Sound.sound(org.bukkit.Sound.BLOCK_AMETHYST_BLOCK_CHIME, Sound.Source.MASTER, 0.6f, 1.2f));
        }
        return new long[]{sold, total};
    }

    // ------------------------------------------------------------------ buyback

    private void pushBuyback(PlayerSession s, ItemStack sold, long gold) {
        int size = config.shop().buybackSize();
        if (size <= 0) return;
        EconomyData.Buyback b = s.character().get(EconomyData.BUYBACK);
        EconomyData.Sold e = new EconomyData.Sold();
        e.item = ItemCodec.toBase64(sold);
        e.gold = gold;
        e.soldAt = System.currentTimeMillis();
        e.token = UUID.randomUUID().toString();
        b.items.addFirst(e);
        while (b.items.size() > size) b.items.removeLast();
    }

    /** Pays a vendor sale: a normal earning, or (resale of a bought-back stack) gold without an earn event. */
    private void payout(PlayerSession s, ShopDef shop, long gold, boolean resale, String reason) {
        if (gold <= 0) return;
        if (!resale) {
            wallet.deposit(s, Currency.GOLD, gold, reason);
            return;
        }
        long added = gold - Funds.restore(s, Currency.GOLD, gold);
        Funds.reearn(s, Currency.GOLD, added);
    }

    /** Recently bought-back stacks count as resales for a day. */
    private static final long REBOUGHT_WINDOW = 24L * 3600 * 1000;

    /**
     * True (and the record is used up) when {@code sold} is a stack the character bought back recently; such a sale
     * already counted once and must not count again.
     */
    private boolean consumeRebought(PlayerSession s, ItemStack sold) {
        EconomyData.Buyback b = s.character().peek(EconomyData.BUYBACK);
        if (b.rebought == null || b.rebought.isEmpty()) return false;
        long now = System.currentTimeMillis();
        EconomyData.Buyback data = s.character().get(EconomyData.BUYBACK);
        data.rebought.removeIf(r -> r == null || now - r.soldAt > REBOUGHT_WINDOW);
        for (EconomyData.Sold r : data.rebought) {
            ItemStack it = ItemCodec.fromBase64(r.item, "rebought");
            if (it == null || !it.isSimilar(sold) || sold.getAmount() > it.getAmount()) continue;
            if (sold.getAmount() == it.getAmount()) {
                data.rebought.remove(r);
            } else {
                it.setAmount(it.getAmount() - sold.getAmount());
                r.item = ItemCodec.toBase64(it);
            }
            return true;
        }
        return false;
    }

    /** Buyback list (newest first). Entries with unreadable items are dropped. */
    public List<EconomyData.Sold> buyback(PlayerSession s) {
        return List.copyOf(s.character().peek(EconomyData.BUYBACK).items);
    }

    /** Repurchases a buyback entry at the price it was sold for. */
    public Result buyBack(Player player, String token) {
        PlayerSession s = plugin.sessions().active(player);
        if (s == null) return Result.no("unavailable");
        EconomyData.Buyback b = s.character().peek(EconomyData.BUYBACK);
        EconomyData.Sold e = b.items.stream().filter(x -> x.token.equals(token)).findFirst().orElse(null);
        if (e == null) return Result.no("changed");
        ItemStack stack = ItemCodec.fromBase64(e.item, "buyback " + token);
        if (stack == null) {
            s.character().get(EconomyData.BUYBACK).items.remove(e);
            return Result.no("unavailable");
        }
        if (!wallet.has(s, Currency.GOLD, e.gold)) return Result.no("funds");
        if (!InventorySpace.fits(player.getInventory(), List.of(stack))) return Result.no("space");
        // a buyback reverses the sale: the gold leaves without counting as spending and the sale's earning is undone
        if (!Funds.take(s, Currency.GOLD, e.gold)) return Result.no("funds");
        Funds.unearn(s, Currency.GOLD, e.gold);
        EconomyData.Buyback data = s.character().get(EconomyData.BUYBACK);
        data.items.remove(e);
        EconomyData.Sold back = new EconomyData.Sold();
        back.item = e.item;
        back.gold = e.gold;
        back.soldAt = System.currentTimeMillis();
        back.token = e.token;
        if (data.rebought == null) data.rebought = new ArrayList<>();
        data.rebought.addFirst(back);
        while (data.rebought.size() > Math.max(1, config.shop().buybackSize())) data.rebought.removeLast();
        items.give(player, stack);
        Messages.send(player, "economy.shop.bought_back", Text.ph("item", Ui.name(stack)), Text.ph("gold", Ui.amount(Currency.GOLD, e.gold)));
        player.playSound(Sound.sound(org.bukkit.Sound.ENTITY_EXPERIENCE_ORB_PICKUP, Sound.Source.MASTER, 0.5f, 1.0f));
        return Result.OK;
    }

    /** "3시간 2분" until the reset (for limit tooltips). */
    public static String until(long resetAt) {
        if (resetAt == Long.MAX_VALUE) return "";
        return Formats.duration(Math.max(0, (resetAt - System.currentTimeMillis()) / 1000));
    }
}
