package gg.resona.economy;

import gg.resona.ResonaPlugin;
import gg.resona.core.economy.Currency;
import gg.resona.core.economy.WalletService;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.data.Database;
import gg.resona.economy.bank.BankMenu;
import gg.resona.economy.bank.BankRepository;
import gg.resona.economy.bank.BankRepository.NewRow;
import gg.resona.economy.bank.BankRepository.Row;
import gg.resona.economy.bank.BankView;
import gg.resona.economy.common.Funds;
import gg.resona.economy.common.InventorySpace;
import gg.resona.economy.common.ItemCodec;
import gg.resona.economy.common.OpGuard;
import gg.resona.economy.common.Ui;
import gg.resona.economy.mail.MailRepository;
import gg.resona.item.ItemService;
import gg.resona.item.RpgItemView;
import gg.resona.item.model.ItemCategory;
import gg.resona.profile.PlayerSession;
import gg.resona.profile.ProfileService;
import net.kyori.adventure.sound.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.logging.Level;

/**
 * Storage: paged character storage ({@code c:<character>}), account-shared storage ({@code a:<account>}) and the
 * account gold vault.
 *
 * <p>Anti-duplication: one operation per player at a time ({@link OpGuard}). Into storage: the item leaves the
 * inventory, the character is saved, then the row is written; a failed write gives the item back. Out of storage: the
 * row is deleted (conditional on its version) first, then the item is given and the character saved. A crash between
 * the two steps can only lose the moving item, never copy it. Gold moves the same way, with every vault change audited.
 */
public final class BankService {

    private final ResonaPlugin plugin;
    private final Database db;
    private final ItemService items;
    private final WalletService wallet;
    private final ProfileService profiles;
    private final MailService mail;
    private final BankRepository repo = new BankRepository();
    private final OpGuard guard = new OpGuard(15_000);
    private volatile EconomyConfig config;

    BankService(ResonaPlugin plugin, Database db, ItemService items, WalletService wallet, ProfileService profiles, MailService mail,
                EconomyConfig config) {
        this.plugin = plugin;
        this.db = db;
        this.items = items;
        this.wallet = wallet;
        this.profiles = profiles;
        this.mail = mail;
        this.config = config;
    }

    void config(EconomyConfig c) {
        this.config = c;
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

    public EconomyConfig.Storage storage(BankView v) {
        return v.shared() ? config.bank().shared() : config.bank().character();
    }

    public boolean busy(Player p) {
        return guard.isBusy(p.getUniqueId());
    }

    // ------------------------------------------------------------------ open

    /** Loads and opens the character ({@code shared = false}) or account-shared storage. */
    public void open(Player player, boolean shared) {
        open(player, shared, null);
    }

    /** {@link #open(Player, boolean)} with a back button (null = close button) at slot 45. */
    public void open(Player player, boolean shared, Runnable back) {
        load(player, shared, view -> new BankMenu(player, this, view, back).open());
    }

    /** Loads a storage view (callback on the main thread while the same character is still active). */
    public void load(Player player, boolean shared, Consumer<BankView> callback) {
        PlayerSession s = plugin.sessions().active(player);
        if (s == null) return;
        UUID account = s.account().uuid();
        long charId = s.character().id();
        String owner = shared ? BankView.sharedOwner(account) : BankView.characterOwner(charId);
        db.async(c -> new BankView(owner, shared, account, charId, repo.pages(c, owner), repo.load(c, owner), repo.vault(c, account)))
                .whenComplete((view, err) -> plugin.sync(() -> {
                    PlayerSession now = plugin.sessions().active(player);
                    if (now == null || now.character().id() != charId) return;
                    if (err != null) {
                        Messages.send(player, "economy.bank.error");
                        return;
                    }
                    callback.accept(view);
                }));
    }

    // ------------------------------------------------------------------ items

    /** Why an inventory item cannot go into this storage (lang key under {@code economy.bank.refuse.}), or null. */
    public String refusal(BankView v, int invSlot, ItemStack item) {
        if (item == null || item.isEmpty()) return "nothing";
        if (invSlot >= 36 && invSlot <= 39) return "equipped";
        Optional<RpgItemView> view = items.read(item);
        if (view.isPresent()) {
            RpgItemView rv = view.get();
            if (rv.def().category() == ItemCategory.QUEST) return "quest";
            if (v.shared() && rv.isBound()) return "bound";
        }
        return null;
    }

    /** Puts the stack in inventory slot {@code invSlot} into the current page of {@code v}. */
    public void deposit(Player player, BankView v, int invSlot, ItemStack expected, Runnable after) {
        PlayerSession s = plugin.sessions().active(player);
        if (s == null || s.character().id() != v.characterId()) return;
        PlayerInventory inv = player.getInventory();
        ItemStack cur = inv.getItem(invSlot);
        if (cur == null || !cur.isSimilar(expected) || cur.getAmount() != expected.getAmount()) return;
        String why = refusal(v, invSlot, cur);
        if (why != null) {
            refuse(player, why);
            return;
        }
        int page = Math.min(v.page(), v.pages(storage(v)) - 1);
        // merge into a partial stack of this page when the whole stack fits; otherwise the first empty slot
        Row merge = null;
        if (cur.getMaxStackSize() > 1) {
            for (int sl = 0; sl < BankView.PAGE_SIZE && merge == null; sl++) {
                Row r = v.row(BankView.key(page, sl));
                if (r == null) continue;
                ItemStack st = v.item(r);
                if (st.isSimilar(cur) && st.getAmount() + cur.getAmount() <= st.getMaxStackSize()) merge = r;
            }
        }
        int empty = v.firstEmpty(page);
        if (merge == null && empty < 0) {
            refuse(player, "page_full");
            return;
        }
        if (!guard.begin(player.getUniqueId())) return;
        ItemStack moving = cur.clone();
        inv.setItem(invSlot, null);
        items.inventoryChanged(player);
        long now = System.currentTimeMillis();
        String owner = v.owner();
        Row target = merge;
        byte[] bytes;
        if (target != null) {
            ItemStack merged = v.item(target).clone();
            merged.setAmount(merged.getAmount() + moving.getAmount());
            bytes = ItemCodec.encode(merged);
        } else {
            bytes = ItemCodec.encode(moving);
        }
        String def = items.defId(moving).orElse(moving.getType().getKey().getKey());
        NewRow fresh = new NewRow(page, empty, bytes, def);
        profiles.saveNow(s).thenCompose(x -> db.transaction(c -> {
            Row r = target != null ? repo.update(c, owner, target, bytes, now) : repo.insert(c, owner, fresh, now);
            if (r == null) throw new java.sql.SQLException("bank row changed concurrently");
            return r;
        })).whenComplete((row, err) -> plugin.sync(() -> {
            guard.end(player.getUniqueId());
            if (err != null) {
                plugin.getLogger().log(Level.WARNING, "Bank deposit failed for " + player.getName() + "; returning the item", err);
                giveBack(player, v.account(), List.of(moving));
                if (player.isOnline()) Messages.send(player, "economy.bank.failed");
            } else {
                v.put(row);
                player.playSound(Sound.sound(org.bukkit.Sound.ITEM_BUNDLE_INSERT, Sound.Source.MASTER, 0.6f, 1.0f));
            }
            if (after != null && player.isOnline()) after.run();
        }));
    }

    /** Takes a stored stack (or one item of it) out into the inventory. */
    public void withdraw(Player player, BankView v, int key, boolean one, Runnable after) {
        PlayerSession s = plugin.sessions().active(player);
        if (s == null || s.character().id() != v.characterId()) return;
        Row row = v.row(key);
        if (row == null) return;
        ItemStack stored = v.item(row);
        if (stored.isEmpty()) {
            refuse(player, "broken");
            return;
        }
        int take = one ? 1 : stored.getAmount();
        ItemStack out = stored.clone();
        out.setAmount(take);
        if (!InventorySpace.fits(player.getInventory(), List.of(out))) {
            refuse(player, "no_space");
            return;
        }
        if (!guard.begin(player.getUniqueId())) return;
        String owner = v.owner();
        long now = System.currentTimeMillis();
        byte[] rest;
        if (take < stored.getAmount()) {
            ItemStack left = stored.clone();
            left.setAmount(stored.getAmount() - take);
            rest = ItemCodec.encode(left);
        } else {
            rest = null;
        }
        db.transaction(c -> {
            if (rest == null) return repo.delete(c, owner, row) ? Optional.<Row>empty() : null;
            Row r = repo.update(c, owner, row, rest, now);
            return r == null ? null : Optional.of(r);
        }).whenComplete((res, err) -> plugin.sync(() -> {
            guard.end(player.getUniqueId());
            if (err != null || res == null) {
                if (player.isOnline()) Messages.send(player, "economy.bank.failed");
                if (after != null && player.isOnline()) after.run();
                return;
            }
            if (res.isPresent()) v.put(res.get());
            else v.remove(row);
            PlayerSession now2 = plugin.sessions().active(player);
            if (now2 == null || now2.character().id() != v.characterId() || !player.isOnline()) {
                giveBack(player, v.account(), List.of(out));
                return;
            }
            items.give(player, out);
            profiles.saveNow(now2);
            player.playSound(Sound.sound(org.bukkit.Sound.ITEM_BUNDLE_REMOVE_ONE, Sound.Source.MASTER, 0.6f, 1.0f));
            if (after != null) after.run();
        }));
    }

    /** Returns items to an online player (inventory, overflow to mail) or to the account's mailbox. */
    private void giveBack(Player player, UUID account, List<ItemStack> stacks) {
        PlayerSession s = plugin.sessions().active(player);
        if (s != null && player.isOnline() && s.account().uuid().equals(account)) {
            items.give(player, stacks.toArray(ItemStack[]::new));
            profiles.saveNow(s);
            return;
        }
        mail.send(account, MailRepository.Kind.SYSTEM, Messages.get("economy.mail.sender.bank"), Messages.get("economy.mail.restored.subject"),
                Messages.get("economy.mail.restored.body"), stacks, null, 0);
    }

    /** Merges stackables and orders the storage: category, rarity (high first), item, item level; then pages from the start. */
    public void sort(Player player, BankView v, Runnable after) {
        PlayerSession s = plugin.sessions().active(player);
        if (s == null || s.character().id() != v.characterId() || v.rows().isEmpty()) return;
        List<Row> old = new ArrayList<>(v.rows());
        List<ItemStack> stacks = new ArrayList<>();
        for (Row r : old) {
            ItemStack it = v.item(r);
            if (it.isEmpty()) {
                refuse(player, "broken");
                return;
            }
            stacks.add(it.clone());
        }
        List<ItemStack> merged = merge(stacks);
        merged.sort(order());
        int pages = v.pages(storage(v));
        if (merged.size() > pages * BankView.PAGE_SIZE) return;
        List<NewRow> fresh = new ArrayList<>();
        for (int i = 0; i < merged.size(); i++) {
            ItemStack it = merged.get(i);
            fresh.add(new NewRow(i / BankView.PAGE_SIZE, i % BankView.PAGE_SIZE, ItemCodec.encode(it),
                    items.defId(it).orElse(it.getType().getKey().getKey())));
        }
        if (!guard.begin(player.getUniqueId())) return;
        String owner = v.owner();
        long now = System.currentTimeMillis();
        db.transaction(c -> repo.rewrite(c, owner, old, fresh, now)).whenComplete((rows, err) -> plugin.sync(() -> {
            guard.end(player.getUniqueId());
            if (err != null || rows == null) {
                if (player.isOnline()) Messages.send(player, "economy.bank.failed");
            } else {
                v.replaceAll(rows);
                if (player.isOnline()) Messages.send(player, "economy.bank.sorted", Text.ph("count", rows.size()));
            }
            if (after != null && player.isOnline()) after.run();
        }));
    }

    private static List<ItemStack> merge(List<ItemStack> in) {
        List<ItemStack> out = new ArrayList<>();
        for (ItemStack it : in) {
            int left = it.getAmount();
            if (it.getMaxStackSize() > 1) {
                for (ItemStack o : out) {
                    if (left <= 0) break;
                    if (!o.isSimilar(it)) continue;
                    int room = o.getMaxStackSize() - o.getAmount();
                    int add = Math.min(room, left);
                    if (add > 0) {
                        o.setAmount(o.getAmount() + add);
                        left -= add;
                    }
                }
            }
            if (left > 0) {
                ItemStack rest = it.clone();
                rest.setAmount(left);
                out.add(rest);
            }
        }
        return out;
    }

    private Comparator<ItemStack> order() {
        return Comparator.<ItemStack>comparingInt(it -> items.read(it).map(r -> r.def().category().ordinal()).orElse(Integer.MAX_VALUE))
                .thenComparing(it -> -items.read(it).map(r -> r.rarity().ordinal()).orElse(-1))
                .thenComparing(it -> items.defId(it).orElse("~" + it.getType().getKey().getKey()))
                .thenComparing(it -> -items.read(it).map(RpgItemView::itemLevel).orElse(0))
                .thenComparing(it -> -it.getAmount());
    }

    // ------------------------------------------------------------------ pages

    /** Gold price of the next page, or -1 at the maximum. */
    public long nextPagePrice(BankView v) {
        return storage(v).nextPagePrice(v.pages(storage(v)));
    }

    public void buyPage(Player player, BankView v, Runnable after) {
        PlayerSession s = plugin.sessions().active(player);
        if (s == null || s.character().id() != v.characterId()) return;
        long price = nextPagePrice(v);
        if (price < 0) {
            refuse(player, "max_pages");
            return;
        }
        if (!wallet.has(s, Currency.GOLD, price)) {
            refuse(player, "funds");
            return;
        }
        if (!guard.begin(player.getUniqueId())) return;
        int expected = v.storedPages();
        int next = v.pages(storage(v)) + 1;
        if (!wallet.withdraw(s, Currency.GOLD, price, "bank_page")) {
            guard.end(player.getUniqueId());
            refuse(player, "funds");
            return;
        }
        String owner = v.owner();
        profiles.saveNow(s).thenCompose(x -> db.transaction(c -> repo.setPages(c, owner, expected, next)))
                .whenComplete((ok, err) -> plugin.sync(() -> {
                    guard.end(player.getUniqueId());
                    if (err != null || !Boolean.TRUE.equals(ok)) {
                        refundGold(player, v.account(), price);
                        if (player.isOnline()) Messages.send(player, "economy.bank.failed");
                    } else {
                        v.storedPages(next);
                        v.page(next - 1);
                        plugin.getLogger().info("[audit] bank page " + owner + " -> " + next + " for " + price + " gold by " + player.getName());
                        if (player.isOnline()) {
                            Messages.send(player, "economy.bank.page_bought", Text.ph("page", next), Text.ph("gold", Ui.amount(Currency.GOLD, price)));
                            player.playSound(Sound.sound(org.bukkit.Sound.BLOCK_IRON_TRAPDOOR_OPEN, Sound.Source.MASTER, 0.6f, 1.2f));
                        }
                    }
                    if (after != null && player.isOnline()) after.run();
                }));
    }

    private void refundGold(Player player, UUID account, long gold) {
        PlayerSession s = plugin.sessions().active(player);
        if (s != null && player.isOnline() && s.account().uuid().equals(account)) {
            long left = Funds.restore(s, Currency.GOLD, gold);
            profiles.saveNow(s);
            if (left <= 0) return;
            gold = left;
        }
        mail.send(account, MailRepository.Kind.SYSTEM, Messages.get("economy.mail.sender.bank"), Messages.get("economy.mail.restored.subject"),
                Messages.get("economy.mail.restored.body"), List.of(), Currency.GOLD, gold);
    }

    // ------------------------------------------------------------------ vault

    /** Most gold that can go into the vault now. */
    public long vaultDepositMax(PlayerSession s, BankView v) {
        return Math.max(0, Math.min(wallet.balance(s, Currency.GOLD), config.bank().vaultMax() - v.vault()));
    }

    /** Most gold that can come out of the vault now. */
    public long vaultWithdrawMax(PlayerSession s, BankView v) {
        return Math.max(0, Math.min(v.vault(), Funds.room(wallet, s, Currency.GOLD)));
    }

    public void vaultDeposit(Player player, BankView v, long amount, Runnable after) {
        PlayerSession s = plugin.sessions().active(player);
        if (s == null || amount <= 0) return;
        if (!guard.begin(player.getUniqueId())) return;
        // moving gold into the account's own vault is not spending: no CURRENCY_SPEND (a deposit / withdraw loop
        // would farm spend counters otherwise); the vault audit table records the move instead
        if (!Funds.take(s, Currency.GOLD, amount)) {
            guard.end(player.getUniqueId());
            refuse(player, "funds");
            return;
        }
        UUID account = s.account().uuid();
        long charId = s.character().id();
        long max = config.bank().vaultMax();
        long now = System.currentTimeMillis();
        profiles.saveNow(s).thenCompose(x -> db.transaction(c -> {
            long after2 = repo.vaultDeposit(c, account, amount, max);
            if (after2 >= 0) repo.audit(c, account, charId, amount, after2, "deposit", now);
            return after2;
        })).whenComplete((bal, err) -> plugin.sync(() -> {
            guard.end(player.getUniqueId());
            if (err != null || bal == null || bal < 0) {
                refundGold(player, account, amount);
                if (player.isOnline()) Messages.send(player, err == null ? "economy.bank.vault.full" : "economy.bank.failed");
            } else {
                v.vault(bal);
                plugin.getLogger().info("[audit] vault +" + amount + " " + account + " by " + player.getName() + " -> " + bal);
                if (player.isOnline()) Messages.send(player, "economy.bank.vault.deposited", Text.ph("gold", Ui.amount(Currency.GOLD, amount)),
                        Text.ph("balance", Ui.amount(Currency.GOLD, bal)));
            }
            if (after != null && player.isOnline()) after.run();
        }));
    }

    public void vaultWithdraw(Player player, BankView v, long amount, Runnable after) {
        PlayerSession s = plugin.sessions().active(player);
        if (s == null || amount <= 0) return;
        if (amount > Funds.room(wallet, s, Currency.GOLD)) {
            refuse(player, "wallet_full");
            return;
        }
        if (!guard.begin(player.getUniqueId())) return;
        UUID account = s.account().uuid();
        long charId = s.character().id();
        long now = System.currentTimeMillis();
        db.transaction(c -> {
            long after2 = repo.vaultWithdraw(c, account, amount);
            if (after2 >= 0) repo.audit(c, account, charId, -amount, after2, "withdraw", now);
            return after2;
        }).whenComplete((bal, err) -> plugin.sync(() -> {
            guard.end(player.getUniqueId());
            if (err != null || bal == null || bal < 0) {
                if (player.isOnline()) Messages.send(player, err == null ? "economy.bank.vault.short" : "economy.bank.failed");
                if (after != null && player.isOnline()) after.run();
                return;
            }
            v.vault(bal);
            PlayerSession now2 = plugin.sessions().active(player);
            if (now2 == null || now2.character().id() != charId || !player.isOnline()) {
                // the character is gone: put the gold back
                db.transaction(c -> {
                    long back = repo.vaultDeposit(c, account, amount, Long.MAX_VALUE);
                    repo.audit(c, account, charId, amount, back, "restore", System.currentTimeMillis());
                    return back;
                });
                return;
            }
            long left = Funds.restore(now2, Currency.GOLD, amount);
            profiles.saveNow(now2);
            if (left > 0) refundGold(player, account, left);
            plugin.getLogger().info("[audit] vault -" + amount + " " + account + " by " + player.getName() + " -> " + bal);
            Messages.send(player, "economy.bank.vault.withdrew", Text.ph("gold", Ui.amount(Currency.GOLD, amount)),
                    Text.ph("balance", Ui.amount(Currency.GOLD, bal)));
            if (after != null) after.run();
        }));
    }

    /** Last vault changes (callback on the main thread). */
    public void vaultHistory(UUID account, int limit, Consumer<List<BankRepository.AuditEntry>> callback) {
        db.async(c -> repo.history(c, account, limit)).whenComplete((l, e) -> plugin.sync(() -> callback.accept(e == null ? l : List.of())));
    }

    /** Housekeeping: drops vault audit rows older than {@code vault-audit-days}. */
    void purgeAudit() {
        long before = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(config.bank().vaultAuditDays());
        db.async(c -> repo.purgeAudit(c, before));
    }

    private void refuse(Player player, String why) {
        Messages.send(player, "economy.bank.refused", Text.ph("reason", Messages.get("economy.bank.refuse." + why)));
        player.playSound(Sound.sound(org.bukkit.Sound.BLOCK_NOTE_BLOCK_BASS, Sound.Source.MASTER, 0.5f, 0.7f));
    }
}
