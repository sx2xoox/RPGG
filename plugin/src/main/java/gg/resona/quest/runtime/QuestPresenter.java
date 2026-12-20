package gg.resona.quest.runtime;

import gg.resona.ResonaPlugin;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.hud.HudService;
import gg.resona.hud.MarkerKind;
import gg.resona.hud.Toast;
import gg.resona.npc.DialogueService;
import gg.resona.npc.NpcService;
import gg.resona.profile.PlayerSession;
import gg.resona.quest.data.ActiveQuest;
import gg.resona.quest.data.QuestData;
import gg.resona.quest.logic.Progression;
import gg.resona.quest.logic.RewardPlan;
import gg.resona.quest.model.DialogueRef;
import gg.resona.quest.model.Objective;
import gg.resona.quest.model.ObjectiveType;
import gg.resona.quest.model.QuestDef;
import gg.resona.quest.model.Stage;
import gg.resona.quest.model.Target;
import gg.resona.zone.WaystoneService;
import gg.resona.zone.ZoneService;
import gg.resona.zone.model.PoiDef;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Shows quest state: HUD toasts, the tracker sidebar of tracked quests, compass markers toward the current
 * objective, NPC markers (through {@link QuestMarkers}) and the NPC dialogues a stage opens. Updates are coalesced
 * to one per player per {@value #FLUSH_TICKS} ticks.
 */
public final class QuestPresenter implements QuestEngine.Listener {

    static final int FLUSH_TICKS = 5;
    static final String MARKER_PREFIX = "quest:";
    private static final int MAX_LINES = 5;

    /** Per-character view state (cleared on character switch with the other attachments). */
    /** A compass target: where it points and how it is drawn (main-story quests get their own marker). */
    record TargetMark(Location location, MarkerKind kind) {
    }

    static final class View {
        List<Component> lines = List.of();
        Map<String, TargetMark> markers = new LinkedHashMap<>();
        boolean shown;
        long warnedDeadline;
    }

    static final PlayerSession.Attachment<View> VIEW = new PlayerSession.Attachment<>("quest.view", View.class);

    private final ResonaPlugin plugin;
    private final QuestEngine engine;
    private final QuestText text;
    private final QuestMarkers markers;
    private final Set<UUID> dirty = new HashSet<>();
    private BukkitTask task;
    private long ticks;

    public QuestPresenter(ResonaPlugin plugin, QuestEngine engine, QuestText text, QuestMarkers markers) {
        this.plugin = plugin;
        this.engine = engine;
        this.text = text;
        this.markers = markers;
    }

    public void start() {
        if (task != null) return;
        task = plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, FLUSH_TICKS, FLUSH_TICKS);
    }

    public void stop() {
        if (task != null) task.cancel();
        task = null;
        dirty.clear();
    }

    private @Nullable HudService hud() {
        return engine.deps().hud();
    }

    private void toast(PlayerSession s, Toast t) {
        HudService h = hud();
        if (h != null) h.notify(s.player(), t);
        else s.player().sendActionBar(t.text());
    }

    private void sound(Player p, org.bukkit.Sound sound, float pitch) {
        p.playSound(Sound.sound(sound, Sound.Source.MASTER, 0.6f, pitch));
    }

    // ------------------------------------------------------------------ engine callbacks

    @Override
    public void accepted(PlayerSession s, QuestDef d) {
        toast(s, Toast.of(Toast.Kind.QUEST, Messages.get("quest.toast.accepted", Text.ph("title", text.name(d))))
                .withKey("quest:" + d.id()).withPriority(Toast.Priority.HIGH));
        sound(s.player(), org.bukkit.Sound.ITEM_BOOK_PAGE_TURN, 1.1f);
        Stage first = d.stage(0);
        if (first.startDialogue() != null) openDialogue(s, first.startDialogue());
    }

    @Override
    public void progressed(PlayerSession s, QuestDef d, Objective o, int value) {
        boolean done = value >= o.count();
        toast(s, Toast.of(Toast.Kind.QUEST, text.progressToast(o, value)).withKey("quest:" + d.id() + ":" + o.id())
                .withPriority(done ? Toast.Priority.NORMAL : Toast.Priority.LOW).withMillis(done ? 3000 : 2000));
        if (done) sound(s.player(), org.bukkit.Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.4f);
    }

    @Override
    public void stageChanged(PlayerSession s, QuestDef d, Stage stage) {
        Component line = stage.journal().isBlank() ? text.plainTitle(d) : Text.mm(stage.journal());
        toast(s, Toast.of(Toast.Kind.QUEST, Messages.get("quest.toast.stage", Text.ph("title", text.name(d)), Text.ph("step", line)))
                .withKey("quest:" + d.id()).withPriority(Toast.Priority.HIGH));
        sound(s.player(), org.bukkit.Sound.ITEM_BOOK_PAGE_TURN, 1.3f);
        // the stage that just finished may have an ending dialogue, the new one an opening one
        int index = d.stages().indexOf(stage);
        DialogueRef end = index > 0 ? d.stages().get(index - 1).endDialogue() : null;
        DialogueRef start = stage.startDialogue();
        if (end != null) openDialogue(s, end);
        else if (start != null) openDialogue(s, start);
    }

    @Override
    public void ready(PlayerSession s, QuestDef d) {
        Component msg = d.turnIn() == null
                ? Messages.get("quest.toast.ready_self", Text.ph("title", text.name(d)))
                : Messages.get("quest.toast.ready", Text.ph("title", text.name(d)), Text.ph("npc", text.npc(d.turnIn())));
        toast(s, Toast.of(Toast.Kind.QUEST, msg).withKey("quest:" + d.id()).withPriority(Toast.Priority.HIGH).withMillis(4000));
        sound(s.player(), org.bukkit.Sound.BLOCK_NOTE_BLOCK_CHIME, 1.2f);
        DialogueRef end = d.stages().getLast().endDialogue();
        if (end != null) openDialogue(s, end);
    }

    @Override
    public void completed(PlayerSession s, QuestDef d, RewardPlan.Payout payout, List<ItemStack> items) {
        Player p = s.player();
        toast(s, Toast.of(Toast.Kind.ACHIEVE, Messages.get("quest.toast.completed", Text.ph("title", text.name(d))))
                .withKey("quest:" + d.id()).withPriority(Toast.Priority.HIGH).withMillis(4000));
        sound(p, org.bukkit.Sound.UI_TOAST_CHALLENGE_COMPLETE, 1.0f);
        p.sendMessage(Messages.get("quest.msg.completed", Text.ph("title", text.name(d))));
        List<Component> lines = new ArrayList<>();
        if (payout.xp() > 0) lines.add(Messages.get("quest.reward.xp", Text.ph("amount", gg.resona.core.util.Formats.integer(payout.xp()))));
        if (payout.gold() > 0) lines.add(text.currency(gg.resona.core.economy.Currency.GOLD, payout.gold()));
        if (payout.tokens() > 0) lines.add(text.currency(gg.resona.core.economy.Currency.BOUNTY_TOKEN, payout.tokens()));
        for (ItemStack it : items) lines.add(Messages.get("quest.reward.item_stack", Text.ph("item", itemName(it)), Text.ph("amount", it.getAmount())));
        for (Map.Entry<String, Integer> e : d.rewards().reputation().entrySet()) lines.add(text.reputation(e.getKey(), e.getValue()));
        for (String t : d.rewards().titles()) lines.add(Messages.get("quest.reward.title", Text.ph("title", QuestText.titleName(t))));
        for (Component c : lines) p.sendMessage(Messages.get("quest.msg.reward_line", Text.ph("line", c)));
    }

    private static Component itemName(ItemStack it) {
        Component n = it.getData(io.papermc.paper.datacomponent.DataComponentTypes.CUSTOM_NAME);
        if (n == null) n = it.getData(io.papermc.paper.datacomponent.DataComponentTypes.ITEM_NAME);
        return n != null ? n : Component.translatable(it.translationKey());
    }

    @Override
    public void failed(PlayerSession s, QuestDef d, boolean expired) {
        if (expired) {
            toast(s, Toast.of(Toast.Kind.WARN, Messages.get(d.type().bounty() ? "quest.toast.bounty_expired" : "quest.toast.expired",
                    Text.ph("title", text.name(d)))).withKey("quest:" + d.id()).withPriority(Toast.Priority.HIGH));
        } else {
            s.player().sendMessage(Messages.get("quest.msg.abandoned", Text.ph("title", text.name(d))));
        }
    }

    @Override
    public void changed(PlayerSession s) {
        markers.invalidate(s);
        NpcService npcs = engine.deps().npcs();
        if (npcs != null) npcs.refreshMarkers(s.player());
        dirty.add(s.uuid());
    }

    /** Redraws a player's tracker and compass on the next flush (e.g. after the HUD cleared them). */
    public void redraw(PlayerSession s) {
        View v = s.attachment(VIEW, View::new);
        v.lines = List.of();
        v.markers.clear();
        v.shown = false;
        dirty.add(s.uuid());
    }

    // ------------------------------------------------------------------ flush

    private void tick() {
        ticks += FLUSH_TICKS;
        boolean second = ticks % 20 == 0;
        boolean slow = ticks % 40 == 0;
        long now = System.currentTimeMillis();
        for (PlayerSession s : plugin.sessions().all()) {
            if (!s.isOnline() || !s.hasCharacter() || s.isLoading()) continue;
            boolean timed = false;
            if (second) {
                long left = engine.tickTimers(s, now);
                timed = left >= 0;
                if (timed) warnTimer(s, left);
            }
            if (dirty.remove(s.uuid()) || (second && timed) || slow) apply(s);
        }
        dirty.removeIf(id -> plugin.getServer().getPlayer(id) == null);
    }

    private void warnTimer(PlayerSession s, long left) {
        int warn = engine.config().timerWarnSeconds();
        if (warn <= 0 || left > warn) return;
        View v = s.attachment(VIEW, View::new);
        QuestData data = engine.peek(s);
        for (ActiveQuest a : data.active.values()) {
            if (a.deadline <= 0 || a.deadline == v.warnedDeadline) continue;
            if ((a.deadline - System.currentTimeMillis()) / 1000 > warn) continue;
            v.warnedDeadline = a.deadline;
            engine.def(a.quest).ifPresent(d -> toast(s, Toast.of(Toast.Kind.WARN, Messages.get("quest.toast.timer",
                    Text.ph("title", text.name(d)), Text.ph("time", gg.resona.core.util.Formats.duration(left))))
                    .withKey("quest:timer").withPriority(Toast.Priority.HIGH)));
            return;
        }
    }

    /** Builds and sends the tracker lines and compass markers when they changed. */
    void apply(PlayerSession s) {
        View v = s.attachment(VIEW, View::new);
        QuestData data = engine.peek(s);
        List<Component> lines = new ArrayList<>();
        Map<String, TargetMark> want = new LinkedHashMap<>();
        long now = System.currentTimeMillis();
        for (String id : List.copyOf(data.tracked)) {
            ActiveQuest a = data.active.get(id);
            QuestDef d = engine.def(id).orElse(null);
            if (a == null || d == null) continue;
            if (lines.size() < MAX_LINES) lines.addAll(lines(d, a, now, MAX_LINES - lines.size()));
            Location loc = target(s, d, a);
            if (loc != null) want.put(MARKER_PREFIX + id, new TargetMark(loc,
                    d.type().mainStory() ? MarkerKind.QUEST_MAIN : MarkerKind.QUEST));
        }
        HudService h = hud();
        if (h == null) return;
        Player p = s.player();
        if (!lines.equals(v.lines) || (!v.shown && !lines.isEmpty())) {
            v.lines = List.copyOf(lines);
            v.shown = !lines.isEmpty();
            if (lines.isEmpty()) h.clearTracker(p);
            else h.setTracker(p, null, lines);
        }
        for (String id : new ArrayList<>(v.markers.keySet())) {
            if (!want.containsKey(id)) {
                h.removeMarker(p, id);
                v.markers.remove(id);
            }
        }
        for (Map.Entry<String, TargetMark> e : want.entrySet()) {
            TargetMark old = v.markers.get(e.getKey());
            if (old != null && old.kind() == e.getValue().kind() && same(old.location(), e.getValue().location())) continue;
            h.setMarker(p, e.getKey(), e.getValue().kind(), e.getValue().location());
            v.markers.put(e.getKey(), e.getValue());
        }
    }

    private static boolean same(Location a, Location b) {
        return Objects.equals(a.getWorld(), b.getWorld()) && a.distanceSquared(b) < 1;
    }

    private List<Component> lines(QuestDef d, ActiveQuest a, long now, int room) {
        List<Component> out = new ArrayList<>();
        out.add(text.trackerLine(d));
        if (Progression.ready(d, a)) {
            out.add(d.turnIn() == null ? Messages.get("quest.tracker.claim")
                    : Messages.get("quest.tracker.turnin", Text.ph("npc", text.npc(d.turnIn()))));
        } else {
            Stage st = Progression.stage(d, a);
            for (int i = 0; i < st.objectives().size(); i++) {
                if (Progression.done(st, a, i)) continue;
                if (st.ordered() && !Progression.open(st, a, i)) break;
                out.add(Messages.get("quest.tracker.objective", Text.ph("line", text.objective(st, a, i))));
            }
        }
        if (a.deadline > 0 && !Progression.ready(d, a)) {
            out.add(Messages.get("quest.tracker.timer", Text.ph("time", gg.resona.core.util.Formats.duration(Math.max(0, (a.deadline - now) / 1000)))));
        }
        return out.size() > room ? out.subList(0, room) : out;
    }

    // ------------------------------------------------------------------ compass targets

    /** Where the compass points for a quest: the turn-in NPC when ready, else the current objective's target. */
    public @Nullable Location target(PlayerSession s, QuestDef d, ActiveQuest a) {
        if (Progression.ready(d, a)) return d.turnIn() == null ? null : resolve(s, Target.npc(d.turnIn()));
        Stage st = Progression.stage(d, a);
        int i = Progression.current(st, a);
        if (!st.ordered()) {
            for (int k = 0; k < st.objectives().size(); k++) {
                if (!Progression.done(st, a, k) && targetOf(st, st.objectives().get(k)) != null) {
                    i = k;
                    break;
                }
            }
        }
        if (i < 0) return null;
        Target t = targetOf(st, st.objectives().get(i));
        return t == null ? null : resolve(s, t);
    }

    static @Nullable Target targetOf(Stage st, Objective o) {
        if (o.marker() != null) return o.marker();
        if (o.type() == ObjectiveType.TALK && o.npc() != null) return Target.npc(o.npc());
        for (String k : o.keys()) {
            if (o.type() == ObjectiveType.REACH && k.startsWith("poi:")) return Target.poi(k.substring(4));
            if (o.type() == ObjectiveType.INTERACT && k.startsWith("waystone:")) return Target.waystone(k.substring(9));
        }
        return st.marker();
    }

    private @Nullable Location resolve(PlayerSession s, Target t) {
        Location here = s.player().getLocation();
        switch (t.kind()) {
            case NPC -> {
                NpcService npcs = engine.deps().npcs();
                Location l = npcs == null ? null : npcs.location(t.id());
                return l == null ? null : l.clone();
            }
            case POI -> {
                ZoneService zones = engine.deps().zones();
                PoiDef poi = zones == null ? null : zones.poi(t.id()).orElse(null);
                World w = poi == null ? null : zones.world(poi);
                if (w == null) return null;
                return new Location(w, poi.x(), Double.isNaN(poi.y()) ? here.getY() : poi.y(), poi.z());
            }
            case WAYSTONE -> {
                WaystoneService ws = engine.deps().waystones();
                return ws == null ? null : ws.core(t.id()).or(() -> ws.arrival(t.id())).orElse(null);
            }
            case LOCATION -> {
                World w = plugin.mainWorld();
                return w == null ? null : new Location(w, t.x(), here.getY(), t.z());
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ stage dialogues

    /**
     * Opens an NPC dialogue a stage names when the player is near that NPC, not fighting and not in a menu (a
     * dialogue thrown over a fight or a shop would be worse than none).
     */
    private void openDialogue(PlayerSession s, DialogueRef ref) {
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            DialogueService ds = engine.deps().dialogues();
            NpcService npcs = engine.deps().npcs();
            Player p = s.player();
            if (ds == null || npcs == null || !p.isOnline() || s.isDead() || s.inCombat() || ds.talking(p)) return;
            if (p.getOpenInventory().getType() != InventoryType.CRAFTING) return;
            Location at = npcs.location(ref.npc());
            double max = engine.config().dialogueDistance();
            if (at == null || at.getWorld() != p.getWorld() || at.distanceSquared(p.getLocation()) > max * max) return;
            ds.open(p, ref.npc(), ref.dialogue(), ref.node());
        }, 10L);
    }

    /** Debug numbers for {@code /rpgquest info}. */
    public Map<String, Object> debug(PlayerSession s) {
        View v = s.attachment(VIEW, View::new);
        Map<String, Object> out = new HashMap<>();
        out.put("lines", v.lines.size());
        out.put("markers", v.markers.keySet());
        return out;
    }
}
