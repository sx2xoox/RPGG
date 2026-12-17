package gg.resona.item.forge;

import gg.resona.ResonaPlugin;
import gg.resona.core.economy.Currency;
import gg.resona.core.economy.WalletService;
import gg.resona.core.event.Activity;
import gg.resona.core.event.RpgActivityEvent;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.item.ItemService;
import gg.resona.item.RpgItemView;
import gg.resona.item.model.AffixRoll;
import gg.resona.item.model.ItemCategory;
import gg.resona.item.model.ItemDef;
import gg.resona.profile.PlayerSession;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Level;

/**
 * Authoritative forge operations. Every operation has a {@code plan…} method (used by the menus to render costs,
 * previews and the reasons a button is disabled) and a {@code commit…} method that re-plans from the live
 * inventory and wallet, refuses on any blocker, then pays and edits within the same tick. Nothing is moved out
 * of the player's inventory before the commit, so closing the menu, quitting, a character switch or a crash
 * never loses or duplicates anything. Main thread only.
 */
public final class ForgeActions {

    private final ResonaPlugin plugin;
    private final ItemService items;
    private final WalletService wallet;
    private final ForgeService forge;

    ForgeActions(ResonaPlugin plugin, ItemService items, WalletService wallet, ForgeService forge) {
        this.plugin = plugin;
        this.items = items;
        this.wallet = wallet;
        this.forge = forge;
    }

    // ================================================================== common

    /** The resolved gear target of a plan, or nulls with a blocker when it is gone or unusable. */
    public record Target(Selection selection, ItemStack stack, RpgItemView view) {
        public boolean present() {
            return view != null;
        }
    }

    private PlayerSession session(Player p) {
        return plugin.sessions().active(p);
    }

    private static Component reason(String key, TagResolver... r) {
        return Messages.item("item.forge.reason." + key, r);
    }

    private Target target(Player p, PlayerSession s, Selection sel, List<Component> blockers) {
        if (s == null) {
            blockers.add(reason("no_character"));
            return new Target(sel, null, null);
        }
        if (sel == null) {
            blockers.add(reason("no_item"));
            return new Target(null, null, null);
        }
        ItemStack stack = sel.resolve(p.getInventory());
        Optional<RpgItemView> v = stack == null ? Optional.empty() : items.read(stack);
        if (v.isEmpty() || !v.get().isGear()) {
            blockers.add(reason("item_changed"));
            return new Target(sel, null, null);
        }
        Optional<UUID> bound = v.get().boundTo();
        if (bound.isPresent() && !bound.get().equals(s.account().uuid())) {
            blockers.add(reason("bound_other"));
        }
        return new Target(sel, stack, v.get());
    }

    private void costCheck(PlayerSession s, Currency c, long need, List<Component> blockers) {
        if (need > 0 && s != null && !wallet.has(s, c, need)) {
            blockers.add(reason("not_enough_currency", Text.ph("currency", Messages.get("currency." + c.id())),
                    Text.ph("amount", Formats.integer(need - wallet.balance(s, c)))));
        }
    }

    private void itemCheck(String defId, int need, int have, List<Component> blockers) {
        if (need <= have) return;
        String name = defId == null ? "?" : items.def(defId).map(ItemDef::name).orElse(defId);
        blockers.add(reason("not_enough_item", Text.ph("item", name), Text.ph("amount", need - have)));
    }

    public long balance(Player p, Currency c) {
        PlayerSession s = session(p);
        return s == null ? 0 : wallet.balance(s, c);
    }

    public int count(Player p, String defId) {
        return InventoryOps.count(p.getInventory(), items, defId);
    }

    /** Pays gold and shards (both already checked); all-or-nothing. */
    private boolean pay(PlayerSession s, long gold, long shards, String reason) {
        if (!wallet.has(s, Currency.GOLD, gold) || !wallet.has(s, Currency.SHARD, shards)) return false;
        if (!wallet.withdraw(s, Currency.GOLD, gold, reason)) return false;
        if (!wallet.withdraw(s, Currency.SHARD, shards, reason)) {
            wallet.deposit(s, Currency.GOLD, gold, reason + ":refund");
            return false;
        }
        return true;
    }

    /** A stack as {@link ItemService#give} would insert it (rendered for the holder), for space checks. */
    private ItemStack probe(Player p, String defId, int amount) {
        ItemStack s = items.create(defId, amount);
        items.render(s, p);
        return s;
    }

    private void refuse(Player p, List<Component> blockers) {
        Component why = blockers.isEmpty() ? reason("unknown") : blockers.getFirst();
        Messages.send(p, "item.forge.msg.refused", Text.ph("reason", why));
        ForgeFx.deny(p);
    }

    private Selection writeBack(Player p, Selection sel, ItemStack updated) {
        p.getInventory().setItem(sel.slot(), updated);
        items.inventoryChanged(p);
        return sel.after(updated);
    }

    private ForgeConfig cfg() {
        return forge.config();
    }

    private ForgeCatalog cat() {
        return forge.catalog();
    }

    // ================================================================== lock

    /** Toggles the player lock of the selected item. Returns the new selection, or null when refused. */
    public Selection toggleLock(Player p, Selection sel) {
        List<Component> blockers = new ArrayList<>();
        Target t = target(p, session(p), sel, blockers);
        if (!blockers.isEmpty()) {
            refuse(p, blockers);
            return null;
        }
        boolean lock = !t.view().isLocked();
        ItemStack updated = t.stack();
        if (!items.setLocked(updated, p, lock)) return null;
        Messages.send(p, lock ? "item.forge.msg.locked" : "item.forge.msg.unlocked", Text.ph("name", t.view().def().name()));
        ForgeFx.toggle(p);
        return writeBack(p, sel, updated);
    }

    // ================================================================== enhance

    public record EnhancePlan(Target target, EnhanceRules.Quote quote, long goldHave, long shardsHave,
                              int protectionHave, int blessingHave, List<Component> blockers) {
        public boolean ok() {
            return blockers.isEmpty();
        }
    }

    public EnhancePlan planEnhance(Player p, Selection sel, boolean bless, boolean protect) {
        List<Component> blockers = new ArrayList<>();
        PlayerSession s = session(p);
        Target t = target(p, s, sel, blockers);
        EnhanceRules.Quote q = null;
        int protHave = count(p, cat().protection()), blessHave = count(p, cat().blessing());
        if (t.present()) {
            RpgItemView v = t.view();
            if (v.baseDamageMax() <= 0 && v.baseArmor() <= 0) {
                blockers.add(reason("no_base_stats"));
            } else {
                q = EnhanceRules.quote(cfg().enhance(), v.itemLevel(), v.rarity(), v.enhance(), bless, protect);
                if (q == null) {
                    blockers.add(reason("max_enhance"));
                } else {
                    if (q.protectionApplies()) itemCheck(cat().protection(), 1, protHave, blockers);
                    if (q.blessingApplies()) itemCheck(cat().blessing(), 1, blessHave, blockers);
                    costCheck(s, Currency.GOLD, q.gold(), blockers);
                    costCheck(s, Currency.SHARD, q.shards(), blockers);
                }
            }
        }
        return new EnhancePlan(t, q, s == null ? 0 : wallet.balance(s, Currency.GOLD), s == null ? 0 : wallet.balance(s, Currency.SHARD),
                protHave, blessHave, List.copyOf(blockers));
    }

    public record EnhanceResult(EnhanceRules.Outcome outcome, Selection selection, String itemName) {
    }

    /** Pays, rolls and applies one enhancement attempt. Returns null (and tells the player why) when refused. */
    public EnhanceResult commitEnhance(Player p, Selection sel, boolean bless, boolean protect) {
        EnhancePlan plan = planEnhance(p, sel, bless, protect);
        if (!plan.ok()) {
            refuse(p, plan.blockers());
            return null;
        }
        PlayerSession s = session(p);
        EnhanceRules.Quote q = plan.quote();
        PlayerInventory inv = p.getInventory();
        EnhanceRules.Outcome out = EnhanceRules.resolve(q, ThreadLocalRandom.current().nextDouble());
        ItemStack updated = plan.target().stack(); // a copy: nothing is visible until writeBack
        if (!items.edit(updated, p, m -> m.enhance(out.level()))) {
            refuse(p, List.of(reason("item_changed")));
            return null;
        }
        boolean protTaken = q.protectionApplies() && InventoryOps.remove(inv, items, cat().protection(), 1);
        boolean blessTaken = q.blessingApplies() && InventoryOps.remove(inv, items, cat().blessing(), 1);
        if (q.protectionApplies() != protTaken || q.blessingApplies() != blessTaken
                || !pay(s, q.gold(), q.shards(), "forge:enhance")) {
            if (protTaken) items.give(p, items.create(cat().protection(), 1));
            if (blessTaken) items.give(p, items.create(cat().blessing(), 1));
            refuse(p, List.of(reason("unknown")));
            return null;
        }
        Selection after = writeBack(p, sel, updated);
        RpgItemView v = plan.target().view();
        if (out.level() >= 10 || out.result() == EnhanceRules.Result.FAIL_DROP) {
            plugin.getLogger().info("[forge] " + p.getName() + " enhance " + v.defId() + " uid " + v.uid().orElse("?")
                    + " +" + q.current() + " -> +" + out.level() + " (" + out.result() + ")");
        }
        RpgActivityEvent.fire(p, Activity.ENHANCE, v.defId(), out.level(),
                Map.of("success", Boolean.toString(out.success()), "result", out.result().name().toLowerCase(java.util.Locale.ROOT),
                        "from", Integer.toString(q.current())));
        return new EnhanceResult(out, after, v.def().name());
    }

    // ================================================================== sockets & gems

    public record SocketPlan(Target target, int cap, long gold, long shards, int drillHave, List<Component> blockers) {
        public boolean ok() {
            return blockers.isEmpty();
        }
    }

    public SocketPlan planSocket(Player p, Selection sel) {
        List<Component> blockers = new ArrayList<>();
        PlayerSession s = session(p);
        Target t = target(p, s, sel, blockers);
        int drills = count(p, cat().drill());
        if (!t.present()) return new SocketPlan(t, 0, 0, 0, drills, List.copyOf(blockers));
        RpgItemView v = t.view();
        ForgeConfig.Gems g = cfg().gems();
        int cap = GemRules.socketCap(g, v.def(), v.rarity(), v.sockets());
        long gold = GemRules.socketGold(g, v.itemLevel(), v.sockets());
        long shards = GemRules.socketShards(g, v.itemLevel(), v.sockets());
        if (!GemRules.canOpenSocket(g, v.def(), v.rarity(), v.sockets())) {
            blockers.add(reason(cap <= 0 ? "no_sockets_allowed" : "socket_cap", Text.ph("cap", cap)));
        } else {
            if (cat().drill() == null) blockers.add(reason("feature_unavailable"));
            else itemCheck(cat().drill(), 1, drills, blockers);
            costCheck(s, Currency.GOLD, gold, blockers);
            costCheck(s, Currency.SHARD, shards, blockers);
        }
        return new SocketPlan(t, cap, gold, shards, drills, List.copyOf(blockers));
    }

    public Selection commitSocket(Player p, Selection sel) {
        SocketPlan plan = planSocket(p, sel);
        if (!plan.ok()) {
            refuse(p, plan.blockers());
            return null;
        }
        PlayerSession s = session(p);
        ItemStack updated = plan.target().stack();
        int next = plan.target().view().sockets() + 1;
        if (!items.edit(updated, p, m -> m.sockets(next))) {
            refuse(p, List.of(reason("item_changed")));
            return null;
        }
        if (!InventoryOps.remove(p.getInventory(), items, cat().drill(), 1)) {
            refuse(p, plan.blockers().isEmpty() ? List.of(reason("unknown")) : plan.blockers());
            return null;
        }
        if (!pay(s, plan.gold(), plan.shards(), "forge:socket")) {
            items.give(p, items.create(cat().drill(), 1));
            refuse(p, List.of(reason("unknown")));
            return null;
        }
        Messages.send(p, "item.forge.msg.socket_opened", Text.ph("name", plan.target().view().def().name()), Text.ph("count", next));
        ForgeFx.done(p);
        return writeBack(p, sel, updated);
    }

    public record InsertPlan(Target target, String gemId, int gemHave, List<Component> blockers) {
        public boolean ok() {
            return blockers.isEmpty();
        }
    }

    public InsertPlan planInsert(Player p, Selection sel, String gemId) {
        List<Component> blockers = new ArrayList<>();
        PlayerSession s = session(p);
        Target t = target(p, s, sel, blockers);
        int have = count(p, gemId);
        ItemDef gem = gemId == null ? null : items.def(gemId).orElse(null);
        if (gem == null || gem.category() != ItemCategory.GEM || gem.socketStats().isEmpty()) {
            blockers.add(reason("not_a_gem"));
        } else {
            itemCheck(gemId, 1, have, blockers);
        }
        if (t.present() && t.view().gems().size() >= t.view().sockets()) {
            blockers.add(reason(t.view().sockets() == 0 ? "no_socket" : "no_free_socket"));
        }
        return new InsertPlan(t, gemId, have, List.copyOf(blockers));
    }

    public Selection commitInsert(Player p, Selection sel, String gemId) {
        InsertPlan plan = planInsert(p, sel, gemId);
        if (!plan.ok()) {
            refuse(p, plan.blockers());
            return null;
        }
        ItemStack updated = plan.target().stack();
        boolean[] ok = {false};
        items.edit(updated, p, m -> ok[0] = m.addGem(gemId));
        if (!ok[0]) {
            refuse(p, List.of(reason("no_free_socket")));
            return null;
        }
        if (!InventoryOps.remove(p.getInventory(), items, gemId, 1)) {
            refuse(p, List.of(reason("not_a_gem")));
            return null;
        }
        String gemName = items.def(gemId).map(ItemDef::name).orElse(gemId);
        Messages.send(p, "item.forge.msg.gem_inserted", Text.ph("gem", gemName), Text.ph("name", plan.target().view().def().name()));
        ForgeFx.done(p);
        return writeBack(p, sel, updated);
    }

    public record RemovePlan(Target target, int index, String gemId, long gold, List<Component> blockers) {
        public boolean ok() {
            return blockers.isEmpty();
        }
    }

    public RemovePlan planRemove(Player p, Selection sel, int index) {
        List<Component> blockers = new ArrayList<>();
        PlayerSession s = session(p);
        Target t = target(p, s, sel, blockers);
        if (!t.present()) return new RemovePlan(t, index, null, 0, List.copyOf(blockers));
        List<String> gems = t.view().gems();
        if (index < 0 || index >= gems.size()) {
            blockers.add(reason("no_gem_there"));
            return new RemovePlan(t, index, null, 0, List.copyOf(blockers));
        }
        String gemId = gems.get(index);
        int rank = Math.max(1, cat().rankOf(gemId));
        long gold = GemRules.removeGold(cfg().gems(), rank);
        costCheck(s, Currency.GOLD, gold, blockers);
        if (items.def(gemId).isPresent() && !InventoryOps.fits(p.getInventory(), List.of(probe(p, gemId, 1)))) {
            blockers.add(reason("inventory_full"));
        }
        return new RemovePlan(t, index, gemId, gold, List.copyOf(blockers));
    }

    public Selection commitRemove(Player p, Selection sel, int index, String expectedGem) {
        RemovePlan plan = planRemove(p, sel, index);
        if (!plan.ok() || !java.util.Objects.equals(plan.gemId(), expectedGem)) {
            refuse(p, plan.ok() ? List.of(reason("item_changed")) : plan.blockers());
            return null;
        }
        PlayerSession s = session(p);
        ItemStack updated = plan.target().stack();
        boolean[] removed = {false};
        if (!items.edit(updated, p, m -> removed[0] = m.removeGem(index).isPresent()) || !removed[0]) {
            refuse(p, List.of(reason("item_changed")));
            return null;
        }
        if (!pay(s, plan.gold(), 0, "forge:unsocket")) {
            refuse(p, List.of(reason("unknown")));
            return null;
        }
        Selection after = writeBack(p, sel, updated);
        if (items.def(plan.gemId()).isPresent()) items.give(p, items.create(plan.gemId(), 1));
        String gemName = items.def(plan.gemId()).map(ItemDef::name).orElse(plan.gemId());
        Messages.send(p, "item.forge.msg.gem_removed", Text.ph("gem", gemName), Text.ph("name", plan.target().view().def().name()));
        ForgeFx.done(p);
        return after;
    }

    public record CombinePlan(String gemId, GemFamily family, int rank, GemRules.CombineQuote quote, int have,
                              long goldHave, int affordable, List<Component> blockers) {
        public boolean ok() {
            return blockers.isEmpty();
        }
    }

    public CombinePlan planCombine(Player p, String gemId) {
        List<Component> blockers = new ArrayList<>();
        PlayerSession s = session(p);
        if (s == null) blockers.add(reason("no_character"));
        GemFamily fam = cat().familyOf(gemId);
        int rank = cat().rankOf(gemId);
        int have = count(p, gemId);
        long gold = s == null ? 0 : wallet.balance(s, Currency.GOLD);
        GemRules.CombineQuote q = fam == null ? null : GemRules.combine(cfg().gems(), rank, fam.maxRank());
        if (fam == null) {
            blockers.add(reason("not_combinable"));
        } else if (q == null) {
            blockers.add(reason("gem_max_rank"));
        } else {
            itemCheck(gemId, GemRules.COMBINE_INPUT, have, blockers);
            costCheck(s, Currency.GOLD, q.gold(), blockers);
            String out = fam.item(q.toRank());
            if (out == null || items.def(out).isEmpty()) {
                blockers.add(reason("feature_unavailable")); // never consume gems for a result that cannot be made
            } else if (!InventoryOps.fits(p.getInventory(), List.of(probe(p, out, 1)))) {
                blockers.add(reason("inventory_full"));
            }
        }
        int affordable = q == null ? 0 : Math.min(have / GemRules.COMBINE_INPUT, GemRules.affordableAttempts(q, have, gold, GemRules.MAX_BATCH));
        return new CombinePlan(gemId, fam, rank, q, have, gold, affordable, List.copyOf(blockers));
    }

    /** Combines up to {@code maxAttempts} times. Returns the batch result, or null when refused. */
    public GemRules.BatchResult commitCombine(Player p, String gemId, int maxAttempts) {
        CombinePlan plan = planCombine(p, gemId);
        if (!plan.ok()) {
            refuse(p, plan.blockers());
            return null;
        }
        PlayerSession s = session(p);
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        GemRules.BatchResult r = GemRules.combineBatch(cfg().gems(), plan.quote(), plan.have(), plan.goldHave(),
                Math.clamp(maxAttempts, 1, GemRules.MAX_BATCH), rng::nextDouble);
        if (r.attempts() == 0) {
            refuse(p, List.of(reason("unknown")));
            return null;
        }
        if (!pay(s, r.goldSpent(), 0, "forge:gem_combine")) {
            refuse(p, List.of(reason("unknown")));
            return null;
        }
        InventoryOps.remove(p.getInventory(), items, gemId, r.gemsConsumed());
        String out = plan.family().item(plan.quote().toRank());
        if (r.successes() > 0 && out != null && items.def(out).isPresent()) {
            ItemStack made = items.create(out, r.successes());
            items.give(p, made);
            RpgActivityEvent.fire(p, Activity.GEM_COMBINE, out, plan.quote().toRank(), Map.of("count", Integer.toString(r.successes())));
            RpgActivityEvent.fire(p, Activity.COLLECT, out, r.successes(), Map.of("source", "gem_combine"));
        }
        String outName = out == null ? "?" : items.def(out).map(ItemDef::name).orElse(out);
        if (r.failures() == 0) {
            Messages.send(p, "item.forge.msg.combine_success", Text.ph("gem", outName), Text.ph("count", r.successes()));
        } else {
            Messages.send(p, "item.forge.msg.combine_mixed", Text.ph("gem", outName), Text.ph("count", r.successes()),
                    Text.ph("failures", r.failures()), Text.ph("lost", r.failures() * Math.min(cfg().gems().failLose(), GemRules.COMBINE_INPUT)));
        }
        ForgeFx.gemCombine(p, r.successes() > 0);
        items.inventoryChanged(p);
        return r;
    }

    // ================================================================== reforge

    public record ReforgePlan(Target target, int index, String stoneId, int stonesNeed, int stoneHave, long gold,
                              List<Component> blockers) {
        public boolean ok() {
            return blockers.isEmpty();
        }
    }

    public ReforgePlan planReforge(Player p, Selection sel, int index) {
        List<Component> blockers = new ArrayList<>();
        PlayerSession s = session(p);
        Target t = target(p, s, sel, blockers);
        if (!t.present()) return new ReforgePlan(t, index, null, 0, 0, 0, List.copyOf(blockers));
        RpgItemView v = t.view();
        String stone = cat().reforgeStoneFor(v.itemLevel());
        int need = cfg().reforge().stones();
        int have = count(p, stone);
        long gold = ReforgeRules.gold(cfg().reforge(), v.itemLevel(), v.rarity(), v.reforges());
        if (v.affixes().isEmpty()) {
            blockers.add(reason("no_affixes"));
        } else if (index < 0) {
            blockers.add(reason("choose_affix"));
        } else if (v.reforgeIndex() >= 0 && v.reforgeIndex() != index) {
            blockers.add(reason("reforge_slot_fixed"));
        } else if (index >= v.affixes().size()) {
            blockers.add(reason("choose_affix"));
        } else {
            if (stone == null) blockers.add(reason("feature_unavailable"));
            else itemCheck(stone, need, have, blockers);
            costCheck(s, Currency.GOLD, gold, blockers);
        }
        return new ReforgePlan(t, index, stone, need, have, gold, List.copyOf(blockers));
    }

    /** A paid reforge roll waiting for the player's choice (keep the old affix or take the candidate). */
    public record ReforgeRoll(Selection selection, int index, AffixRoll previous, AffixRoll candidate) {
    }

    public ReforgeRoll commitReforgeRoll(Player p, Selection sel, int index) {
        ReforgePlan plan = planReforge(p, sel, index);
        if (!plan.ok()) {
            refuse(p, plan.blockers());
            return null;
        }
        ItemStack stack = plan.target().stack();
        AffixRoll previous = plan.target().view().affixes().get(index);
        Optional<AffixRoll> candidate = items.reforgeCandidate(stack, index, ThreadLocalRandom.current());
        if (candidate.isEmpty()) {
            refuse(p, List.of(reason("no_alternative")));
            return null;
        }
        PlayerSession s = session(p);
        boolean[] marked = {false};
        if (!items.edit(stack, p, m -> marked[0] = m.markReforged(index)) || !marked[0]) {
            refuse(p, List.of(reason("item_changed"))); // the copy is discarded: nothing was paid
            return null;
        }
        if (!InventoryOps.remove(p.getInventory(), items, plan.stoneId(), plan.stonesNeed())) {
            refuse(p, plan.blockers().isEmpty() ? List.of(reason("unknown")) : plan.blockers());
            return null;
        }
        if (!pay(s, plan.gold(), 0, "forge:reforge")) {
            items.give(p, items.create(plan.stoneId(), plan.stonesNeed()));
            refuse(p, List.of(reason("unknown")));
            return null;
        }
        Selection after = writeBack(p, sel, stack);
        ForgeFx.done(p);
        return after == null ? null : new ReforgeRoll(after, index, previous, candidate.get());
    }

    /** Applies the candidate of a pending roll. Returns the new selection, or null when refused. */
    public Selection commitReforgeAccept(Player p, ReforgeRoll roll) {
        List<Component> blockers = new ArrayList<>();
        Target t = target(p, session(p), roll.selection(), blockers);
        if (!blockers.isEmpty()) {
            refuse(p, blockers);
            return null;
        }
        List<AffixRoll> current = t.view().affixes();
        if (roll.index() < 0 || roll.index() >= current.size() || !current.get(roll.index()).equals(roll.previous())
                || t.view().reforgeIndex() != roll.index()) {
            refuse(p, List.of(reason("item_changed")));
            return null;
        }
        ItemStack stack = t.stack();
        boolean[] ok = {false};
        items.edit(stack, p, m -> ok[0] = m.replaceAffix(roll.index(), roll.candidate()));
        if (!ok[0]) {
            refuse(p, List.of(reason("item_changed")));
            return null;
        }
        Selection after = writeBack(p, roll.selection(), stack);
        Messages.send(p, "item.forge.msg.reforge_applied", Text.ph("name", t.view().def().name()));
        ForgeFx.done(p);
        return after;
    }

    // ================================================================== salvage

    /** Why a stack cannot be added to the salvage batch, or null when it can. */
    public Component salvageRefusal(Player p, int slot, ItemStack stack) {
        PlayerSession s = session(p);
        if (s == null) return reason("no_character");
        Optional<RpgItemView> v = items.read(stack);
        if (v.isEmpty() || !v.get().isGear()) return reason("salvage_not_gear");
        if (v.get().isLocked()) return reason("salvage_locked");
        if (slot == p.getInventory().getHeldItemSlot()) return reason("salvage_held");
        Optional<UUID> bound = v.get().boundTo();
        if (bound.isPresent() && !bound.get().equals(s.account().uuid())) return reason("bound_other");
        if (cat().salvageRule(v.get().rarity()) == null) return reason("feature_unavailable");
        return null;
    }

    public record SalvageEntry(Selection selection, ItemStack stack, RpgItemView view) {
    }

    /**
     * @param needsConfirm the batch holds Epic+ (configurable), bound, enhanced (+7) or socketed items: a second click
     *                     is required, and {@code warnings} lists why
     */
    public record SalvagePlan(List<SalvageEntry> entries, SalvageCalculator.Preview preview, boolean needsConfirm,
                              List<Component> warnings, List<Component> blockers) {
        public boolean ok() {
            return blockers.isEmpty();
        }
    }

    public SalvagePlan planSalvage(Player p, List<Selection> batch) {
        List<Component> blockers = new ArrayList<>();
        List<SalvageEntry> entries = new ArrayList<>();
        PlayerSession s = session(p);
        if (s == null) blockers.add(reason("no_character"));
        else if (batch.isEmpty()) blockers.add(reason("salvage_empty"));
        int precious = 0, bound = 0, enhanced = 0, socketed = 0;
        java.util.Set<Integer> seen = new java.util.HashSet<>();
        for (Selection sel : batch) {
            // The same slot twice would pay out twice for one destroyed item: refuse the whole batch.
            ItemStack stack = seen.add(sel.slot()) ? sel.resolve(p.getInventory()) : null;
            Component refusal = stack == null ? reason("item_changed") : salvageRefusal(p, sel.slot(), stack);
            if (refusal != null) {
                if (!blockers.contains(refusal)) blockers.add(refusal);
                continue;
            }
            RpgItemView v = items.read(stack).orElseThrow();
            entries.add(new SalvageEntry(sel, stack, v));
            if (v.rarity().atLeast(cfg().salvage().confirmFrom())) precious++;
            if (v.isBound()) bound++;
            if (v.enhance() >= 7) enhanced++;
            if (!v.gems().isEmpty()) socketed++;
        }
        List<Component> warnings = new ArrayList<>();
        if (precious > 0) warnings.add(reason("warn_precious", Text.ph("count", precious),
                Text.ph("rarity", Messages.get(cfg().salvage().confirmFrom().langKey()))));
        if (bound > 0) warnings.add(reason("warn_bound", Text.ph("count", bound)));
        if (enhanced > 0) warnings.add(reason("warn_enhanced", Text.ph("count", enhanced)));
        if (socketed > 0) warnings.add(reason("warn_socketed", Text.ph("count", socketed)));
        boolean confirm = !warnings.isEmpty();
        SalvageCalculator.Preview preview = SalvageCalculator.preview(inputs(entries), cat()::salvageRule, cfg());
        return new SalvagePlan(List.copyOf(entries), preview, confirm, List.copyOf(warnings), List.copyOf(blockers));
    }

    private static List<SalvageCalculator.Input> inputs(List<SalvageEntry> entries) {
        List<SalvageCalculator.Input> out = new ArrayList<>();
        for (SalvageEntry e : entries) {
            RpgItemView v = e.view();
            out.add(new SalvageCalculator.Input(v.defId(), v.rarity(), v.itemLevel(), v.enhance(), v.gems()));
        }
        return out;
    }

    /** Destroys the batch and pays out. Returns the rolled result, or null when refused (nothing changes then). */
    public SalvageCalculator.Result commitSalvage(Player p, List<Selection> batch) {
        SalvagePlan plan = planSalvage(p, batch);
        if (!plan.ok() || plan.entries().size() != batch.size()) {
            refuse(p, plan.blockers().isEmpty() ? List.of(reason("item_changed")) : plan.blockers());
            return null;
        }
        PlayerSession s = session(p);
        PlayerInventory inv = p.getInventory();
        for (SalvageEntry e : plan.entries()) inv.setItem(e.selection().slot(), null);
        SalvageCalculator.Result result = SalvageCalculator.roll(inputs(plan.entries()), cat()::salvageRule, cfg(),
                ThreadLocalRandom.current());
        if (result.shards() > 0) wallet.deposit(s, Currency.SHARD, result.shards(), "forge:salvage");
        List<ItemStack> out = new ArrayList<>();
        for (Map.Entry<String, Integer> e : result.items().entrySet()) {
            ItemDef d = items.def(e.getKey()).orElse(null);
            if (d == null) continue;
            int left = e.getValue();
            while (left > 0) {
                int n = Math.min(left, d.stackSize());
                out.add(items.create(d.id(), n));
                left -= n;
            }
        }
        if (!out.isEmpty()) items.give(p, out.toArray(ItemStack[]::new));
        for (SalvageEntry e : plan.entries()) {
            RpgItemView v = e.view();
            if (v.rarity().atLeast(gg.resona.item.model.Rarity.LEGENDARY)) {
                plugin.getLogger().info("[forge] " + p.getName() + " salvaged " + v.defId() + " uid " + v.uid().orElse("?")
                        + " (" + v.rarity().id() + ", +" + v.enhance() + ")");
            }
            RpgActivityEvent.fire(p, Activity.SALVAGE, v.defId(), 1, Map.of("rarity", v.rarity().id(),
                    "item_level", Integer.toString(v.itemLevel())));
        }
        for (Map.Entry<String, Integer> e : result.items().entrySet()) {
            int gained = e.getValue() - plan.preview().gems().getOrDefault(e.getKey(), 0); // returned gems are not new loot
            if (gained > 0) RpgActivityEvent.fire(p, Activity.COLLECT, e.getKey(), gained, Map.of("source", "salvage"));
        }
        items.inventoryChanged(p);
        Messages.send(p, "item.forge.msg.salvaged", Text.ph("count", plan.entries().size()),
                Text.ph("shards", Formats.integer(result.shards())));
        ForgeFx.salvage(p);
        return result;
    }

    void logFailure(String what, Exception e) {
        plugin.getLogger().log(Level.SEVERE, "Forge " + what + " failed", e);
    }
}
