package gg.resona.social;

import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.hud.Toast;
import gg.resona.item.ItemService;
import gg.resona.profile.PlayerSession;
import gg.resona.social.common.Buttons;
import gg.resona.social.common.Funds;
import gg.resona.social.common.Icons;
import gg.resona.social.common.InviteBook;
import gg.resona.social.common.SocialContext;
import gg.resona.social.common.SocialPrefs;
import gg.resona.social.trade.Trade;
import gg.resona.social.trade.TradeMenu;
import gg.resona.social.trade.TradeState;
import gg.resona.ui.screen.TextInputScreen;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Player-to-player trades: a request (command, party/friend menus or sneak + right click on the player), then a
 * two-sided window. Offers point at inventory slots; any change to either offer clears both confirmations; once both
 * confirm a countdown runs and the swap happens on the main thread after a full re-check:
 * both online with the same characters, close enough, out of combat; every offered stack still in its slot exactly as
 * offered (same item, amount and uid) and tradeable; gold present and within the receiver's wallet cap; room for what
 * each receives after their own offer leaves. Then both inventories and wallets change in the same tick and both
 * characters are saved. Main thread.
 */
public final class TradeService {

    private final SocialContext ctx;
    private final InviteBook<UUID, Boolean> requests = new InviteBook<>();
    private final Map<UUID, Trade> byPlayer = new HashMap<>();
    private long nextId = 1;

    public TradeService(SocialContext ctx) {
        this.ctx = ctx;
    }

    public SocialContext ctx() {
        return ctx;
    }

    public Trade trade(Player p) {
        return byPlayer.get(p.getUniqueId());
    }

    public boolean trading(Player p) {
        return byPlayer.containsKey(p.getUniqueId());
    }

    // ------------------------------------------------------------------ requests

    public void request(Player from, Player to) {
        if (to == null || !to.isOnline()) {
            fail(from, "social.trade.err.not_online");
            return;
        }
        String why = refusal(from, to);
        if (why != null) {
            fail(from, why, Text.ph("player", to.getName()), Text.ph("distance", (int) ctx.config().trade().maxDistance()));
            return;
        }
        SocialPrefs tp = ctx.prefs(to);
        if (ctx.blocks(to.getUniqueId(), from.getUniqueId()) || (tp != null && !tp.tradeRequests)) {
            fail(from, "social.trade.err.requests_off", Text.ph("player", to.getName()));
            return;
        }
        long now = ctx.now();
        // a crossed request is an acceptance
        if (requests.peek(to.getUniqueId(), from.getUniqueId(), now) != null) {
            accept(from, to);
            return;
        }
        long ttl = ctx.config().trade().requestMs();
        if (!requests.put(from.getUniqueId(), to.getUniqueId(), Boolean.TRUE, now, ttl)) {
            fail(from, "social.trade.err.already_requested", Text.ph("player", to.getName()));
            return;
        }
        SocialContext.send(from, "social.trade.request_sent", Text.ph("player", to.getName()), Text.ph("seconds", ttl / 1000));
        to.sendMessage(Messages.get("social.trade.request_received", Text.ph("player", from.getName()),
                Text.ph("accept", Buttons.accept("/trade accept " + from.getName())),
                Text.ph("decline", Buttons.decline("/trade decline " + from.getName()))));
        SocialContext.ping(to);
        ctx.toast(to, Toast.Kind.INFO, "trade_request", "social.trade.toast.request", Text.ph("player", from.getName()));
    }

    /** Why these two cannot trade now (lang key, placeholders player/distance), or null. */
    private String refusal(Player a, Player b) {
        if (a.equals(b)) return "social.trade.err.self";
        PlayerSession sa = ctx.active(a);
        if (sa == null) return "social.common.err.no_character";
        PlayerSession sb = ctx.active(b);
        if (sb == null) return "social.trade.err.target_no_character";
        if (trading(a)) return "social.trade.err.already_trading";
        if (trading(b)) return "social.trade.err.target_trading";
        if (ctx.blocks(a.getUniqueId(), b.getUniqueId())) return "social.common.err.you_blocked";
        if (!near(a, b)) return "social.trade.err.too_far";
        if (sa.isDead() || sb.isDead()) return "social.trade.err.dead";
        if (sa.inCombat()) return "social.trade.err.in_combat";
        if (sb.inCombat()) return "social.trade.err.target_in_combat";
        return null;
    }

    private boolean near(Player a, Player b) {
        if (!a.getWorld().equals(b.getWorld())) return false;
        double d = ctx.config().trade().maxDistance();
        return a.getLocation().distanceSquared(b.getLocation()) <= d * d;
    }

    public void accept(Player to, Player from) {
        long now = ctx.now();
        InviteBook.Invite<UUID, Boolean> req;
        if (from != null) {
            req = requests.take(from.getUniqueId(), to.getUniqueId(), now);
        } else {
            List<InviteBook.Invite<UUID, Boolean>> all = requests.to(to.getUniqueId(), now);
            if (all.size() > 1) {
                fail(to, "social.trade.err.which_request");
                return;
            }
            req = all.isEmpty() ? null : requests.take(all.getFirst().from(), to.getUniqueId(), now);
        }
        if (req == null) {
            fail(to, "social.trade.err.no_request");
            return;
        }
        Player requester = Bukkit.getPlayer(req.from());
        if (requester == null || !requester.isOnline()) {
            fail(to, "social.trade.err.not_online");
            return;
        }
        String why = refusal(to, requester);
        if (why != null) {
            fail(to, why, Text.ph("player", requester.getName()), Text.ph("distance", (int) ctx.config().trade().maxDistance()));
            return;
        }
        open(requester, to, now);
    }

    public void decline(Player to, Player from) {
        long now = ctx.now();
        InviteBook.Invite<UUID, Boolean> req = from == null ? null : requests.take(from.getUniqueId(), to.getUniqueId(), now);
        if (from == null) {
            List<InviteBook.Invite<UUID, Boolean>> all = requests.to(to.getUniqueId(), now);
            if (all.size() == 1) req = requests.take(all.getFirst().from(), to.getUniqueId(), now);
        }
        if (req == null) {
            fail(to, "social.trade.err.no_request");
            return;
        }
        SocialContext.send(to, "social.trade.declined_self");
        Player requester = Bukkit.getPlayer(req.from());
        if (requester != null) SocialContext.send(requester, "social.trade.declined", Text.ph("player", to.getName()));
    }

    /** Sneak + right click on a player: accepts their pending request or sends one. */
    public void interact(Player clicker, Player target) {
        if (requests.peek(target.getUniqueId(), clicker.getUniqueId(), ctx.now()) != null) accept(clicker, target);
        else request(clicker, target);
    }

    // ------------------------------------------------------------------ session

    private void open(Player a, Player b, long now) {
        requests.forget(a.getUniqueId());
        requests.forget(b.getUniqueId());
        var cfg = ctx.config().trade();
        TradeState<Trade.Offer> state = new TradeState<>(cfg.maxItems(), cfg.countdownMs(), cfg.changeLockMs(), (x, y) -> x.slot() == y.slot());
        Trade t = new Trade(nextId++, a.getUniqueId(), a.getName(), ctx.active(a).character().id(), b.getUniqueId(), b.getName(),
                ctx.active(b).character().id(), state, now);
        byPlayer.put(a.getUniqueId(), t);
        byPlayer.put(b.getUniqueId(), t);
        showMenu(t, 0);
        showMenu(t, 1);
        SocialContext.ping(a);
        SocialContext.ping(b);
    }

    private void showMenu(Trade t, int side) {
        Player p = Bukkit.getPlayer(t.player(side));
        if (p == null) return;
        TradeMenu m = new TradeMenu(p, this, t, side);
        t.menu(side, m);
        t.input(side, false);
        t.inputSince(side, 0);
        t.detachedSince(side, 0);
        m.open();
    }

    /** Re-renders both windows (those currently open). */
    public void refresh(Trade t) {
        for (int side = 0; side < 2; side++) {
            TradeMenu m = t.menu(side);
            Player p = Bukkit.getPlayer(t.player(side));
            if (m != null && p != null && p.getOpenInventory().getTopInventory().getHolder(false) == m) m.refresh();
        }
    }

    /** Offers (or withdraws) the stack in inventory slot {@code slot} of the player's storage. */
    public void toggleOffer(Player p, int slot) {
        Trade t = trade(p);
        if (t == null || slot < 0 || slot > 35) return;
        int side = t.side(p.getUniqueId());
        long now = ctx.now();
        int idx = t.offerIndex(side, slot);
        TradeState.Result r;
        if (idx >= 0) {
            r = t.state().removeItem(side, idx, now);
        } else {
            ItemStack it = p.getInventory().getItem(slot);
            if (it == null || it.isEmpty()) return;
            if (Icons.isMenuItem(it)) return;
            ItemService items = ctx.items();
            if (items != null && !items.isTradeable(it)) {
                fail(p, "social.trade.err.untradeable");
                return;
            }
            String uid = items == null ? null : items.uid(it).orElse(null);
            r = t.state().addItem(side, new Trade.Offer(slot, it.clone(), uid), now);
        }
        if (r == TradeState.Result.FULL) fail(p, "social.trade.err.offer_full", Text.ph("max", ctx.config().trade().maxItems()));
        changed(t, r, now);
    }

    public void removeOffer(Player p, int index) {
        Trade t = trade(p);
        if (t == null) return;
        long now = ctx.now();
        changed(t, t.state().removeItem(t.side(p.getUniqueId()), index, now), now);
    }

    /** Opens the gold amount input (anvil); the trade window comes back afterwards. */
    public void goldInput(Player p) {
        Trade t = trade(p);
        if (t == null) return;
        int side = t.side(p.getUniqueId());
        PlayerSession s = ctx.active(p);
        if (s == null) return;
        long balance = Funds.balance(s);
        t.input(side, true);
        t.inputSince(side, ctx.now());
        long current = t.state().gold(side);
        TextInputScreen.builder(p)
                .coverInventory(false)
                .title(Messages.get("social.trade.gold.title"))
                .label(Messages.get("social.trade.gold.label", Text.ph("balance", Formats.integer(balance))))
                .prompt(Messages.get("social.trade.gold.prompt"))
                .initial(current > 0 ? Long.toString(current) : "")
                .validator(text -> {
                    long v = parseGold(text);
                    if (v < 0) return Messages.get("social.trade.gold.invalid");
                    PlayerSession cs = ctx.active(p);
                    if (cs == null || v > Funds.balance(cs)) return Messages.get("social.trade.gold.too_much");
                    return null;
                })
                .confirmLabel(Messages.get("social.trade.gold.confirm"))
                .cancelLabel(Messages.get("social.common.back"))
                .onSubmit((pl, text) -> {
                    Trade cur = trade(pl);
                    if (cur != t) return;
                    long now = ctx.now();
                    changed(t, t.state().setGold(side, Math.max(0, parseGold(text)), now), now);
                    showMenu(t, side);
                })
                .onCancel(pl -> {
                    if (trade(pl) == t) showMenu(t, side);
                })
                .build().show();
    }

    /** Digits with optional thousands separators; -1 when invalid. */
    static long parseGold(String raw) {
        if (raw == null) return -1;
        String s = raw.strip().replace(",", "").replace("_", "");
        if (s.isEmpty()) return 0;
        if (!s.matches("\\d{1,13}")) return -1;
        return Long.parseLong(s);
    }

    public void toggleConfirm(Player p) {
        Trade t = trade(p);
        if (t == null) return;
        int side = t.side(p.getUniqueId());
        long now = ctx.now();
        TradeState.Result r = t.state().confirmed(side) ? t.state().unconfirm(side) : t.state().confirm(side, now);
        switch (r) {
            case LOCKED -> fail(p, "social.trade.err.locked", Text.ph("seconds", String.format(java.util.Locale.ROOT, "%.1f",
                    t.state().lockRemaining(now) / 1000.0)));
            case INVALID -> fail(p, "social.trade.err.empty");
            case OK -> {
                t.touch(now);
                SocialContext.ping(p);
                Player other = Bukkit.getPlayer(t.player(1 - side));
                if (other != null && t.state().confirmed(side)) SocialContext.ping(other);
            }
            default -> {
            }
        }
        refresh(t);
    }

    private void changed(Trade t, TradeState.Result r, long now) {
        if (r != TradeState.Result.OK) return;
        t.touch(now);
        refresh(t);
    }

    /** Window closed: Escape cancels; another window (gold input) does not. */
    public void menuClosed(Trade t, int side, TradeMenu menu, InventoryCloseEvent.Reason reason) {
        if (!t.state().active() || t.menu(side) != menu) return;
        if (reason == InventoryCloseEvent.Reason.OPEN_NEW) {
            t.detachedSince(side, ctx.now());
            return;
        }
        Player p = Bukkit.getPlayer(t.player(side));
        cancel(t, "social.trade.cancelled_by", p == null ? t.name(side) : p.getName());
    }

    public void cancel(Player p) {
        Trade t = trade(p);
        if (t == null) {
            fail(p, "social.trade.err.not_trading");
            return;
        }
        cancel(t, "social.trade.cancelled_by", p.getName());
    }

    /** Ends a trade without moving anything. */
    public void cancel(Trade t, String key, String who) {
        if (!t.state().active()) return;
        t.state().cancel();
        end(t);
        for (int side = 0; side < 2; side++) {
            Player p = Bukkit.getPlayer(t.player(side));
            if (p == null) continue;
            SocialContext.send(p, key, Text.ph("player", who == null ? "" : who));
            SocialContext.deny(p);
        }
    }

    private void end(Trade t) {
        byPlayer.remove(t.player(0), t);
        byPlayer.remove(t.player(1), t);
        for (int side = 0; side < 2; side++) {
            Player p = Bukkit.getPlayer(t.player(side));
            TradeMenu m = t.menu(side);
            if (p != null && m != null && p.getOpenInventory().getTopInventory().getHolder(false) == m) p.closeInventory(InventoryCloseEvent.Reason.PLUGIN);
            else if (p != null && t.input(side)) p.closeInventory(InventoryCloseEvent.Reason.PLUGIN);
        }
    }

    // ------------------------------------------------------------------ ticking

    /** Every 5 ticks: countdowns, swaps, distance / combat / idle checks. */
    public void tick() {
        long now = ctx.now();
        requests.purge(now);
        for (Trade t : List.copyOf(new java.util.LinkedHashSet<>(byPlayer.values()))) {
            if (!t.state().active()) {
                end(t);
                continue;
            }
            Player a = Bukkit.getPlayer(t.player(0));
            Player b = Bukkit.getPlayer(t.player(1));
            if (a == null || b == null) {
                cancel(t, "social.trade.cancelled_left", a == null ? t.name(0) : t.name(1));
                continue;
            }
            String why = liveProblem(t, a, b);
            if (why != null) {
                cancel(t, why, null);
                continue;
            }
            if (now - t.lastActivity() > ctx.config().trade().idleTimeoutMs()) {
                cancel(t, "social.trade.cancelled_idle", null);
                continue;
            }
            if (detached(t, 0, a, now) || detached(t, 1, b, now)) {
                cancel(t, "social.trade.cancelled_closed", null);
                continue;
            }
            // a gold input left open too long goes back to the trade window (trade.input-timeout-seconds)
            for (int side = 0; side < 2; side++) {
                if (t.input(side) && t.inputSince(side) > 0 && now - t.inputSince(side) > ctx.config().trade().inputTimeoutMs()) showMenu(t, side);
            }
            if (t.state().due(now)) {
                swap(t, a, b);
            } else if (t.state().phase() == TradeState.Phase.COUNTDOWN || t.state().lockRemaining(now) > 0) {
                refresh(t);
            }
        }
    }

    /**
     * A side that left the window for something other than the gold input for more than 2 s. The gold input only
     * counts while an anvil view is actually open (a closed input that never called back must not hold the trade).
     */
    private boolean detached(Trade t, int side, Player p, long now) {
        TradeMenu m = t.menu(side);
        boolean showing = m != null && p.getOpenInventory().getTopInventory().getHolder(false) == m;
        boolean inInput = t.input(side) && p.getOpenInventory() instanceof org.bukkit.inventory.view.AnvilView;
        if (showing || inInput) {
            t.detachedSince(side, 0);
            return false;
        }
        if (t.detachedSince(side) == 0) t.detachedSince(side, now);
        return now - t.detachedSince(side) > 2000;
    }

    private String liveProblem(Trade t, Player a, Player b) {
        PlayerSession sa = ctx.active(a);
        PlayerSession sb = ctx.active(b);
        if (sa == null || sb == null || sa.character().id() != t.character(0) || sb.character().id() != t.character(1)) {
            return "social.trade.cancelled_left";
        }
        if (!near(a, b)) return "social.trade.cancelled_far";
        if (sa.isDead() || sb.isDead() || sa.inCombat() || sb.inCombat()) return "social.trade.cancelled_combat";
        return null;
    }

    // ------------------------------------------------------------------ swap

    private void swap(Trade t, Player a, Player b) {
        PlayerSession sa = ctx.active(a);
        PlayerSession sb = ctx.active(b);
        TradeState<Trade.Offer> st = t.state();
        String problem = checkOffers(a, st.items(0));
        if (problem == null) problem = checkOffers(b, st.items(1));
        long goldA = st.gold(0);
        long goldB = st.gold(1);
        if (problem == null && (Funds.balance(sa) < goldA || Funds.balance(sb) < goldB)) problem = "social.trade.fail.gold";
        if (problem == null && (Funds.room(sa) + goldA < goldB || Funds.room(sb) + goldB < goldA)) problem = "social.trade.fail.wallet_full";
        List<ItemStack> toA = stacks(b, st.items(1));
        List<ItemStack> toB = stacks(a, st.items(0));
        if (problem == null && (!fits(a, st.items(0), toA) || !fits(b, st.items(1), toB))) problem = "social.trade.fail.space";
        if (problem != null) {
            // something changed under the confirmations: back to the offer step, nothing moved
            long now = ctx.now();
            st.unconfirm(0);
            st.unconfirm(1);
            t.touch(now);
            for (Player p : List.of(a, b)) {
                SocialContext.send(p, problem);
                SocialContext.deny(p);
            }
            prune(t, a, 0, now);
            prune(t, b, 1, now);
            refresh(t);
            return;
        }
        // all checks passed: move everything in this tick
        st.complete();
        for (Trade.Offer o : st.items(0)) a.getInventory().setItem(o.slot(), null);
        for (Trade.Offer o : st.items(1)) b.getInventory().setItem(o.slot(), null);
        Funds.take(sa, goldA);
        Funds.take(sb, goldB);
        long lostA = Funds.give(sa, goldB);
        long lostB = Funds.give(sb, goldA);
        ItemService items = ctx.items();
        if (items != null) {
            items.give(a, toA.toArray(ItemStack[]::new));
            items.give(b, toB.toArray(ItemStack[]::new));
            items.inventoryChanged(a);
            items.inventoryChanged(b);
        } else {
            a.getInventory().addItem(toA.toArray(ItemStack[]::new));
            b.getInventory().addItem(toB.toArray(ItemStack[]::new));
        }
        sa.character().data().markDirty();
        sb.character().data().markDirty();
        ctx.plugin().profiles().saveNow(sa);
        ctx.plugin().profiles().saveNow(sb);
        if (lostA + lostB > 0) ctx.plugin().getLogger().severe("[trade] wallet cap clipped " + lostA + "/" + lostB + " gold in trade " + t.id());
        ctx.plugin().getLogger().info("[trade] #" + t.id() + " " + a.getName() + " -> " + b.getName() + ": " + audit(toB, goldA)
                + " | " + b.getName() + " -> " + a.getName() + ": " + audit(toA, goldB));
        end(t);
        for (Player p : List.of(a, b)) {
            boolean isA = p == a;
            SocialContext.send(p, "social.trade.complete", Text.ph("player", isA ? b.getName() : a.getName()),
                    Text.ph("items", (isA ? toA : toB).size()), Text.ph("coins", Formats.integer(isA ? goldB : goldA)));
            SocialContext.success(p);
        }
    }

    /** Offered stacks must still be in their slots exactly as offered and tradeable. */
    private String checkOffers(Player p, List<Trade.Offer> offers) {
        PlayerInventory inv = p.getInventory();
        ItemService items = ctx.items();
        for (Trade.Offer o : offers) {
            ItemStack cur = inv.getItem(o.slot());
            if (cur == null || cur.isEmpty() || !cur.isSimilar(o.snapshot()) || cur.getAmount() != o.snapshot().getAmount()) return "social.trade.fail.changed";
            if (items != null && !Objects.equals(o.uid(), items.uid(cur).orElse(null))) return "social.trade.fail.changed";
            if (items != null && !items.isTradeable(cur)) return "social.trade.fail.untradeable";
        }
        return null;
    }

    private static List<ItemStack> stacks(Player p, List<Trade.Offer> offers) {
        List<ItemStack> out = new ArrayList<>();
        for (Trade.Offer o : offers) {
            ItemStack it = p.getInventory().getItem(o.slot());
            if (it != null && !it.isEmpty()) out.add(it.clone());
        }
        return out;
    }

    /** Whether {@code incoming} fits into the player's storage once their own offered slots are emptied. */
    static boolean fits(Player p, List<Trade.Offer> leaving, List<ItemStack> incoming) {
        ItemStack[] sim = p.getInventory().getStorageContents().clone();
        for (int i = 0; i < sim.length; i++) if (sim[i] != null) sim[i] = sim[i].clone();
        for (Trade.Offer o : leaving) if (o.slot() < sim.length) sim[o.slot()] = null;
        return gg.resona.social.trade.Space.fits(sim, incoming);
    }

    /** Drops offers whose slot no longer holds the offered stack (after a failed check). */
    private void prune(Trade t, Player p, int side, long now) {
        List<Trade.Offer> l = t.state().items(side);
        for (int i = l.size() - 1; i >= 0; i--) {
            Trade.Offer o = l.get(i);
            ItemStack cur = p.getInventory().getItem(o.slot());
            if (cur == null || !cur.isSimilar(o.snapshot()) || cur.getAmount() != o.snapshot().getAmount()) t.state().removeItem(side, i, now);
        }
    }

    private String audit(List<ItemStack> stacks, long gold) {
        StringBuilder sb = new StringBuilder();
        ItemService items = ctx.items();
        for (ItemStack s : stacks) {
            if (!sb.isEmpty()) sb.append(", ");
            String id = items == null ? null : items.defId(s).orElse(null);
            sb.append(id != null ? id : s.getType().getKey().getKey()).append(" x").append(s.getAmount());
            String uid = items == null ? null : items.uid(s).orElse(null);
            if (uid != null) sb.append(" [").append(uid).append(']');
        }
        if (gold > 0) sb.append(sb.isEmpty() ? "" : ", ").append(gold).append(" gold");
        return sb.isEmpty() ? "nothing" : sb.toString();
    }

    // ------------------------------------------------------------------ lifecycle

    public void quit(Player p) {
        requests.forget(p.getUniqueId());
        Trade t = trade(p);
        if (t != null) cancel(t, "social.trade.cancelled_left", p.getName());
    }

    /** Death, teleport, world change, character switch. */
    public void interrupt(Player p, String key) {
        Trade t = trade(p);
        if (t != null) cancel(t, key, p.getName());
    }

    public void shutdown() {
        for (Trade t : List.copyOf(new java.util.LinkedHashSet<>(byPlayer.values()))) cancel(t, "social.trade.cancelled_server", null);
    }

    private static void fail(Player p, String key, TagResolver... r) {
        SocialContext.send(p, key, r);
        SocialContext.deny(p);
    }
}
