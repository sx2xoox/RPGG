package gg.resona.quest.runtime;

import gg.resona.ResonaPlugin;
import gg.resona.clazz.ClassService;
import gg.resona.clazz.model.ClassDef;
import gg.resona.core.balance.Balance;
import gg.resona.core.content.ContentRegistry;
import gg.resona.core.economy.Currency;
import gg.resona.core.economy.WalletService;
import gg.resona.core.event.Activity;
import gg.resona.core.event.RpgActivityEvent;
import gg.resona.item.ItemService;
import gg.resona.item.model.ItemDef;
import gg.resona.npc.DialogueService;
import gg.resona.npc.hook.QuestState;
import gg.resona.profile.DataKey;
import gg.resona.profile.LevelService;
import gg.resona.profile.PlayerSession;
import gg.resona.quest.QuestConfig;
import gg.resona.quest.api.PartyHook;
import gg.resona.quest.api.ReputationHook;
import gg.resona.quest.api.TitleHook;
import gg.resona.quest.data.ActiveQuest;
import gg.resona.quest.data.BountyBoard;
import gg.resona.quest.data.CompletedQuest;
import gg.resona.quest.data.QuestData;
import gg.resona.quest.logic.Branches;
import gg.resona.quest.logic.ObjectiveMatcher;
import gg.resona.quest.logic.Progression;
import gg.resona.quest.logic.QuestRules;
import gg.resona.quest.logic.RewardPlan;
import gg.resona.quest.model.Objective;
import gg.resona.quest.model.ObjectiveType;
import gg.resona.quest.model.QuestDef;
import gg.resona.quest.model.QuestType;
import gg.resona.quest.model.RewardItem;
import gg.resona.quest.model.Rewards;
import gg.resona.quest.model.Stage;
import gg.resona.zone.ZoneService;
import gg.resona.zone.model.PoiDef;
import gg.resona.zone.model.ZoneDef;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.SplittableRandom;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Level;

/**
 * Quest state and every change to it: accepting, progress from activities, stages, turn-ins, abandoning, time
 * limits, bounty boards. Main thread only. Presentation (tracker, compass, markers, messages) listens through
 * {@link Listener}.
 */
public final class QuestEngine {

    public static final DataKey<QuestData> DATA = DataKey.character("quest.progress", QuestData.class, QuestData::new);
    /** Guard against content that would advance stages forever in one call. */
    private static final int MAX_SETTLE = 16;

    public enum AcceptResult {
        OK, UNKNOWN, NO_CHARACTER, ACTIVE, DONE, COOLDOWN, LEVEL, MAX_LEVEL, CLASS, PREREQUISITE, FLAG, NO_FLAG, FULL,
        NOT_OFFERED, BOUNTY_DONE;

        public boolean ok() {
            return this == OK;
        }

        static AcceptResult of(QuestRules.Block b) {
            return valueOf(b.name());
        }
    }

    public enum TurnInResult {
        OK, UNKNOWN, NO_CHARACTER, NOT_ACTIVE, NOT_READY, WRONG_NPC, NEEDS_CHOICE, BAD_CHOICE, MISSING_ITEMS;

        public boolean ok() {
            return this == OK;
        }
    }

    /** Presentation callbacks. */
    public interface Listener {
        void accepted(PlayerSession s, QuestDef d);

        void progressed(PlayerSession s, QuestDef d, Objective o, int value);

        void stageChanged(PlayerSession s, QuestDef d, Stage stage);

        void ready(PlayerSession s, QuestDef d);

        void completed(PlayerSession s, QuestDef d, RewardPlan.Payout payout, List<ItemStack> items);

        void failed(PlayerSession s, QuestDef d, boolean expired);

        /** Anything about the character's quests changed (markers, tracker, journal). */
        void changed(PlayerSession s);

        /** A scene stance paid its own items (a TALK scene choice; hand-in stances ride along with {@link #completed}). */
        default void stanceRewarded(PlayerSession s, QuestDef d, gg.resona.quest.model.SceneChoice c, List<ItemStack> items) {
        }
    }

    private final ResonaPlugin plugin;
    private final Deps deps;
    private final ContentRegistry<QuestDef> quests;
    private final ContentRegistry<QuestDef> bounties;
    private final Boards boards;
    private QuestConfig config;
    private Listener listener;
    private PartyHook party;
    private ReputationHook reputation;
    private TitleHook titles;

    public QuestEngine(ResonaPlugin plugin, Deps deps, ContentRegistry<QuestDef> quests, ContentRegistry<QuestDef> bounties,
                       QuestConfig config) {
        this.plugin = plugin;
        this.deps = deps;
        this.quests = quests;
        this.bounties = bounties;
        this.config = config;
        this.boards = new Boards(this);
    }

    public void listener(Listener l) {
        this.listener = l;
    }

    public void config(QuestConfig c) {
        this.config = c;
    }

    public QuestConfig config() {
        return config;
    }

    public Deps deps() {
        return deps;
    }

    public Boards boards() {
        return boards;
    }

    ResonaPlugin plugin() {
        return plugin;
    }

    // ------------------------------------------------------------------ hooks

    public void party(@Nullable PartyHook h) {
        this.party = h;
    }

    public @Nullable PartyHook party() {
        return party;
    }

    public void reputation(@Nullable ReputationHook h) {
        this.reputation = h;
        if (h != null) for (PlayerSession s : plugin.sessions().all()) flushPending(s);
    }

    public @Nullable ReputationHook reputation() {
        return reputation;
    }

    public void titles(@Nullable TitleHook h) {
        this.titles = h;
        if (h != null) for (PlayerSession s : plugin.sessions().all()) flushPending(s);
    }

    public @Nullable TitleHook titles() {
        return titles;
    }

    // ------------------------------------------------------------------ definitions

    public Optional<QuestDef> def(String id) {
        if (id == null) return Optional.empty();
        Optional<QuestDef> q = quests.find(id);
        return q.isPresent() ? q : bounties.find(id);
    }

    public Collection<QuestDef> quests() {
        return quests.all();
    }

    public Collection<QuestDef> bounties() {
        return bounties.all();
    }

    /** Quests and bounties together. */
    public Map<String, QuestDef> all() {
        Map<String, QuestDef> m = new LinkedHashMap<>(quests.asMap());
        bounties.asMap().forEach(m::putIfAbsent);
        return m;
    }

    // ------------------------------------------------------------------ data access

    /** Read without marking dirty. */
    public QuestData peek(PlayerSession s) {
        return s.character().peek(DATA);
    }

    /** Read for a change (marks the character dirty). */
    QuestData edit(PlayerSession s) {
        return s.character().get(DATA);
    }

    public @Nullable PlayerSession session(Player p) {
        PlayerSession s = plugin.sessions().active(p);
        return s != null && s.hasCharacter() ? s : null;
    }

    public int flag(PlayerSession s, String key) {
        DialogueService d = deps.dialogues();
        if (d != null) return d.flag(s, key);
        return peek(s).flags.getOrDefault(key, 0);
    }

    public void setFlag(PlayerSession s, String key, int value) {
        DialogueService d = deps.dialogues();
        if (d != null) {
            d.setFlag(s, key, value);
            return;
        }
        if (value == 0) edit(s).flags.remove(key);
        else edit(s).flags.put(key, Math.clamp(value, 0, 1_000_000));
    }

    public QuestRules.View view(PlayerSession s) {
        QuestData data = peek(s);
        return new QuestRules.View() {
            @Override
            public int level() {
                return s.level();
            }

            @Override
            public String classId() {
                return s.classId();
            }

            @Override
            public boolean active(String questId) {
                return data.active.containsKey(questId);
            }

            @Override
            public int completions(String questId) {
                CompletedQuest c = data.completed.get(questId);
                return c == null ? 0 : c.count;
            }

            @Override
            public long lastCompletion(String questId) {
                CompletedQuest c = data.completed.get(questId);
                return c == null ? 0 : c.last;
            }

            @Override
            public int flag(String key) {
                return QuestEngine.this.flag(s, key);
            }

            @Override
            public int activeCount() {
                return data.active.size();
            }
        };
    }

    public @Nullable ActiveQuest active(PlayerSession s, String id) {
        return peek(s).active.get(id);
    }

    public boolean ready(PlayerSession s, String id) {
        ActiveQuest a = active(s, id);
        QuestDef d = def(id).orElse(null);
        return a != null && d != null && Progression.ready(d, a);
    }

    public QuestState state(PlayerSession s, QuestDef d) {
        long now = System.currentTimeMillis();
        if (d.type().bounty()) return boards.state(s, d, now);
        ActiveQuest a = active(s, d.id());
        return QuestRules.state(d, view(s), config.schedule(), now, a != null && Progression.ready(d, a));
    }

    public List<QuestRules.Block> blocks(PlayerSession s, QuestDef d) {
        return QuestRules.blocks(d, view(s), config.schedule(), System.currentTimeMillis(), config.maxActive());
    }

    // ------------------------------------------------------------------ accept

    public AcceptResult accept(PlayerSession s, QuestDef d, boolean force) {
        if (s == null || !s.hasCharacter()) return AcceptResult.NO_CHARACTER;
        QuestData data = peek(s);
        if (data.active.containsKey(d.id())) return AcceptResult.ACTIVE;
        if (data.active.size() >= config.maxActive()) return AcceptResult.FULL;
        long now = System.currentTimeMillis();
        long period = 0;
        if (d.type().bounty()) {
            boards.refresh(s, now);
            BountyBoard b = boards.board(peek(s), d.type());
            if (!force) {
                if (b.done.contains(d.id())) return AcceptResult.BOUNTY_DONE;
                if (!b.offers.contains(d.id())) return AcceptResult.NOT_OFFERED;
            }
            period = boards.period(d.type(), now);
        } else if (!force) {
            List<QuestRules.Block> blocks = blocks(s, d);
            if (!blocks.isEmpty()) return AcceptResult.of(blocks.getFirst());
        }
        data = edit(s);
        ActiveQuest a = new ActiveQuest(d.id(), d.stage(0).objectives().size(), now, s.level());
        a.period = period;
        if (d.timeLimit() > 0) a.deadline = now + d.timeLimit() * 1000L;
        data.active.put(d.id(), a);
        if (d.type().bounty()) boards.board(data, d.type()).taken.add(d.id());
        if (data.tracked.size() < config.maxTracked() && !data.tracked.contains(d.id())) data.tracked.addFirst(d.id());
        if (listener != null) listener.accepted(s, d);
        stageEntered(s, d, a);
        settle(s, d, a, false);
        changed(s);
        return AcceptResult.OK;
    }

    /** Accepts every auto-accept quest whose requirements are now met (story follow-ups, tutorial hand-offs). */
    public void autoAccept(PlayerSession s) {
        if (s == null || !s.hasCharacter()) return;
        for (QuestDef d : quests.all()) {
            if (!d.autoAccept() || peek(s).active.containsKey(d.id())) continue;
            if (peek(s).active.size() >= config.maxActive()) return;
            if (blocks(s, d).isEmpty()) accept(s, d, false);
        }
    }

    // ------------------------------------------------------------------ progress

    /**
     * Applies one activity to every accepted quest of the player.
     *
     * @param shared kill credit shared by a party member (only shared kill objectives take it)
     */
    public void activity(Player p, Activity act, String key, long amount, Map<String, String> ctx, boolean shared) {
        PlayerSession s = session(p);
        if (s == null) return;
        QuestData data = peek(s);
        if (data.active.isEmpty()) return;
        ctx = canonicalZone(ctx);
        boolean any = false;
        boolean recount = false;
        for (ActiveQuest a : List.copyOf(data.active.values())) {
            QuestDef d = def(a.quest).orElse(null);
            if (d == null || !data.active.containsKey(a.quest)) continue;
            Stage st = Progression.stage(d, a);
            boolean readyBefore = Progression.ready(d, a);
            boolean changed = false;
            for (int i = 0; i < st.objectives().size(); i++) {
                Objective o = st.objectives().get(i);
                if (o.inventoryCount()) {
                    if (act == Activity.COLLECT && (o.keys().isEmpty() || o.keys().contains(key))) recount = true;
                    continue;
                }
                if (shared && (o.type() != ObjectiveType.KILL || !o.shared())) continue;
                int inc = ObjectiveMatcher.increment(o, d.id(), act, key, amount, ctx);
                if (inc <= 0) continue;
                if (o.chance() < 1) inc = rolls(inc, o.chance());
                if (inc <= 0) continue;
                int added = Progression.add(st, a, i, inc);
                if (added <= 0) continue;
                edit(s);
                changed = true;
                if (listener != null) listener.progressed(s, d, o, a.get(i));
            }
            if (changed) {
                any = true;
                settle(s, d, a, readyBefore);
            }
        }
        if (recount) recount(s);
        if (any) changed(s);
    }

    /** Kill events carry the spawn group's zone, which may be an alias ("fields"); quests name canonical zone ids. */
    private Map<String, String> canonicalZone(Map<String, String> ctx) {
        String z = ctx.get("zone");
        ZoneService zones = deps.zones();
        if (z == null || zones == null) return ctx;
        String c = zones.canonical(z);
        if (c == null || c.equals(z)) return ctx;
        Map<String, String> copy = new java.util.HashMap<>(ctx);
        copy.put("zone", c);
        return copy;
    }

    private static int rolls(int n, double chance) {
        int hits = 0;
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (int i = 0; i < n; i++) if (r.nextDouble() < chance) hits++;
        return hits;
    }

    /**
     * Re-reads what activities cannot report: items held for inventory-counted objectives, the zone / point of
     * interest the player stands in for reach objectives (accepting inside the zone), the level for level
     * objectives. Cheap when nothing is accepted.
     */
    public void recount(PlayerSession s) {
        if (s == null || !s.hasCharacter()) return;
        QuestData data = peek(s);
        if (data.active.isEmpty()) return;
        Player p = s.player();
        boolean any = false;
        Map<String, Integer> held = null;
        Location loc = p.getLocation();
        for (ActiveQuest a : List.copyOf(data.active.values())) {
            QuestDef d = def(a.quest).orElse(null);
            if (d == null || !data.active.containsKey(a.quest)) continue;
            Stage st = Progression.stage(d, a);
            if (skipped(s, st)) continue;
            boolean readyBefore = Progression.ready(d, a);
            boolean changed = false;
            for (int i = 0; i < st.objectives().size(); i++) {
                Objective o = st.objectives().get(i);
                if (o.inventoryCount()) {
                    if (held == null) held = held(p);
                    int n = 0;
                    for (String k : o.keys()) n += held.getOrDefault(k, 0);
                    int before = a.get(i);
                    if (Progression.setHeld(st, a, i, n)) {
                        edit(s);
                        changed = true;
                        if (a.get(i) > before && listener != null) listener.progressed(s, d, o, a.get(i));
                    }
                } else if (o.type() == ObjectiveType.REACH && Progression.open(st, a, i) && standsIn(o, loc)) {
                    if (Progression.add(st, a, i, o.count()) > 0) {
                        edit(s);
                        changed = true;
                        if (listener != null) listener.progressed(s, d, o, a.get(i));
                    }
                } else if (ObjectiveMatcher.metByLevel(o, s.level()) && Progression.open(st, a, i)) {
                    if (Progression.add(st, a, i, o.count()) > 0) {
                        edit(s);
                        changed = true;
                        if (listener != null) listener.progressed(s, d, o, a.get(i));
                    }
                }
            }
            if (changed) {
                any = true;
                settle(s, d, a, readyBefore);
            } else if (readyBefore && !Progression.ready(d, a)) {
                any = true;
            }
        }
        if (any) changed(s);
    }

    /** Whether the player has a pending recount-style objective (scan task filter). */
    public boolean needsScan(PlayerSession s) {
        QuestData data = peek(s);
        for (ActiveQuest a : data.active.values()) {
            QuestDef d = def(a.quest).orElse(null);
            if (d == null) continue;
            Stage st = Progression.stage(d, a);
            for (int i = 0; i < st.objectives().size(); i++) {
                Objective o = st.objectives().get(i);
                if (o.inventoryCount() || (o.type() == ObjectiveType.REACH && Progression.open(st, a, i))) return true;
            }
        }
        return false;
    }

    private boolean standsIn(Objective o, Location loc) {
        ZoneService zones = deps.zones();
        if (zones == null || loc.getWorld() == null) return false;
        for (String k : o.keys()) {
            if (k.startsWith("poi:")) {
                PoiDef poi = zones.poi(k.substring(4)).orElse(null);
                if (poi == null) continue;
                org.bukkit.World w = zones.world(poi);
                if (w != null && w.equals(loc.getWorld()) && poi.inRange(loc.getX(), loc.getY(), loc.getZ())) return true;
            } else {
                for (ZoneDef z : zones.stack(loc)) if (z.id().equals(k)) return true;
            }
        }
        return false;
    }

    /** RPG item counts in the storage slots and off hand. */
    private Map<String, Integer> held(Player p) {
        Map<String, Integer> out = new HashMap<>();
        ItemService items = deps.items();
        if (items == null) return out;
        PlayerInventory inv = p.getInventory();
        for (ItemStack it : inv.getStorageContents()) count(items, it, out);
        count(items, inv.getItemInOffHand(), out);
        return out;
    }

    private static void count(ItemService items, ItemStack it, Map<String, Integer> out) {
        if (it == null || it.isEmpty()) return;
        items.defId(it).ifPresent(id -> out.merge(id, it.getAmount(), Integer::sum));
    }

    /** Takes {@code amount} items of the ids; false (and nothing taken) when the player holds fewer. */
    private boolean take(Player p, java.util.Set<String> ids, int amount) {
        ItemService items = deps.items();
        if (items == null) return false;
        Map<String, Integer> held = held(p);
        int have = 0;
        for (String k : ids) have += held.getOrDefault(k, 0);
        if (have < amount) return false;
        int left = amount;
        PlayerInventory inv = p.getInventory();
        ItemStack[] storage = inv.getStorageContents();
        for (int i = 0; i < storage.length && left > 0; i++) {
            ItemStack it = storage[i];
            if (it == null || it.isEmpty() || !items.defId(it).map(ids::contains).orElse(false)) continue;
            int n = Math.min(left, it.getAmount());
            it.setAmount(it.getAmount() - n);
            left -= n;
        }
        inv.setStorageContents(storage);
        if (left > 0) {
            ItemStack off = inv.getItemInOffHand();
            if (!off.isEmpty() && items.defId(off).map(ids::contains).orElse(false)) {
                int n = Math.min(left, off.getAmount());
                off.setAmount(off.getAmount() - n);
                inv.setItemInOffHand(off.getAmount() <= 0 ? null : off);
                left -= n;
            }
        }
        items.inventoryChanged(p);
        return left == 0;
    }

    /** Takes the consumed items of a stage; checks every objective before taking anything. */
    private boolean consume(Player p, Stage st) {
        Map<String, Integer> held = held(p);
        List<Objective> take = new ArrayList<>();
        for (Objective o : st.objectives()) {
            if (!o.inventoryCount() || !o.consume()) continue;
            int have = 0;
            for (String k : o.keys()) have += held.getOrDefault(k, 0);
            if (have < o.count()) return false;
            take.add(o);
        }
        // objectives naming the same item must not both be paid from one stack
        Map<java.util.Set<String>, Integer> need = new LinkedHashMap<>();
        for (Objective o : take) need.merge(o.keys(), o.count(), Integer::sum);
        for (Map.Entry<java.util.Set<String>, Integer> e : need.entrySet()) {
            int have = 0;
            for (String k : e.getKey()) have += held.getOrDefault(k, 0);
            if (have < e.getValue()) return false;
        }
        for (Map.Entry<java.util.Set<String>, Integer> e : need.entrySet()) {
            if (!take(p, e.getKey(), e.getValue())) return false;
        }
        return true;
    }

    private static boolean consumes(Stage st) {
        for (Objective o : st.objectives()) if (o.inventoryCount() && o.consume()) return true;
        return false;
    }

    /** True when the stage has a condition the character's flags do not meet (it is passed over). */
    public boolean skipped(PlayerSession s, Stage st) {
        return st.when() != null && !st.when().test(k -> flag(s, k));
    }

    private static void fill(Stage st, ActiveQuest a) {
        for (int i = 0; i < st.objectives().size(); i++) a.set(i, st.objectives().get(i).count());
    }

    /** Checks that run when a stage starts: level objectives already met, items already held, zone already entered. */
    private void stageEntered(PlayerSession s, QuestDef d, ActiveQuest a) {
        Stage st = Progression.stage(d, a);
        for (int i = 0; i < st.objectives().size(); i++) {
            Objective o = st.objectives().get(i);
            if (ObjectiveMatcher.metByLevel(o, s.level()) && Progression.open(st, a, i)) Progression.add(st, a, i, o.count());
        }
        boolean scan = false;
        for (Objective o : st.objectives()) scan |= o.inventoryCount() || o.type() == ObjectiveType.REACH;
        if (scan) {
            // recount() settles and notifies on its own; run it after the caller finished its own bookkeeping
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                if (s.isOnline() && s.hasCharacter() && peek(s).active.get(d.id()) == a) recount(s);
            });
        }
    }

    /**
     * Moves through finished stages (taking their items, opening their dialogues) and announces readiness. A quest
     * without a turn-in NPC completes on its own (unless it offers a choice of items: the journal then asks).
     */
    private void settle(PlayerSession s, QuestDef d, ActiveQuest a, boolean readyBefore) {
        for (int guard = 0; guard < MAX_SETTLE; guard++) {
            if (peek(s).active.get(d.id()) != a) return;
            Stage st = Progression.stage(d, a);
            if (!Progression.stageDone(st, a)) return;
            if (Progression.lastStage(d, a)) {
                if (readyBefore) return;
                if (d.turnIn() == null && d.rewards().choice().isEmpty()) {
                    TurnInResult r = turnIn(s, d.id(), null, null);
                    if (r.ok()) return;
                }
                if (listener != null) listener.ready(s, d);
                return;
            }
            if (!skipped(s, st) && consumes(st) && !consume(s.player(), st)) {
                recount(s);
                return;
            }
            Progression.advance(d, a);
            edit(s);
            Stage next = Progression.stage(d, a);
            if (skipped(s, next)) {
                // a branch the player's earlier choices ruled out: done at once, nothing announced or taken
                fill(next, a);
                continue;
            }
            if (listener != null) listener.stageChanged(s, d, next);
            stageEntered(s, d, a);
        }
        plugin.getLogger().warning("[quest] " + d.id() + " advanced " + MAX_SETTLE + " stages in one step; stopped");
    }

    // ------------------------------------------------------------------ turn-in

    public TurnInResult turnIn(PlayerSession s, String id, @Nullable String npc, @Nullable RewardItem choice) {
        return turnIn(s, id, npc, choice, null);
    }

    /**
     * Hands a quest in. {@code stance} is the hand-in scene choice the player picked (its flags and reputation are
     * applied only when the turn-in succeeds, so backing out of the reward choice and picking again pays nothing
     * twice).
     */
    public TurnInResult turnIn(PlayerSession s, String id, @Nullable String npc, @Nullable RewardItem choice,
                               gg.resona.quest.model.@Nullable SceneChoice stance) {
        if (s == null || !s.hasCharacter()) return TurnInResult.NO_CHARACTER;
        QuestDef d = def(id).orElse(null);
        if (d == null) return TurnInResult.UNKNOWN;
        ActiveQuest a = peek(s).active.get(id);
        if (a == null) return TurnInResult.NOT_ACTIVE;
        if (npc != null && d.turnIn() != null && !npc.equals(d.turnIn())) return TurnInResult.WRONG_NPC;
        Stage last = Progression.stage(d, a);
        if (!Progression.lastStage(d, a) || hasInventoryObjectives(last)) {
            // inventory-counted objectives are authoritative at the hand-in
            refreshHeld(s, d, a);
        }
        if (!Progression.ready(d, a)) return TurnInResult.NOT_READY;
        if (!d.rewards().choice().isEmpty()) {
            if (choice == null) return TurnInResult.NEEDS_CHOICE;
            if (!choices(s, d).contains(choice)) return TurnInResult.BAD_CHOICE;
        }
        int level = payoutLevel(d, a);
        RewardPlan.Payout payout = RewardPlan.payout(d.rewards(), level, Balance::xpToNext);
        // rolled before COMMIT bumps the completion count, so the stacks are the ones the journal previewed
        List<ItemStack> fixed = new ArrayList<>();
        for (RewardItem r : d.rewards().items()) fixed.addAll(rewardStacks(s, d, r, level));
        List<ItemStack> picked = choice == null ? List.of() : rewardStacks(s, d, choice, level);
        List<ItemStack> given = new ArrayList<>();
        Player p = s.player();
        for (RewardPlan.Step step : RewardPlan.steps(d.rewards(), consumes(last) && !skipped(s, last))) {
            try {
                switch (step) {
                    case CONSUME -> {
                        if (!consume(p, last)) {
                            refreshHeld(s, d, a);
                            changed(s);
                            return TurnInResult.MISSING_ITEMS;
                        }
                    }
                    case COMMIT -> commit(s, d);
                    case GOLD -> deposit(s, Currency.GOLD, payout.gold(), d);
                    case TOKENS -> deposit(s, Currency.BOUNTY_TOKEN, payout.tokens(), d);
                    case ITEMS -> {
                        given.addAll(fixed);
                        give(p, fixed);
                    }
                    case CHOICE -> {
                        given.addAll(picked);
                        give(p, picked);
                    }
                    case XP -> plugin.levels().grant(s, payout.xp(), LevelService.Source.QUEST);
                    case REPUTATION -> {
                        for (Map.Entry<String, Integer> e : d.rewards().reputation().entrySet()) {
                            addReputation(s, e.getKey(), e.getValue(), "quest:" + d.id());
                        }
                    }
                    case TITLES -> {
                        for (String t : d.rewards().titles()) grantTitle(s, t);
                    }
                    case FLAGS -> {
                        for (Map.Entry<String, Integer> e : d.rewards().flags().entrySet()) setFlag(s, e.getKey(), e.getValue());
                    }
                    case EVENT -> {
                        if (stance != null) {
                            for (Map.Entry<String, Integer> e : stance.flags().entrySet()) setFlag(s, e.getKey(), e.getValue());
                            sceneReputation(s, stance.reputation(), "quest:" + d.id());
                            given.addAll(stanceRewards(s, d, stance, level));
                        }
                        RpgActivityEvent.fire(p, Activity.QUEST_COMPLETE, d.id(), 1,
                                Map.of("type", d.type().id(), "chapter", Integer.toString(d.chapter())));
                    }
                }
            } catch (RuntimeException ex) {
                // a failing payout step must not leave the quest half turned in; the rest is still paid
                plugin.getLogger().log(Level.SEVERE, "[quest] turn-in step " + step + " of " + d.id() + " failed", ex);
            }
        }
        if (listener != null) listener.completed(s, d, payout, given);
        changed(s);
        autoAccept(s);
        return TurnInResult.OK;
    }

    private static boolean hasInventoryObjectives(Stage st) {
        for (Objective o : st.objectives()) if (o.inventoryCount()) return true;
        return false;
    }

    private void refreshHeld(PlayerSession s, QuestDef d, ActiveQuest a) {
        Stage st = Progression.stage(d, a);
        if (!hasInventoryObjectives(st) || skipped(s, st)) return;
        Map<String, Integer> held = held(s.player());
        for (int i = 0; i < st.objectives().size(); i++) {
            Objective o = st.objectives().get(i);
            if (!o.inventoryCount()) continue;
            int n = 0;
            for (String k : o.keys()) n += held.getOrDefault(k, 0);
            if (Progression.setHeld(st, a, i, n)) edit(s);
        }
    }

    /** Level the scalable rewards are paid at: the quest level, for bounties the level they were taken at. */
    public int payoutLevel(QuestDef d, @Nullable ActiveQuest a) {
        if (d.type().bounty() && d.bounty() != null) {
            int lv = a != null && a.level > 0 ? a.level : d.level();
            return Math.clamp(lv, d.bounty().levelMin(), Math.max(d.bounty().levelMin(), d.bounty().levelMax()));
        }
        return d.level();
    }

    private void commit(PlayerSession s, QuestDef d) {
        QuestData data = edit(s);
        ActiveQuest a = data.active.remove(d.id());
        data.tracked.remove(d.id());
        long now = System.currentTimeMillis();
        data.completed.compute(d.id(), (k, c) -> {
            if (c == null) return new CompletedQuest(now);
            c.count++;
            c.last = now;
            return c;
        });
        if (d.type().bounty()) {
            BountyBoard b = boards.board(data, d.type());
            long current = boards.period(d.type(), now);
            // a bounty finished from an older period is paid but does not count against the new board
            if (a == null || a.period == current || b.period == a.period) {
                b.done.add(d.id());
                b.taken.remove(d.id());
            }
        }
    }

    private void deposit(PlayerSession s, Currency c, long amount, QuestDef d) {
        WalletService w = deps.wallet();
        if (w == null || amount <= 0) return;
        w.deposit(s, c, amount, "quest:" + d.id());
    }

    private void give(Player p, List<ItemStack> stacks) {
        ItemService items = deps.items();
        if (items == null || stacks.isEmpty()) return;
        items.give(p, stacks.toArray(ItemStack[]::new));
    }

    /**
     * The reward stack. Gear is rolled from a seed of the character, quest and completion count, so the journal's
     * preview shows exactly the item the turn-in gives.
     */
    public @Nullable ItemStack reward(PlayerSession s, QuestDef d, RewardItem r, int level) {
        ItemService items = deps.items();
        if (items == null || r == null) return null;
        ItemDef def = items.def(r.item()).orElse(null);
        if (def == null) return null;
        if (!def.isGear()) return items.create(r.item(), Math.min(r.amount(), Math.max(1, def.stackSize())));
        int ilvl = r.itemLevel() > 0 ? r.itemLevel() : def.clampItemLevel(level);
        CompletedQuest c = peek(s).completed.get(d.id());
        int round = c == null ? 0 : c.count;
        long seed = s.character().id() * 0x9E3779B97F4A7C15L ^ (d.id() + "/" + r.item()).hashCode() * 31L ^ round;
        return items.generate(r.item(), ilvl, r.rarity(), new SplittableRandom(seed));
    }

    /** The stacks a reward entry pays: gear as one rolled item, anything else split into full stacks. */
    private List<ItemStack> rewardStacks(PlayerSession s, QuestDef d, RewardItem r, int level) {
        ItemService items = deps.items();
        ItemDef def = items == null || r == null ? null : items.def(r.item()).orElse(null);
        if (def == null) return List.of();
        if (def.isGear()) {
            ItemStack it = reward(s, d, r, level);
            return it == null ? List.of() : List.of(it);
        }
        List<ItemStack> out = new ArrayList<>();
        int max = Math.max(1, def.stackSize());
        for (int left = Math.max(1, r.amount()); left > 0; left -= max) {
            ItemStack it = items.create(r.item(), Math.min(left, max));
            if (it != null) out.add(it);
        }
        return out;
    }

    /** Choice rewards the character's class can use (all of them when none fits). */
    public List<RewardItem> choices(PlayerSession s, QuestDef d) {
        List<RewardItem> all = d.rewards().choice();
        ItemService items = deps.items();
        if (items == null || all.isEmpty()) return all;
        ClassService cs = deps.classes();
        ClassDef cls = cs == null || s.classId() == null ? null : cs.find(s.classId()).orElse(null);
        List<RewardItem> out = new ArrayList<>();
        for (RewardItem r : all) {
            ItemDef def = items.def(r.item()).orElse(null);
            if (def == null) continue;
            if (usable(def, s.classId(), cls)) out.add(r);
        }
        return out.isEmpty() ? all : out;
    }

    static boolean usable(ItemDef def, @Nullable String classId, @Nullable ClassDef cls) {
        if (!def.allowsClass(classId)) return false;
        if (def.armorType() != null && classId != null && !def.armorType().classes().contains(classId)) return false;
        return def.weaponType() == null || cls == null || cls.weapons().containsKey(def.weaponType());
    }

    // ------------------------------------------------------------------ reputation / titles

    private void addReputation(PlayerSession s, String faction, int amount, String reason) {
        ReputationHook h = reputation;
        if (h != null) {
            h.add(s, faction, amount, reason);
            return;
        }
        edit(s).pendingReputation.merge(faction, amount, Integer::sum);
    }

    /** Scene stances grant reputation through the same path as rewards. */
    public void sceneReputation(PlayerSession s, Map<String, Integer> rep, String reason) {
        for (Map.Entry<String, Integer> e : rep.entrySet()) addReputation(s, e.getKey(), e.getValue(), reason);
    }

    private void grantTitle(PlayerSession s, String title) {
        TitleHook h = titles;
        if (h != null) {
            h.grant(s, title);
            return;
        }
        List<String> pending = edit(s).pendingTitles;
        if (!pending.contains(title)) pending.add(title);
    }

    /** Pays reputation and titles earned while their hooks were missing. */
    public void flushPending(PlayerSession s) {
        if (s == null || !s.hasCharacter()) return;
        QuestData data = peek(s);
        if (reputation != null && !data.pendingReputation.isEmpty()) {
            Map<String, Integer> rep = new LinkedHashMap<>(data.pendingReputation);
            edit(s).pendingReputation.clear();
            for (Map.Entry<String, Integer> e : rep.entrySet()) reputation.add(s, e.getKey(), e.getValue(), "quest:pending");
        }
        if (titles != null && !data.pendingTitles.isEmpty()) {
            List<String> t = new ArrayList<>(data.pendingTitles);
            edit(s).pendingTitles.clear();
            for (String id : t) titles.grant(s, id);
        }
    }

    // ------------------------------------------------------------------ abandon / fail

    /** Drops an accepted quest (progress lost). False when it is not active or cannot be abandoned. */
    public boolean abandon(PlayerSession s, String id, boolean force) {
        if (s == null || !s.hasCharacter()) return false;
        QuestDef d = def(id).orElse(null);
        if (!peek(s).active.containsKey(id)) return false;
        if (d != null && !d.abandonable() && !force) return false;
        drop(s, id);
        if (d != null && listener != null) listener.failed(s, d, false);
        changed(s);
        return true;
    }

    private void drop(PlayerSession s, String id) {
        QuestData data = edit(s);
        ActiveQuest a = data.active.remove(id);
        data.tracked.remove(id);
        QuestDef d = def(id).orElse(null);
        if (d != null && d.type().bounty() && a != null) {
            BountyBoard b = boards.board(data, d.type());
            if (b.period == a.period) b.taken.remove(id);
        }
        data.failed.merge(id, 1, Integer::sum);
    }

    /** Fails quests past their time limit; returns the seconds left of the most urgent one (or -1). */
    public long tickTimers(PlayerSession s, long now) {
        QuestData data = peek(s);
        long soonest = -1;
        for (ActiveQuest a : List.copyOf(data.active.values())) {
            if (a.deadline <= 0) continue;
            QuestDef d = def(a.quest).orElse(null);
            if (d != null && Progression.ready(d, a)) continue;   // finished in time: waits for the turn-in
            if (now >= a.deadline) {
                drop(s, a.quest);
                if (d != null && listener != null) listener.failed(s, d, true);
                changed(s);
                continue;
            }
            long left = (a.deadline - now) / 1000;
            soonest = soonest < 0 ? left : Math.min(soonest, left);
        }
        return soonest;
    }

    /** Expires bounties of past periods (unless finished) and rolls new boards. */
    public void refreshBoards(PlayerSession s) {
        if (s == null || !s.hasCharacter()) return;
        if (boards.refresh(s, System.currentTimeMillis())) changed(s);
    }

    void expireBounty(PlayerSession s, QuestDef d) {
        QuestData data = edit(s);
        data.active.remove(d.id());
        data.tracked.remove(d.id());
        if (listener != null) listener.failed(s, d, true);
    }

    // ------------------------------------------------------------------ tracking

    public boolean tracked(PlayerSession s, String id) {
        return peek(s).tracked.contains(id);
    }

    /** Toggles tracking. Tracking a new quest beyond the limit drops the oldest tracked one. */
    public boolean toggleTrack(PlayerSession s, String id) {
        QuestData data = edit(s);
        boolean now;
        if (data.tracked.remove(id)) {
            now = false;
        } else {
            if (!data.active.containsKey(id)) return false;
            data.tracked.addFirst(id);
            while (data.tracked.size() > config.maxTracked()) data.tracked.removeLast();
            now = true;
        }
        changed(s);
        return now;
    }

    // ------------------------------------------------------------------ scenes

    /** What a node or recipe needs; nothing when the profession module is off. */
    private Branches.@Nullable Need need(ObjectiveType type, String key) {
        gg.resona.profession.ProfessionService ps = deps.professions();
        if (ps == null) return null;
        return type == ObjectiveType.GATHER
                ? ps.node(key).map(n -> new Branches.Need(n.profession(), n.level())).orElse(null)
                : ps.recipe(key).map(r -> new Branches.Need(r.profession(), r.level())).orElse(null);
    }

    /** One profession level a choice asks for, next to the character's own. */
    public record SkillNeed(gg.resona.profession.model.Profession profession, int have, int need) {
        public boolean met() {
            return have >= need;
        }
    }

    /** Profession levels the branch behind a choice asks for (empty for most choices). */
    public List<SkillNeed> skillNeeds(PlayerSession s, QuestDef d, gg.resona.quest.model.SceneChoice c) {
        gg.resona.profession.ProfessionService ps = deps.professions();
        if (ps == null) return List.of();
        List<SkillNeed> out = new ArrayList<>();
        Branches.needs(d, c, this::need).forEach((p, lv) -> out.add(new SkillNeed(p, ps.level(s, p), lv)));
        return out;
    }

    /** The talk scene whose choice can still be changed for this running quest, or null. */
    public Branches.@Nullable Origin changeable(PlayerSession s, QuestDef d) {
        ActiveQuest a = active(s, d.id());
        return a == null ? null : Branches.changeable(d, a, this::need);
    }

    /**
     * Changes the choice of a running branch without dropping the quest: the other choice takes effect and the quest
     * restarts from the first stage of its branch. False when the branch is over or the choice is already in effect.
     */
    public boolean changeChoice(PlayerSession s, QuestDef d, gg.resona.quest.model.SceneChoice c) {
        ActiveQuest a = active(s, d.id());
        Branches.Origin from = changeable(s, d);
        if (a == null || from == null) return false;
        List<gg.resona.quest.model.SceneChoice> all = from.talk().scene().choices();
        if (!all.contains(c) || c.equals(Branches.chosen(all, k -> flag(s, k)))) return false;
        applyStance(s, d, from.talk().scene(), c);
        edit(s);
        a.stage = from.stage();
        a.resetProgress(d.stage(a.stage).objectives().size());
        fill(d.stage(a.stage), a);
        settle(s, d, a, false);
        changed(s);
        return true;
    }

    /**
     * A talk scene stance: its flags and reputation. When another stance of the same scene is already in effect
     * (the choice is changed, or the quest was dropped and taken again) that one's reputation is taken back first
     * and nothing is paid a second time.
     */
    public void applyStance(PlayerSession s, QuestDef d, gg.resona.quest.model.Scene scene, gg.resona.quest.model.SceneChoice c) {
        gg.resona.quest.model.SceneChoice before = Branches.chosen(scene.choices(), k -> flag(s, k));
        if (before != null) {
            if (before.equals(c)) return;
            for (String k : before.flags().keySet()) if (!c.flags().containsKey(k)) setFlag(s, k, 0);
            Map<String, Integer> back = new HashMap<>();
            before.reputation().forEach((f, n) -> back.put(f, -n));
            c.reputation().forEach((f, n) -> back.merge(f, n, Integer::sum));
            back.values().removeIf(n -> n == 0);
            for (Map.Entry<String, Integer> e : c.flags().entrySet()) setFlag(s, e.getKey(), e.getValue());
            sceneReputation(s, back, "quest:" + d.id());
            changed(s);
            return;
        }
        for (Map.Entry<String, Integer> e : c.flags().entrySet()) setFlag(s, e.getKey(), e.getValue());
        sceneReputation(s, c.reputation(), "quest:" + d.id());
        List<ItemStack> given = stanceRewards(s, d, c, payoutLevel(d, peek(s).active.get(d.id())));
        if (listener != null && !given.isEmpty()) listener.stanceRewarded(s, d, c, given);
        changed(s);
    }

    /**
     * Pays a stance's own rewards (xp, gold, items, titles) and returns the item stacks given. Callers make sure it
     * runs once: TALK scenes only while the objective is open, hand-in scenes inside a successful turn-in.
     */
    private List<ItemStack> stanceRewards(PlayerSession s, QuestDef d, gg.resona.quest.model.SceneChoice c, int level) {
        Rewards r = c.rewards();
        if (r == null || r.isEmpty()) return List.of();
        RewardPlan.Payout pay = RewardPlan.payout(r, level, Balance::xpToNext);
        deposit(s, Currency.GOLD, pay.gold(), d);
        if (pay.xp() > 0) plugin.levels().grant(s, pay.xp(), LevelService.Source.QUEST);
        List<ItemStack> stacks = new ArrayList<>();
        for (RewardItem it : r.items()) stacks.addAll(rewardStacks(s, d, it, level));
        give(s.player(), stacks);
        for (String t : r.titles()) grantTitle(s, t);
        return stacks;
    }

    // ------------------------------------------------------------------ admin

    /** Completes the current stage's objectives (admin). */
    public boolean forceStage(PlayerSession s, String id) {
        ActiveQuest a = active(s, id);
        QuestDef d = def(id).orElse(null);
        if (a == null || d == null) return false;
        boolean readyBefore = Progression.ready(d, a);
        Stage st = Progression.stage(d, a);
        edit(s);
        for (int i = 0; i < st.objectives().size(); i++) a.set(i, st.objectives().get(i).count());
        if (consumes(st)) {
            // the admin skip does not take items the player may not have
            Progression.advance(d, a);
            if (listener != null && !Progression.ready(d, a)) listener.stageChanged(s, d, Progression.stage(d, a));
            stageEntered(s, d, a);
        }
        settle(s, d, a, readyBefore);
        changed(s);
        return true;
    }

    /** Forgets a quest entirely (active, completed, failed) so it can be taken again (admin). */
    public boolean reset(PlayerSession s, String id) {
        QuestData data = edit(s);
        boolean any = data.active.remove(id) != null;
        any |= data.completed.remove(id) != null;
        any |= data.failed.remove(id) != null;
        data.tracked.remove(id);
        data.daily.done.remove(id);
        data.daily.taken.remove(id);
        data.weekly.done.remove(id);
        data.weekly.taken.remove(id);
        changed(s);
        return any;
    }

    /** Clears every quest of the character (admin). */
    public void resetAll(PlayerSession s) {
        QuestData data = edit(s);
        data.active.clear();
        data.completed.clear();
        data.failed.clear();
        data.tracked.clear();
        data.daily = new BountyBoard();
        data.weekly = new BountyBoard();
        changed(s);
    }

    void changed(PlayerSession s) {
        if (listener != null) listener.changed(s);
    }

    /** True when the definition still exists (characters may hold quests removed from content). */
    public boolean known(String id) {
        return def(id).isPresent();
    }

    /** Quests of the given type in journal order. */
    public static int compare(QuestDef a, QuestDef b) {
        int c = Integer.compare(a.chapter(), b.chapter());
        if (c != 0) return c;
        c = Integer.compare(a.level(), b.level());
        if (c != 0) return c;
        c = Integer.compare(a.order(), b.order());
        return c != 0 ? c : a.id().compareTo(b.id());
    }

    /** Bounty kinds in board order. */
    public static final List<QuestType> BOUNTY_KINDS = List.of(QuestType.DAILY_BOUNTY, QuestType.WEEKLY_BOUNTY);
}
