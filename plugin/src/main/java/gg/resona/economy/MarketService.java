package gg.resona.economy;

import gg.resona.ResonaPlugin;
import gg.resona.core.economy.Currency;
import gg.resona.core.economy.WalletService;
import gg.resona.core.event.Activity;
import gg.resona.core.event.RpgActivityEvent;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.data.Database;
import gg.resona.economy.common.Funds;
import gg.resona.economy.common.ItemCodec;
import gg.resona.economy.common.OpGuard;
import gg.resona.economy.common.Ui;
import gg.resona.economy.mail.MailRepository;
import gg.resona.economy.mail.MailRepository.Draft;
import gg.resona.economy.market.Listing;
import gg.resona.economy.market.ListingState;
import gg.resona.economy.market.MarketFilter;
import gg.resona.economy.market.MarketMath;
import gg.resona.economy.market.MarketMenu;
import gg.resona.economy.market.MarketRepository;
import gg.resona.economy.market.PriceHistory;
import gg.resona.item.ItemService;
import gg.resona.item.RpgItemView;
import gg.resona.item.model.ItemDef;
import gg.resona.item.model.Rarity;
import gg.resona.profile.PlayerSession;
import gg.resona.profile.ProfileService;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.scheduler.BukkitTask;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.logging.Level;

/**
 * Player market. Active listings live in memory (loaded at start) for browsing; the database decides every state
 * change with {@code UPDATE ... WHERE state = 'ACTIVE'}, so buy / cancel / expire can never both succeed.
 *
 * <p>Money and items: listing takes the item and the fee, saves the character, then inserts the row (refund on
 * failure). Buying takes the gold and saves, then in one transaction closes the listing, mails the payout to the seller
 * and the item to the buyer; the buyer's mail is claimed straight away when there is room. Nothing is ever handed out
 * before the database agrees.
 */
public final class MarketService {

    /** Outcome of a request; {@code reason} is a lang key under {@code economy.market.refuse.}. */
    public record Result(boolean ok, String reason) {
        static final Result OK = new Result(true, null);

        static Result no(String r) {
            return new Result(false, r);
        }
    }

    private final ResonaPlugin plugin;
    private final Database db;
    private final ItemService items;
    private final WalletService wallet;
    private final ProfileService profiles;
    private final MailService mail;
    private final MarketRepository repo = new MarketRepository();
    private final OpGuard guard = new OpGuard(15_000);
    private final Map<Long, Listing> active = new LinkedHashMap<>();
    private final Map<Long, ItemStack> decoded = new HashMap<>();
    private final Map<UUID, MarketMenu.State> lastState = new HashMap<>();
    private final PriceHistory history;
    private volatile EconomyConfig config;
    private BukkitTask expiryTask;
    private BukkitTask housekeepingTask;
    private boolean expiring;

    MarketService(ResonaPlugin plugin, Database db, ItemService items, WalletService wallet, ProfileService profiles, MailService mail,
                  EconomyConfig config) {
        this.plugin = plugin;
        this.db = db;
        this.items = items;
        this.wallet = wallet;
        this.profiles = profiles;
        this.mail = mail;
        this.config = config;
        this.history = new PriceHistory(config.market().historySize());
    }

    void config(EconomyConfig c) {
        boolean restart = c.market().expireCheckSeconds() != config.market().expireCheckSeconds();
        this.config = c;
        history.resize(c.market().historySize());
        if (restart && expiryTask != null) schedule();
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

    // ------------------------------------------------------------------ lifecycle

    /** Loads active listings and recent sales (blocking; called on enable). */
    void start() throws SQLException {
        long since = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(config.market().historyDays());
        List<MarketRepository.Row> rows = db.runSync(repo::active);
        List<MarketRepository.Sale> sales = db.runSync(c -> repo.sales(c, since));
        active.clear();
        decoded.clear();
        for (MarketRepository.Row r : rows) active.put(r.id(), toListing(r));
        history.clear();
        Rarity[] rs = Rarity.values();
        for (MarketRepository.Sale s : sales) {
            boolean gear = items.def(s.defId()).map(ItemDef::isGear).orElse(false);
            String rid = gear && s.rarity() >= 0 && s.rarity() < rs.length ? rs[s.rarity()].id() : null;
            history.add(PriceHistory.key(s.defId(), rid), s.unitPrice());
        }
        plugin.getLogger().info("Market: " + active.size() + " active listing(s), " + sales.size() + " recent sale(s)");
        schedule();
    }

    private void schedule() {
        if (expiryTask != null) expiryTask.cancel();
        long period = Math.max(5, config.market().expireCheckSeconds()) * 20L;
        expiryTask = Bukkit.getScheduler().runTaskTimer(plugin, this::expireDue, 20L * 10, period);
        if (housekeepingTask == null) {
            housekeepingTask = Bukkit.getScheduler().runTaskTimer(plugin, this::housekeeping, 20L * 120, 20L * 3600);
        }
    }

    void stop() {
        if (expiryTask != null) expiryTask.cancel();
        if (housekeepingTask != null) housekeepingTask.cancel();
        expiryTask = null;
        housekeepingTask = null;
    }

    /** Re-reads item definitions into the index after a content reload (names, categories, classes). */
    void contentReloaded() {
        List<Listing> all = new ArrayList<>(active.values());
        for (Listing l : all) active.put(l.id(), reindex(l));
        decoded.clear();
    }

    private Listing toListing(MarketRepository.Row r) {
        Rarity[] rs = Rarity.values();
        Rarity rarity = r.rarity() >= 0 && r.rarity() < rs.length ? rs[r.rarity()] : Rarity.COMMON;
        Listing base = new Listing(r.id(), r.seller(), r.sellerChar(), r.sellerName(), r.item(), r.defId(), rarity, r.itemLevel(),
                r.requiredLevel(), r.amount(), r.price(), r.fee(), r.createdAt(), r.expiresAt(), null, null, Set.of(), r.defId());
        return reindex(base);
    }

    private Listing reindex(Listing l) {
        Optional<ItemDef> def = items.def(l.defId());
        return new Listing(l.id(), l.seller(), l.sellerChar(), l.sellerName(), l.item(), l.defId(), l.rarity(), l.itemLevel(),
                l.requiredLevel(), l.amount(), l.price(), l.fee(), l.createdAt(), l.expiresAt(),
                def.map(ItemDef::category).orElse(null), def.map(ItemDef::slot).orElse(null),
                def.map(d -> d.classes() == null ? Set.<String>of() : Set.copyOf(d.classes())).orElse(Set.of()),
                def.map(ItemDef::name).orElse(l.defId()));
    }

    // ------------------------------------------------------------------ browsing

    public void open(Player player) {
        open(player, null);
    }

    /** {@link #open(Player)} with a back button (null = close button) at slot 45. */
    public void open(Player player, Runnable back) {
        if (plugin.sessions().active(player) == null) return;
        MarketMenu.State st = lastState.get(player.getUniqueId());
        if (st == null) {
            PlayerSession s = plugin.sessions().active(player);
            String sort = s.account().data().get(EconomyData.PREFS).marketSort;
            st = MarketMenu.State.initial(MarketFilter.NONE.withSort(MarketFilter.Sort.parse(sort)));
        }
        new MarketMenu(player, this, st, back).open();
    }

    /** Remembers the window state for the next open (until the player leaves). */
    public void remember(Player player, MarketMenu.State st) {
        lastState.put(player.getUniqueId(), st);
    }

    void forget(UUID player) {
        lastState.remove(player);
        guard.clear(player);
    }

    public List<Listing> browse(MarketFilter f) {
        List<Listing> out = new ArrayList<>();
        long now = System.currentTimeMillis();
        for (Listing l : active.values()) if (l.expiresAt() > now && f.test(l)) out.add(l);
        out.sort(f.sort().comparator());
        return out;
    }

    /** The character's active listings, newest first. */
    public List<Listing> mine(long characterId) {
        List<Listing> out = new ArrayList<>();
        for (Listing l : active.values()) if (l.sellerChar() == characterId) out.add(l);
        out.sort(MarketFilter.Sort.NEWEST.comparator());
        return out;
    }

    public int activeCount(long characterId) {
        int n = 0;
        for (Listing l : active.values()) if (l.sellerChar() == characterId) n++;
        return n;
    }

    public int totalActive() {
        return active.size();
    }

    public Optional<Listing> listing(long id) {
        return Optional.ofNullable(active.get(id));
    }

    /** The listed stack (decoded once). */
    public ItemStack item(Listing l) {
        return decoded.computeIfAbsent(l.id(), id -> {
            ItemStack it = ItemCodec.decode(l.item(), "market listing " + id);
            return it == null ? ItemStack.empty() : it;
        });
    }

    /** Median unit price of recent sales and the number of sales behind it ({-1, 0} without data). */
    public long[] median(String historyKey) {
        return new long[]{history.median(historyKey), history.count(historyKey)};
    }

    public String historyKey(ItemStack stack) {
        Optional<RpgItemView> v = items.read(stack);
        if (v.isEmpty()) return null;
        return PriceHistory.key(v.get().defId(), v.get().isGear() ? v.get().rarity().id() : null);
    }

    public boolean busy(Player p) {
        return guard.isBusy(p.getUniqueId());
    }

    // ------------------------------------------------------------------ listing

    public long fee(long price) {
        return MarketMath.listingFee(price, config.market().listingFee());
    }

    public long payout(long price) {
        return MarketMath.payout(price, config.market().saleTax());
    }

    /** Why the stack in inventory slot {@code slot} cannot be listed, or null. */
    public String listRefusal(Player player, int slot, ItemStack item) {
        PlayerSession s = plugin.sessions().active(player);
        if (s == null) return "no_character";
        if (item == null || item.isEmpty()) return "nothing";
        if (slot >= 36 && slot <= 39) return "equipped";
        if (!items.isCustom(item)) return "not_custom";
        if (!items.isTradeable(item)) return "untradeable";
        if (activeCount(s.character().id()) >= config.market().maxListings()) return "max_listings";
        return null;
    }

    /** Lists the stack in inventory slot {@code slot} (must still equal {@code expected}) at {@code price} gold. */
    public void list(Player player, int slot, ItemStack expected, long price, Consumer<Result> done) {
        PlayerSession s = plugin.sessions().active(player);
        if (s == null) return;
        PlayerInventory inv = player.getInventory();
        ItemStack cur = inv.getItem(slot);
        if (cur == null || !cur.isSimilar(expected) || cur.getAmount() != expected.getAmount()) {
            done.accept(Result.no("changed"));
            return;
        }
        String why = listRefusal(player, slot, cur);
        if (why == null) why = MarketMath.checkPrice(price, config.market().minPrice(), config.market().maxPrice()) == null ? null : "price";
        long fee = fee(price);
        if (why == null && !wallet.has(s, Currency.GOLD, fee)) why = "fee";
        if (why != null) {
            done.accept(Result.no(why));
            return;
        }
        if (!guard.begin(player.getUniqueId())) {
            done.accept(Result.no("busy"));
            return;
        }
        RpgItemView view = items.read(cur).orElse(null);
        if (view == null || !wallet.withdraw(s, Currency.GOLD, fee, "market_fee")) {
            guard.end(player.getUniqueId());
            done.accept(Result.no(view == null ? "not_custom" : "fee"));
            return;
        }
        ItemStack moving = cur.clone();
        inv.setItem(slot, null);
        items.inventoryChanged(player);
        long now = System.currentTimeMillis();
        long expires = now + TimeUnit.HOURS.toMillis(config.market().durationHours());
        int ilvl = view.isGear() ? view.itemLevel() : 0;
        int req = view.isGear() ? view.requiredLevel() : view.def().requiredLevel();
        MarketRepository.Row row = new MarketRepository.Row(0, s.account().uuid(), s.character().id(), player.getName(),
                ItemCodec.encode(moving), view.defId(), view.isGear() ? view.rarity().ordinal() : (view.def().rarity() == null ? 0 : view.def().rarity().ordinal()), ilvl, req,
                moving.getAmount(), price, fee, now, expires, ListingState.ACTIVE);
        UUID account = s.account().uuid();
        profiles.saveNow(s).thenCompose(x -> db.transaction(c -> repo.insert(c, row))).whenComplete((id, err) -> plugin.sync(() -> {
            guard.end(player.getUniqueId());
            if (err != null) {
                plugin.getLogger().log(Level.SEVERE, "Market listing by " + player.getName() + " failed; refunding", err);
                giveBack(player, account, List.of(moving), fee);
                done.accept(Result.no("failed"));
                return;
            }
            Listing l = toListing(new MarketRepository.Row(id, row.seller(), row.sellerChar(), row.sellerName(), row.item(), row.defId(),
                    row.rarity(), row.itemLevel(), row.requiredLevel(), row.amount(), row.price(), row.fee(), row.createdAt(),
                    row.expiresAt(), ListingState.ACTIVE));
            active.put(id, l);
            plugin.getLogger().info("[audit] market list #" + id + " " + player.getName() + " " + row.defId() + " x" + row.amount()
                    + " for " + price + " (fee " + fee + ")");
            if (player.isOnline()) {
                Messages.send(player, "economy.market.listed", Text.ph("item", Ui.name(moving)), Text.ph("count", moving.getAmount()),
                        Text.ph("price", Ui.amount(Currency.GOLD, price)), Text.ph("fee", Ui.amount(Currency.GOLD, fee)),
                        Text.ph("hours", config.market().durationHours()));
                player.playSound(Sound.sound(org.bukkit.Sound.ENTITY_VILLAGER_WORK_CARTOGRAPHER, Sound.Source.MASTER, 0.6f, 1.1f));
            }
            done.accept(Result.OK);
        }));
    }

    /** Gives items and gold back to an online player or mails them to the account. */
    private void giveBack(Player player, UUID account, List<ItemStack> stacks, long gold) {
        PlayerSession s = plugin.sessions().active(player);
        if (s != null && player.isOnline() && s.account().uuid().equals(account)) {
            long left = gold > 0 ? Funds.restore(s, Currency.GOLD, gold) : 0;
            if (!stacks.isEmpty()) items.give(player, stacks.toArray(ItemStack[]::new));
            profiles.saveNow(s);
            if (left <= 0) return;
            gold = left;
            stacks = List.of();
        }
        mail.send(account, MailRepository.Kind.SYSTEM, Messages.get("economy.mail.sender.market"), Messages.get("economy.mail.restored.subject"),
                Messages.get("economy.mail.restored.body"), stacks, gold > 0 ? Currency.GOLD : null, gold);
    }

    // ------------------------------------------------------------------ buying

    /** Checks before the confirmation screen. */
    public Result buyCheck(Player player, Listing l) {
        PlayerSession s = plugin.sessions().active(player);
        if (s == null) return Result.no("no_character");
        Listing cur = active.get(l.id());
        if (cur == null || cur.expiresAt() <= System.currentTimeMillis()) return Result.no("gone");
        if (cur.price() != l.price()) return Result.no("changed");
        if (cur.seller().equals(s.account().uuid())) return Result.no("own");
        if (!wallet.has(s, Currency.GOLD, cur.price())) return Result.no("funds");
        return Result.OK;
    }

    public void buy(Player player, long listingId, long expectedPrice, Consumer<Result> done) {
        PlayerSession s = plugin.sessions().active(player);
        Listing l = active.get(listingId);
        if (s == null || l == null) {
            done.accept(Result.no("gone"));
            return;
        }
        Result check = buyCheck(player, new Listing(l.id(), l.seller(), l.sellerChar(), l.sellerName(), l.item(), l.defId(), l.rarity(),
                l.itemLevel(), l.requiredLevel(), l.amount(), expectedPrice, l.fee(), l.createdAt(), l.expiresAt(), l.category(), l.slot(),
                l.classes(), l.name()));
        if (!check.ok()) {
            done.accept(check);
            return;
        }
        if (!guard.begin(player.getUniqueId())) {
            done.accept(Result.no("busy"));
            return;
        }
        long price = l.price();
        if (!wallet.withdraw(s, Currency.GOLD, price, "market_buy")) {
            guard.end(player.getUniqueId());
            done.accept(Result.no("funds"));
            return;
        }
        UUID buyer = s.account().uuid();
        Component itemName = displayName(l);
        long payout = payout(price);
        long now = System.currentTimeMillis();
        Component sender = Messages.get("economy.mail.sender.market");
        List<Draft> sellerMail = mail.drafts(l.seller(), MailRepository.Kind.MARKET, sender,
                Messages.get("economy.market.mail.sold_subject", Text.ph("item", itemName)),
                Messages.get("economy.market.mail.sold_body", Text.ph("item", itemName), Text.ph("count", l.amount()),
                        Text.ph("price", Ui.amount(Currency.GOLD, price)), Text.ph("tax", Ui.amount(Currency.GOLD, price - payout)),
                        Text.ph("payout", Ui.amount(Currency.GOLD, payout))),
                List.of(), Currency.GOLD, payout, now);
        Draft buyerMail = new Draft(buyer, null, Text.miniMessage().serialize(sender), MailRepository.Kind.MARKET,
                Text.miniMessage().serialize(Messages.get("economy.market.mail.bought_subject", Text.ph("item", itemName))),
                Text.miniMessage().serialize(Messages.get("economy.market.mail.bought_body", Text.ph("item", itemName),
                        Text.ph("price", Ui.amount(Currency.GOLD, price)), Text.ph("seller", Text.escape(l.sellerName())))),
                null, 0, now, now + TimeUnit.DAYS.toMillis(config.mail().expireDays()), List.of(l.item()));
        MailRepository mails = mail.repo();
        profiles.saveNow(s).thenCompose(x -> db.transaction(c -> {
            if (!repo.close(c, l.id(), ListingState.SOLD, buyer, price, now)) return -1L;
            for (Draft d : sellerMail) mails.insert(c, d);
            long id = mails.insert(c, buyerMail);
            repo.sale(c, l.defId(), l.rarity().ordinal(), l.unitPrice(), l.amount(), now);
            return id;
        })).whenComplete((mailId, err) -> plugin.sync(() -> {
            guard.end(player.getUniqueId());
            if (err != null || mailId == null || mailId < 0) {
                if (err != null) plugin.getLogger().log(Level.SEVERE, "Market purchase #" + l.id() + " by " + player.getName() + " failed", err);
                else drop(l.id());
                giveBack(player, buyer, List.of(), price);
                done.accept(Result.no(err != null ? "failed" : "gone"));
                return;
            }
            drop(l.id());
            history.add(l.historyKey(), l.unitPrice());
            plugin.getLogger().info("[audit] market buy #" + l.id() + " " + player.getName() + " <- " + l.sellerName() + " " + l.defId()
                    + " x" + l.amount() + " for " + price + " (payout " + payout + ")");
            mail.notifyNew(l.seller());
            if (player.isOnline()) {
                RpgActivityEvent.fire(player, Activity.MARKET_BUY, l.defId(), l.amount(), Map.of("price", Long.toString(price)));
                Messages.send(player, "economy.market.bought", Text.ph("item", itemName), Text.ph("count", l.amount()),
                        Text.ph("price", Ui.amount(Currency.GOLD, price)));
                player.playSound(Sound.sound(org.bukkit.Sound.ENTITY_EXPERIENCE_ORB_PICKUP, Sound.Source.MASTER, 0.6f, 1.2f));
                mail.claimMail(player, mailId, () -> done.accept(Result.OK));
            } else {
                done.accept(Result.OK);
            }
        }));
    }

    /** Item name for messages (the stack's name, or the definition name when unreadable). */
    public Component displayName(Listing l) {
        ItemStack stack = item(l);
        return stack.isEmpty() ? Component.text(l.name()) : Ui.name(stack);
    }

    private void drop(long id) {
        active.remove(id);
        decoded.remove(id);
    }

    // ------------------------------------------------------------------ cancel / expire

    public void cancel(Player player, long listingId, Consumer<Result> done) {
        PlayerSession s = plugin.sessions().active(player);
        Listing l = active.get(listingId);
        if (s == null || l == null) {
            done.accept(Result.no("gone"));
            return;
        }
        if (l.sellerChar() != s.character().id()) {
            done.accept(Result.no("not_own"));
            return;
        }
        if (!guard.begin(player.getUniqueId())) {
            done.accept(Result.no("busy"));
            return;
        }
        Draft back = returnDraft(l, "cancelled");
        MailRepository mails = mail.repo();
        long now = System.currentTimeMillis();
        db.transaction(c -> {
            if (!repo.close(c, l.id(), ListingState.CANCELLED, null, 0, now)) return -1L;
            return mails.insert(c, back);
        }).whenComplete((mailId, err) -> plugin.sync(() -> {
            guard.end(player.getUniqueId());
            if (err != null || mailId == null || mailId < 0) {
                if (err == null) drop(l.id());
                done.accept(Result.no(err != null ? "failed" : "gone"));
                return;
            }
            drop(l.id());
            plugin.getLogger().info("[audit] market cancel #" + l.id() + " by " + player.getName());
            if (player.isOnline()) {
                Messages.send(player, "economy.market.cancelled", Text.ph("item", displayName(l)));
                mail.claimMail(player, mailId, () -> done.accept(Result.OK));
            } else {
                done.accept(Result.OK);
            }
        }));
    }

    private Draft returnDraft(Listing l, String why) {
        Component itemName = displayName(l);
        long now = System.currentTimeMillis();
        return new Draft(l.seller(), null, Text.miniMessage().serialize(Messages.get("economy.mail.sender.market")), MailRepository.Kind.MARKET,
                Text.miniMessage().serialize(Messages.get("economy.market.mail." + why + "_subject", Text.ph("item", itemName))),
                Text.miniMessage().serialize(Messages.get("economy.market.mail." + why + "_body", Text.ph("item", itemName),
                        Text.ph("count", l.amount()))),
                null, 0, now, now + TimeUnit.DAYS.toMillis(config.mail().expireDays()), List.of(l.item()));
    }

    /** Closes due listings and mails their items back. */
    private void expireDue() {
        if (expiring) return;
        long now = System.currentTimeMillis();
        List<Listing> due = new ArrayList<>();
        for (Listing l : active.values()) {
            if (l.expiresAt() <= now) due.add(l);
            if (due.size() >= 100) break;
        }
        if (due.isEmpty()) return;
        closeAll(due, ListingState.EXPIRED, "expired", null);
    }

    /** Admin: cancels every active listing, items back to their sellers by mail. Callback with the count. */
    public void purge(Consumer<Integer> done) {
        List<Listing> all = new ArrayList<>(active.values());
        if (all.isEmpty()) {
            done.accept(0);
            return;
        }
        closeAll(all, ListingState.CANCELLED, "purged", done);
    }

    private void closeAll(List<Listing> list, ListingState to, String why, Consumer<Integer> done) {
        expiring = true;
        List<Draft> drafts = new ArrayList<>();
        for (Listing l : list) drafts.add(returnDraft(l, why));
        MailRepository mails = mail.repo();
        long now = System.currentTimeMillis();
        db.transaction(c -> {
            List<Long> closed = new ArrayList<>();
            for (int i = 0; i < list.size(); i++) {
                Listing l = list.get(i);
                if (!repo.close(c, l.id(), to, null, 0, now)) {
                    closed.add(-l.id());
                    continue;
                }
                mails.insert(c, drafts.get(i));
                closed.add(l.id());
            }
            return closed;
        }).whenComplete((closed, err) -> plugin.sync(() -> {
            expiring = false;
            if (err != null) {
                plugin.getLogger().log(Level.SEVERE, "Market " + why + " batch failed (will retry)", err);
                if (done != null) done.accept(0);
                return;
            }
            int n = 0;
            for (long id : closed) {
                Listing l = active.get(Math.abs(id));
                drop(Math.abs(id));
                if (id > 0 && l != null) {
                    n++;
                    mail.notifyNew(l.seller());
                }
            }
            if (n > 0) plugin.getLogger().info("Market: " + n + " listing(s) " + why);
            if (done != null) done.accept(n);
        }));
    }

    private void housekeeping() {
        long now = System.currentTimeMillis();
        long closedBefore = now - TimeUnit.DAYS.toMillis(config.market().retentionDays());
        long salesBefore = now - TimeUnit.DAYS.toMillis(config.market().historyDays());
        db.async(c -> repo.purge(c, closedBefore, salesBefore));
    }
}
