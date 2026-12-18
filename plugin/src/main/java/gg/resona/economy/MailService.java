package gg.resona.economy;

import gg.resona.ResonaPlugin;
import gg.resona.core.economy.Currency;
import gg.resona.core.economy.WalletService;
import gg.resona.core.event.CharacterLoadEvent;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.data.Database;
import gg.resona.economy.common.Funds;
import gg.resona.economy.common.InventorySpace;
import gg.resona.economy.common.ItemCodec;
import gg.resona.economy.common.OpGuard;
import gg.resona.economy.common.Ui;
import gg.resona.economy.mail.ComposeState;
import gg.resona.economy.mail.MailMenu;
import gg.resona.economy.mail.MailRepository;
import gg.resona.economy.mail.MailRepository.Draft;
import gg.resona.economy.mail.MailRepository.Kind;
import gg.resona.economy.mail.MailRepository.Mail;
import gg.resona.hud.HudService;
import gg.resona.hud.Toast;
import gg.resona.item.ItemOverflowHandler;
import gg.resona.item.ItemService;
import gg.resona.profile.PlayerSession;
import gg.resona.profile.ProfileService;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.logging.Level;

/**
 * Account mailboxes ({@code resona_eco_mail}). Any character of the account reads and claims the account's mail.
 *
 * <p>Safety: attachments live only in the database until claimed. A claim first marks the rows claimed in a
 * transaction and only then hands the items over on the main thread (after checking free slots); if the player left in
 * between, the items are mailed back. Sending removes the items and gold first, saves the character, then inserts the
 * mail; a failed insert refunds everything. Also the item module's {@link ItemOverflowHandler}: rewards that do not
 * fit the inventory arrive here.
 */
public final class MailService implements ItemOverflowHandler, Listener {

    /** Claim target: everything of a mail, only its currency, or one attachment. */
    public record Target(long mailId, long attachmentId, boolean currencyOnly) {
        public static Target all(long mailId) {
            return new Target(mailId, -1, false);
        }

        public static Target currency(long mailId) {
            return new Target(mailId, -1, true);
        }

        public static Target item(long mailId, long attachmentId) {
            return new Target(mailId, attachmentId, false);
        }
    }

    private record Claimed(List<byte[]> items, List<long[]> currencies) {
    }

    private record Partial(Claimed claimed, boolean left) {
    }

    private final ResonaPlugin plugin;
    private final Database db;
    private final ItemService items;
    private final WalletService wallet;
    private final ProfileService profiles;
    private final MailRepository repo = new MailRepository();
    private final OpGuard guard = new OpGuard(15_000);
    private volatile EconomyConfig config;
    private BukkitTask cleanup;

    MailService(ResonaPlugin plugin, Database db, ItemService items, WalletService wallet, ProfileService profiles, EconomyConfig config) {
        this.plugin = plugin;
        this.db = db;
        this.items = items;
        this.wallet = wallet;
        this.profiles = profiles;
        this.config = config;
    }

    void config(EconomyConfig c) {
        boolean restart = config.mail().cleanupMinutes() != c.mail().cleanupMinutes();
        this.config = c;
        if (restart && cleanup != null) start();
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

    void start() {
        if (cleanup != null) cleanup.cancel();
        long period = config.mail().cleanupMinutes() * 60L * 20L;
        cleanup = Bukkit.getScheduler().runTaskTimer(plugin, this::cleanup, 20L * 30, period);
    }

    void stop() {
        if (cleanup != null) cleanup.cancel();
        cleanup = null;
    }

    // ------------------------------------------------------------------ sending (system)

    /**
     * Sends system mail. Items are serialized now (main thread) and split into mails of at most
     * {@code max-attachments}; the currency travels with the first one. Texts are components rendered now.
     *
     * @return future of the first mail id (completes on the DB thread)
     */
    public CompletableFuture<Long> send(UUID recipient, Kind kind, Component senderName, Component subject, Component body,
                                        List<ItemStack> attachments, Currency currency, long amount) {
        List<Draft> drafts = drafts(recipient, kind, senderName, subject, body, attachments, currency, amount, System.currentTimeMillis());
        return db.transaction(c -> {
            long first = 0;
            for (Draft d : drafts) {
                long id = repo.insert(c, d);
                if (first == 0) first = id;
            }
            return first;
        }).whenComplete((id, err) -> {
            if (err == null) plugin.sync(() -> notifyNew(recipient));
            else plugin.getLogger().log(Level.SEVERE, "System mail to " + recipient + " failed; items: " + dump(drafts), err);
        });
    }

    /** Builds drafts on the main thread (serializes items). */
    List<Draft> drafts(UUID recipient, Kind kind, Component senderName, Component subject, Component body, List<ItemStack> attachments,
                       Currency currency, long amount, long now) {
        String sender = Text.miniMessage().serialize(senderName);
        String subj = Text.miniMessage().serialize(subject);
        String text = Text.miniMessage().serialize(body);
        long expires = now + TimeUnit.DAYS.toMillis(config.mail().expireDays());
        int per = config.mail().maxAttachments();
        List<byte[]> bytes = new ArrayList<>();
        for (ItemStack s : attachments) if (s != null && !s.isEmpty()) bytes.add(ItemCodec.encode(s));
        List<Draft> out = new ArrayList<>();
        boolean money = currency != null && amount > 0;
        int i = 0;
        do {
            boolean first = out.isEmpty();
            // the currency takes one attachment cell of the first mail
            int room = first && money ? Math.max(1, per - 1) : per;
            List<byte[]> chunk = bytes.subList(Math.min(i, bytes.size()), Math.min(bytes.size(), i + room));
            out.add(new Draft(recipient, null, sender, kind, subj, text, first && money ? currency : null, first && money ? amount : 0,
                    now, expires, List.copyOf(chunk)));
            i += room;
        } while (i < bytes.size());
        return out;
    }

    private static String dump(List<Draft> drafts) {
        StringBuilder sb = new StringBuilder();
        for (Draft d : drafts) {
            for (byte[] b : d.items()) sb.append(Base64.getEncoder().encodeToString(b)).append(' ');
            if (d.currency() != null) sb.append(d.currency().id()).append('=').append(d.amount()).append(' ');
        }
        return sb.toString().trim();
    }

    /** Item overflow (main thread): every item goes to the player's mailbox. */
    @Override
    public boolean deliver(Player player, List<ItemStack> overflow) {
        PlayerSession s = plugin.sessions().get(player);
        if (s == null || overflow.isEmpty()) return false;
        UUID account = s.account().uuid();
        List<ItemStack> copies = overflow.stream().map(ItemStack::clone).toList();
        List<Draft> drafts = drafts(account, Kind.OVERFLOW, Messages.get("economy.mail.sender.system"),
                Messages.get("economy.mail.overflow.subject"), Messages.get("economy.mail.overflow.body"), copies, null, 0,
                System.currentTimeMillis());
        db.transaction(c -> {
            for (Draft d : drafts) repo.insert(c, d);
            return null;
        }).whenComplete((v, err) -> plugin.sync(() -> {
            if (err == null) {
                notifyNew(account);
                return;
            }
            plugin.getLogger().log(Level.SEVERE, "Overflow mail for " + player.getName() + " failed; dropping at the player. Items: "
                    + dump(drafts), err);
            if (player.isOnline()) {
                for (ItemStack it : copies) player.getWorld().dropItem(player.getLocation(), it);
            }
        }));
        return true;
    }

    // ------------------------------------------------------------------ reading

    /** Loads the mailbox and opens the mail window. */
    public void open(Player player) {
        open(player, null);
    }

    /** {@link #open(Player)} with a back button (null = close button) at slot 45. */
    public void open(Player player, Runnable back) {
        PlayerSession s = plugin.sessions().active(player);
        if (s == null) return;
        load(s.account().uuid(), list -> {
            if (plugin.sessions().active(player) == null) return;
            new MailMenu(player, this, list, 0, back).open();
        });
    }

    /** Loads the mailbox (callback on the main thread, only if the owner is still online). */
    public void load(UUID account, Consumer<List<Mail>> callback) {
        long now = System.currentTimeMillis();
        int limit = config.mail().listLimit();
        db.async(c -> repo.list(c, account, now, limit)).whenComplete((list, err) -> plugin.sync(() -> {
            if (err != null) {
                Player p = Bukkit.getPlayer(account);
                if (p != null) Messages.send(p, "economy.mail.error");
                return;
            }
            if (Bukkit.getPlayer(account) != null) callback.accept(list);
        }));
    }

    /** Unread mail count (callback on the main thread). */
    public void unread(UUID account, Consumer<Integer> callback) {
        long now = System.currentTimeMillis();
        db.async(c -> repo.unreadCount(c, account, now)).thenAccept(n -> plugin.sync(() -> callback.accept(n)));
    }

    public void markRead(Player player, long mailId, Runnable after) {
        PlayerSession s = plugin.sessions().active(player);
        if (s == null) return;
        UUID account = s.account().uuid();
        db.async(c -> {
            repo.markRead(c, account, mailId, System.currentTimeMillis());
            return null;
        }).whenComplete((v, e) -> plugin.sync(after));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onCharacterLoad(CharacterLoadEvent e) {
        Player p = e.session().player();
        UUID account = e.session().account().uuid();
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!p.isOnline()) return;
            unread(account, n -> {
                if (n <= 0 || !p.isOnline()) return;
                Messages.send(p, "economy.mail.unread_join", Text.ph("count", n));
                toast(p, Messages.get("economy.mail.unread_toast", Text.ph("count", n)));
            });
        }, 60L);
    }

    void notifyNew(UUID account) {
        Player p = Bukkit.getPlayer(account);
        if (p == null || plugin.sessions().active(p) == null) return;
        Messages.send(p, "economy.mail.arrived");
        toast(p, Messages.get("economy.mail.arrived_toast"));
        if (p.getOpenInventory().getTopInventory().getHolder(false) instanceof MailMenu m) reload(p, m);
    }

    private void toast(Player p, Component text) {
        plugin.services().find(HudService.class).ifPresent(h ->
                h.notify(p, Toast.of(Toast.Kind.INFO, text).withIcon("icon.ui.npc_banker").withKey("economy.mail")));
    }

    /** Reloads the list into an open mail window. */
    public void reload(Player p, MailMenu menu) {
        PlayerSession s = plugin.sessions().active(p);
        if (s == null) return;
        load(s.account().uuid(), list -> {
            if (p.getOpenInventory().getTopInventory().getHolder(false) == menu) menu.update(list);
        });
    }

    MailRepository repo() {
        return repo;
    }

    // ------------------------------------------------------------------ claiming

    /**
     * Claims everything of one mail by id (used right after a market purchase so the item lands in the inventory
     * when there is room; otherwise it simply stays in the mailbox).
     */
    public void claimMail(Player player, long mailId, Runnable after) {
        PlayerSession s = plugin.sessions().active(player);
        if (s == null || !guard.begin(player.getUniqueId())) return;
        UUID account = s.account().uuid();
        int free = InventorySpace.emptySlots(player.getInventory());
        long now = System.currentTimeMillis();
        db.transaction(c -> {
            List<byte[]> got = new ArrayList<>();
            List<long[]> cur = new ArrayList<>();
            boolean left = false;
            for (long id : repo.attachmentIds(c, mailId)) {
                if (got.size() >= free) {
                    left = true;
                    break;
                }
                byte[] b = repo.claimItem(c, account, mailId, id, now);
                if (b != null) got.add(b);
            }
            long[] r = repo.claimCurrency(c, account, mailId, now);
            if (r != null) cur.add(r);
            return new Partial(new Claimed(got, cur), left);
        }).whenComplete((res, err) -> plugin.sync(() -> {
            guard.end(player.getUniqueId());
            if (err == null) apply(player, account, res.claimed(), res.left());
            if (after != null && player.isOnline()) after.run();
        }));
    }

    public boolean busy(Player p) {
        return guard.isBusy(p.getUniqueId());
    }

    /**
     * Claims attachments: of one mail ({@link Target}) or, with {@code targets} spanning several mails, "claim all".
     * Items are claimed only up to the free inventory slots; the rest stays in the mailbox.
     */
    public void claim(Player player, List<Mail> mails, List<Target> targets, Runnable after) {
        PlayerSession s = plugin.sessions().active(player);
        if (s == null || targets.isEmpty()) return;
        if (!guard.begin(player.getUniqueId())) return;
        UUID account = s.account().uuid();
        int free = InventorySpace.emptySlots(player.getInventory());
        List<long[]> itemTargets = new ArrayList<>();   // {mailId, attachmentId}
        List<Long> currencyTargets = new ArrayList<>();
        boolean skipped = false;
        for (Target t : targets) {
            Mail m = mails.stream().filter(x -> x.id() == t.mailId()).findFirst().orElse(null);
            if (m == null) continue;
            if (m.hasCurrency() && (t.currencyOnly() || t.attachmentId() < 0)) currencyTargets.add(m.id());
            if (t.currencyOnly()) continue;
            for (MailRepository.Attachment a : m.attachments()) {
                if (t.attachmentId() >= 0 && a.id() != t.attachmentId()) continue;
                if (itemTargets.size() >= free) {
                    skipped = true;
                    continue;
                }
                itemTargets.add(new long[]{m.id(), a.id()});
            }
        }
        if (itemTargets.isEmpty() && currencyTargets.isEmpty()) {
            guard.end(player.getUniqueId());
            Messages.send(player, skipped ? "economy.mail.no_space" : "economy.mail.nothing");
            if (after != null) after.run();
            return;
        }
        boolean partial = skipped;
        long now = System.currentTimeMillis();
        db.transaction(c -> {
            List<byte[]> got = new ArrayList<>();
            List<long[]> cur = new ArrayList<>();
            for (long[] it : itemTargets) {
                byte[] b = repo.claimItem(c, account, it[0], it[1], now);
                if (b != null) got.add(b);
            }
            for (long id : currencyTargets) {
                long[] r = repo.claimCurrency(c, account, id, now);
                if (r != null) cur.add(r);
            }
            return new Claimed(got, cur);
        }).whenComplete((res, err) -> plugin.sync(() -> {
            guard.end(player.getUniqueId());
            if (err != null) {
                if (player.isOnline()) Messages.send(player, "economy.mail.error");
            } else {
                apply(player, account, res, partial);
            }
            if (after != null && player.isOnline()) after.run();
        }));
    }

    private void apply(Player player, UUID account, Claimed res, boolean partial) {
        List<ItemStack> stacks = new ArrayList<>();
        for (byte[] b : res.items()) {
            ItemStack it = ItemCodec.decode(b, "mail claim of " + account);
            if (it != null) stacks.add(it);
        }
        PlayerSession s = plugin.sessions().active(player);
        if (s == null || !player.isOnline()) {
            // the claimer left before the items arrived: put everything back into the mailbox
            restore(account, stacks, res.currencies());
            return;
        }
        if (!stacks.isEmpty()) items.give(player, stacks.toArray(ItemStack[]::new));
        for (long[] c : res.currencies()) {
            Currency cur = Currency.values()[(int) c[0]];
            if (c.length > 2 && c[2] == 0) {
                // returned player mail: the sender's own gold, not an earning
                long left = Funds.restore(s, cur, c[1]);
                if (left > 0) restore(account, List.of(), List.<long[]>of(new long[]{c[0], left, 0}));
            } else {
                wallet.deposit(s, cur, c[1], "mail");
            }
        }
        profiles.saveNow(s);
        if (!stacks.isEmpty() || !res.currencies().isEmpty()) {
            List<Component> parts = new ArrayList<>();
            if (!stacks.isEmpty()) parts.add(Messages.get("economy.mail.claimed_items", Text.ph("count", stacks.size())));
            for (long[] c : res.currencies()) parts.add(Ui.amount(Currency.values()[(int) c[0]], c[1]));
            Messages.send(player, "economy.mail.claimed", Text.ph("what",
                    Component.join(net.kyori.adventure.text.JoinConfiguration.separator(Messages.get("economy.price.separator")), parts)));
            player.playSound(Sound.sound(org.bukkit.Sound.ITEM_BUNDLE_REMOVE_ONE, Sound.Source.MASTER, 0.7f, 1.0f));
        }
        if (partial) Messages.send(player, "economy.mail.partial");
    }

    private void restore(UUID account, List<ItemStack> stacks, List<long[]> currencies) {
        long gold = 0;
        List<ItemStack> list = new ArrayList<>(stacks);
        for (long[] c : currencies) {
            Currency cur = Currency.values()[(int) c[0]];
            if (cur == Currency.GOLD) gold += c[1];
            else send(account, Kind.SYSTEM, Messages.get("economy.mail.sender.system"), Messages.get("economy.mail.restored.subject"),
                    Messages.get("economy.mail.restored.body"), List.of(), cur, c[1]);
        }
        if (!list.isEmpty() || gold > 0) {
            send(account, Kind.SYSTEM, Messages.get("economy.mail.sender.system"), Messages.get("economy.mail.restored.subject"),
                    Messages.get("economy.mail.restored.body"), list, gold > 0 ? Currency.GOLD : null, gold);
        }
    }

    /** Deletes a mail with nothing left to claim. */
    public void delete(Player player, long mailId, Runnable after) {
        PlayerSession s = plugin.sessions().active(player);
        if (s == null || !guard.begin(player.getUniqueId())) return;
        UUID account = s.account().uuid();
        db.transaction(c -> repo.deleteEmpty(c, account, mailId)).whenComplete((ok, err) -> plugin.sync(() -> {
            guard.end(player.getUniqueId());
            if (!player.isOnline()) return;
            if (err != null || !Boolean.TRUE.equals(ok)) Messages.send(player, "economy.mail.delete_failed");
            if (after != null) after.run();
        }));
    }

    // ------------------------------------------------------------------ player mail

    /** Item attachments a player mail may carry (gold takes one cell). */
    public int maxItems(long gold) {
        return Math.max(0, config.mail().maxAttachments() - (gold > 0 ? 1 : 0));
    }

    /** Postage of a player mail with {@code attachments} items. */
    public long postage(int attachments) {
        return config.mail().postage() + config.mail().postagePerAttachment() * attachments;
    }

    /** Resolves a typed recipient name to {uuid, current name} (callback on the main thread; null = unknown). */
    public void findRecipient(String name, Consumer<String[]> callback) {
        db.async(c -> MailRepository.findAccount(c, name)).whenComplete((r, err) -> plugin.sync(() -> callback.accept(err == null ? r : null)));
    }

    /** Problem with a compose state (lang key under {@code economy.mail.compose.refuse.}) or null. */
    public String composeProblem(Player player, ComposeState st) {
        PlayerSession s = plugin.sessions().active(player);
        if (s == null) return "no_character";
        if (st.recipient() == null) return "no_recipient";
        if (st.recipient().equals(s.account().uuid())) return "self";
        if (st.attachments().isEmpty() && st.gold() <= 0 && st.message().isBlank()) return "empty";
        if (st.attachments().size() > maxItems(st.gold())) return "too_many";
        PlayerInventory inv = player.getInventory();
        for (ComposeState.Pick pick : st.attachments()) {
            ItemStack cur = inv.getItem(pick.slot());
            if (cur == null || !cur.isSimilar(pick.snapshot()) || cur.getAmount() != pick.snapshot().getAmount()) return "changed";
            if (!items.isTradeable(cur)) return "untradeable";
        }
        long cost;
        try {
            cost = Math.addExact(st.gold(), postage(st.attachments().size()));
        } catch (ArithmeticException e) {
            return "funds";
        }
        if (!wallet.has(s, Currency.GOLD, cost)) return "funds";
        return null;
    }

    /** Sends a player mail; {@code done} gets true on success (main thread). */
    public void sendPlayerMail(Player player, ComposeState st, Consumer<Boolean> done) {
        PlayerSession s = plugin.sessions().active(player);
        String problem = composeProblem(player, st);
        if (s == null || problem != null) {
            if (problem != null) Messages.send(player, "economy.mail.compose.refused",
                    Text.ph("reason", Messages.get("economy.mail.compose.refuse." + problem)));
            done.accept(false);
            return;
        }
        if (!guard.begin(player.getUniqueId())) {
            done.accept(false);
            return;
        }
        PlayerInventory inv = player.getInventory();
        List<ItemStack> taken = new ArrayList<>();
        List<byte[]> bytes = new ArrayList<>();
        for (ComposeState.Pick pick : st.attachments()) {
            ItemStack cur = inv.getItem(pick.slot());
            taken.add(cur.clone());
            bytes.add(ItemCodec.encode(cur));
        }
        long postage = postage(taken.size());
        long total = st.gold() + postage;
        if (!wallet.withdraw(s, Currency.GOLD, total, "mail_send")) {
            guard.end(player.getUniqueId());
            Messages.send(player, "economy.mail.compose.refused", Text.ph("reason", Messages.get("economy.mail.compose.refuse.funds")));
            done.accept(false);
            return;
        }
        for (ComposeState.Pick pick : st.attachments()) inv.setItem(pick.slot(), null);
        items.inventoryChanged(player);
        long now = System.currentTimeMillis();
        long deliver = now + TimeUnit.MINUTES.toMillis(config.mail().playerDelayMinutes());
        Draft d = new Draft(st.recipient(), s.account().uuid(), player.getName(), Kind.PLAYER, "", st.message(),
                st.gold() > 0 ? Currency.GOLD : null, st.gold(), deliver, deliver + TimeUnit.DAYS.toMillis(config.mail().expireDays()),
                List.copyOf(bytes));
        UUID recipient = st.recipient();
        String recipientName = st.recipientName();
        profiles.saveNow(s).thenCompose(x -> db.transaction(c -> repo.insert(c, d)))
                .whenComplete((id, err) -> plugin.sync(() -> {
                    guard.end(player.getUniqueId());
                    if (err != null) {
                        plugin.getLogger().log(Level.SEVERE, "Player mail from " + player.getName() + " failed; refunding", err);
                        refund(player, s.account().uuid(), taken, total);
                        done.accept(false);
                        return;
                    }
                    plugin.getLogger().info("[audit] mail " + id + " " + player.getName() + " -> " + recipientName + " items=" + taken.size()
                            + " gold=" + st.gold());
                    if (player.isOnline()) {
                        Messages.send(player, config.mail().playerDelayMinutes() > 0 ? "economy.mail.compose.sent_delayed" : "economy.mail.compose.sent",
                                Text.ph("name", Text.escape(recipientName)), Text.ph("postage", Ui.amount(Currency.GOLD, postage)),
                                Text.ph("minutes", config.mail().playerDelayMinutes()));
                        player.playSound(Sound.sound(org.bukkit.Sound.ITEM_BOOK_PAGE_TURN, Sound.Source.MASTER, 0.8f, 1.0f));
                    }
                    if (config.mail().playerDelayMinutes() == 0) notifyNew(recipient);
                    done.accept(true);
                }));
    }

    private void refund(Player player, UUID account, List<ItemStack> taken, long gold) {
        PlayerSession now = plugin.sessions().active(player);
        if (now != null && player.isOnline()) {
            long left = Funds.restore(now, Currency.GOLD, gold);
            items.give(player, taken.toArray(ItemStack[]::new));
            if (left > 0) send(account, Kind.SYSTEM, Messages.get("economy.mail.sender.system"), Messages.get("economy.mail.restored.subject"),
                    Messages.get("economy.mail.restored.body"), List.of(), Currency.GOLD, left);
            profiles.saveNow(now);
            Messages.send(player, "economy.mail.compose.failed");
        } else {
            send(account, Kind.SYSTEM, Messages.get("economy.mail.sender.system"), Messages.get("economy.mail.restored.subject"),
                    Messages.get("economy.mail.restored.body"), taken, Currency.GOLD, gold);
        }
    }

    // ------------------------------------------------------------------ cleanup

    private void cleanup() {
        long now = System.currentTimeMillis();
        long expire = TimeUnit.DAYS.toMillis(config.mail().expireDays());
        Component system = Messages.get("economy.mail.sender.system");
        String sysName = Text.miniMessage().serialize(system);
        String returnedSubject = Text.miniMessage().serialize(Messages.get("economy.mail.returned.subject"));
        String returnedBody = Text.miniMessage().serialize(Messages.get("economy.mail.returned.body"));
        db.transaction(c -> {
            int n = 0;
            for (MailRepository.Expired e : repo.expired(c, now, 200)) {
                Draft back = null;
                if (e.kind() == Kind.PLAYER && e.sender() != null && (e.items() > 0 || (e.currency() != null && e.amount() > 0))) {
                    back = new Draft(e.sender(), null, sysName, Kind.RETURNED, returnedSubject, returnedBody, e.currency(), e.amount(), now,
                            now + expire, List.of());
                }
                repo.expire(c, e, back);
                n++;
            }
            repo.purge(c, now - TimeUnit.DAYS.toMillis(7));
            return n;
        }).whenComplete((n, err) -> {
            if (err == null && n > 0) plugin.getLogger().info("Mail cleanup: " + n + " expired mail(s) processed");
        });
    }
}
