package gg.resona.tutorial.runtime;

import gg.resona.ResonaPlugin;
import gg.resona.core.content.ContentRegistry;
import gg.resona.core.event.Activity;
import gg.resona.core.event.RpgActivityEvent;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.hud.HudService;
import gg.resona.hud.MarkerKind;
import gg.resona.hud.Toast;
import gg.resona.item.ItemService;
import gg.resona.item.equip.AccessorySlot;
import gg.resona.npc.NpcService;
import gg.resona.npc.hook.QuestState;
import gg.resona.profile.DataKey;
import gg.resona.profile.PlayerSession;
import gg.resona.profile.ProfileService;
import gg.resona.quest.QuestService;
import gg.resona.quest.model.QuestDef;
import gg.resona.tutorial.TutorialConfig;
import gg.resona.tutorial.TutorialService;
import gg.resona.tutorial.data.Status;
import gg.resona.tutorial.data.TutorialData;
import gg.resona.tutorial.data.TutorialSettings;
import gg.resona.tutorial.logic.TutorialMachine;
import gg.resona.tutorial.logic.TutorialPlan;
import gg.resona.tutorial.logic.Transition;
import gg.resona.tutorial.model.Feature;
import gg.resona.tutorial.model.Objective;
import gg.resona.tutorial.model.ObjectiveKind;
import gg.resona.tutorial.model.StepId;
import gg.resona.tutorial.model.TipDef;
import gg.resona.tutorial.model.TipTrigger;
import gg.resona.tutorial.model.TourStop;
import gg.resona.zone.ZoneService;
import gg.resona.zone.model.ZoneDef;
import gg.resona.zone.model.ZoneType;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.util.Vector;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.logging.Level;

/**
 * The tutorial controller: per-player runtime state, event routing into the {@link TutorialMachine}, presentation
 * of transitions (titles, chat summaries, sounds, rewards), and the guidance shown while a step runs (top line,
 * compass marker, client-side particle trail, reminders). Main thread only.
 */
public final class TutorialRuntime {

    public static final DataKey<TutorialData> DATA = DataKey.character("tutorial.state", TutorialData.class, TutorialData::new);
    public static final DataKey<TutorialSettings> SETTINGS = DataKey.account("tutorial.settings", TutorialSettings.class, TutorialSettings::new);

    /** Ticks between runtime passes. */
    public static final int PERIOD = 5;
    static final String MARKER = "tutorial:target";
    private static final int FREE_RETRIES = 120;

    private final ResonaPlugin plugin;
    private final Hooks hooks;
    private final ContentRegistry<TourStop> stops;
    private final ContentRegistry<TipDef> tipDefs;
    private TutorialConfig cfg;
    private TutorialMachine machine = new TutorialMachine(TutorialPlan.empty());
    private final Map<UUID, PlayerState> states = new HashMap<>();
    private final TrainingYard yard;
    private final Rewards rewards;
    private final Tips tips;
    private final TutorialText text;
    private final List<TutorialService.Listener> listeners = new CopyOnWriteArrayList<>();
    private Screens screens;
    private long tick;
    private int anchorCount = -1;

    /** The screens this runtime opens (implemented by the menu package). */
    public interface Screens {
        void offer(Player p);

        void classWelcome(Player p);

        void stepDetail(Player p);
    }

    public TutorialRuntime(ResonaPlugin plugin, TutorialConfig cfg, ContentRegistry<TourStop> stops, ContentRegistry<TipDef> tips) {
        this.plugin = plugin;
        this.hooks = new Hooks(plugin);
        this.cfg = cfg;
        this.stops = stops;
        this.tipDefs = tips;
        this.yard = new TrainingYard(hooks, cfg);
        this.rewards = new Rewards(hooks, cfg);
        this.tips = new Tips(this, tips, cfg);
        this.text = new TutorialText(hooks, stops);
    }

    public void screens(Screens screens) {
        this.screens = screens;
    }

    public Hooks hooks() {
        return hooks;
    }

    public TutorialConfig config() {
        return cfg;
    }

    public void config(TutorialConfig cfg) {
        this.cfg = cfg;
        yard.config(cfg);
        rewards.config(cfg);
        tips.config(cfg);
    }

    public TutorialMachine machine() {
        return machine;
    }

    public ContentRegistry<TourStop> stops() {
        return stops;
    }

    public ContentRegistry<TipDef> tipDefs() {
        return tipDefs;
    }

    public void addListener(TutorialService.Listener l) {
        listeners.add(l);
    }

    public void removeListener(TutorialService.Listener l) {
        listeners.remove(l);
    }

    // ------------------------------------------------------------------ data

    public PlayerSession session(Player p) {
        return p == null ? null : plugin.sessions().active(p);
    }

    /** Mutable data (marks the character dirty). */
    public TutorialData data(PlayerSession s) {
        return s.character().get(DATA).normalize();
    }

    /** Read access without marking dirty. */
    public TutorialData peek(PlayerSession s) {
        return s.character().peek(DATA).normalize();
    }

    public TutorialSettings settings(PlayerSession s) {
        return s.account().data().get(SETTINGS);
    }

    public void saveSettings(PlayerSession s, Consumer<TutorialSettings> edit) {
        edit.accept(s.account().get(SETTINGS));
        PlayerState st = states.get(s.uuid());
        if (st != null) {
            st.barSig = Long.MIN_VALUE;
            st.markerSig = null;
            hideGuidance(s.player(), st);
        }
    }

    void later(long ticks, Runnable r) {
        plugin.getServer().getScheduler().runTaskLater(plugin, r, Math.max(1, ticks));
    }

    // ------------------------------------------------------------------ plan

    /** Rebuilds the plan from config, content and the modules present, then brings every online player in line. */
    public void rebuildPlan() {
        ZoneService zones = hooks.zones();
        anchorCount = zones == null ? 0 : zones.anchors().size();
        machine = new TutorialMachine(TutorialPlan.build(cfg.planSpec(), List.copyOf(stops.all()), this::available));
        for (PlayerState st : List.copyOf(states.values())) {
            Player p = Bukkit.getPlayer(st.uuid);
            PlayerSession s = session(p);
            if (s == null || s.character().id() != st.characterId || !st.arrived) continue;
            TutorialData d = data(s);
            if (d.status() == Status.ACTIVE) present(s, st, machine.resume(d, System.currentTimeMillis()));
        }
    }

    /** Objectives whose module, NPC, waystone, quest, mob or hub anchor is missing are left out of the plan. */
    boolean available(Objective o) {
        for (Feature f : o.kind().needs()) if (!hooks.has(f)) return false;
        TutorialConfig.Training tr = cfg.training();
        return switch (o.kind()) {
            case TALK -> hooks.npcs().npc(o.target()).isPresent();
            case WAYSTONE -> hooks.waystones().waystone(o.target()).isPresent();
            case DUMMY_HITS -> hooks.zones() != null && !hooks.zones().anchors(tr.dummyPrefix()).isEmpty();
            case DODGE -> hooks.zones() != null && hooks.zones().anchor(tr.anchor()).isPresent()
                    && hooks.mobs().def(tr.dodge().mob()).map(d -> d.abilities().stream().anyMatch(a -> a.id().equals(tr.dodge().ability())))
                    .orElse(false);
            case QUEST_ACCEPT -> hooks.quests().quest(o.target()).isPresent();
            case DEPART -> hooks.zones().zones().stream().anyMatch(z -> cfg.quest().departTypes().contains(z.type().id()));
            default -> true;
        };
    }

    // ------------------------------------------------------------------ character lifecycle

    public void onLoad(PlayerSession s, boolean firstTime) {
        Player p = s.player();
        PlayerState old = states.remove(p.getUniqueId());
        if (old != null) cleanup(p, old);
        PlayerState st = new PlayerState(p.getUniqueId(), s.character().id());
        states.put(p.getUniqueId(), st);
        if (firstTime) {
            data(s).eligible = true;
            if (cfg.autoOffer() && hooks.zones() != null && !cfg.startAnchor().isEmpty()) {
                Location start = hooks.zones().anchor(cfg.startAnchor()).orElse(null);
                if (start != null) later(2, () -> {
                    if (states.get(p.getUniqueId()) == st && p.isOnline()) p.teleportAsync(start);
                });
            }
        }
        later(cfg.startDelayTicks(), () -> arrive(p, st));
    }

    private void arrive(Player p, PlayerState st) {
        if (states.get(p.getUniqueId()) != st || !p.isOnline()) return;
        PlayerSession s = session(p);
        if (s == null || s.character().id() != st.characterId) return;
        st.arrived = true;
        TutorialData d = data(s);
        rewards.claimDue(s, d);
        long now = System.currentTimeMillis();
        switch (d.status()) {
            case ACTIVE -> {
                List<Transition> t = machine.resume(d, now);
                present(s, st, t);
                if (data(s).status() != Status.ACTIVE) return;
                if (t.stream().noneMatch(x -> x instanceof Transition.StepEntered)) resumeStep(s, st);
                poll(s, st);
            }
            case NONE -> {
                if (d.eligible && cfg.autoOffer() && d.offers < cfg.maxOffers()) whenFree(p, st, 0, () -> offer(p));
            }
            default -> {
            }
        }
    }

    /** Relog in the middle of a step: replays what the step needs and reminds where things stand. */
    private void resumeStep(PlayerSession s, PlayerState st) {
        TutorialData d = peek(s);
        Player p = s.player();
        if (d.step == StepId.INTRO) {
            whenFree(p, st, 0, () -> playIntro(p));
            return;
        }
        if (d.step == StepId.CLASS && screens != null) whenFree(p, st, 0, () -> screens.classWelcome(p));
        p.sendMessage(Messages.get("tutorial.chat.resume", Text.ph("pos", TutorialText.position(machine, d.step)),
                Text.ph("step", TutorialText.stepName(d.step)),
                Text.ph("button", Buttons.of("tutorial.button.review", "tutorial.button.review_hover", Buttons.sub("안내")))));
    }

    public void onUnload(PlayerSession s) {
        PlayerState st = states.remove(s.uuid());
        if (st != null) cleanup(s.player(), st);
    }

    /** Removes everything shown for a player (cinematic, top line, marker, training construct). */
    private void cleanup(Player p, PlayerState st) {
        if (st.cinematic != null) {
            st.cinematic.abort();
            st.cinematic = null;
        }
        if (p != null) {
            Cinematic.freeze(p, false);
            hideGuidance(p, st);
        }
        yard.removeConstruct(st.uuid);
    }

    public void shutdown() {
        for (PlayerState st : List.copyOf(states.values())) cleanup(Bukkit.getPlayer(st.uuid), st);
        states.clear();
        yard.removeAll();
        yard.forgetDummyOwner();
    }

    /** Runs {@code action} once the player has no inventory, screen or conversation open (polls every second). */
    private void whenFree(Player p, PlayerState st, int attempt, Runnable action) {
        if (states.get(p.getUniqueId()) != st || !p.isOnline()) return;
        if (free(p)) {
            action.run();
            return;
        }
        if (attempt >= FREE_RETRIES) return;
        later(20, () -> whenFree(p, st, attempt + 1, action));
    }

    boolean free(Player p) {
        if (p.getOpenInventory().getTopInventory().getType() != InventoryType.CRAFTING) return false;
        var screens = hooks.screens();
        if (screens != null && screens.current(p) != null) return false;
        var dialogues = hooks.dialogues();
        return dialogues == null || !dialogues.talking(p);
    }

    // ------------------------------------------------------------------ player actions

    /** Shows the first dialog (watch the intro, go straight to the harbour, or skip). Counts towards max-offers. */
    public void offer(Player p) {
        PlayerSession s = session(p);
        if (s == null || screens == null) return;
        TutorialData d = data(s);
        if (d.status() != Status.NONE) return;
        d.offers++;
        screens.offer(p);
    }

    /** Starts the tutorial; {@code watchIntro} plays the intro, otherwise it counts as seen. */
    public boolean begin(Player p, boolean watchIntro) {
        PlayerSession s = session(p);
        PlayerState st = s == null ? null : states.get(p.getUniqueId());
        if (s == null || st == null) return false;
        TutorialData d = data(s);
        if (d.status() != Status.NONE) return false;
        long now = System.currentTimeMillis();
        List<Transition> t = new ArrayList<>(machine.start(d, now));
        if (d.status() == Status.ACTIVE && d.step == StepId.INTRO) {
            if (watchIntro) {
                present(s, st, t);
                playIntro(p);
                return true;
            }
            t.addAll(machine.complete(d, "intro", now));
        }
        present(s, st, t);
        return true;
    }

    /** Skips the rest of the tutorial; the on-skip rewards are granted. */
    public boolean skip(Player p) {
        PlayerSession s = session(p);
        PlayerState st = s == null ? null : states.get(p.getUniqueId());
        if (s == null || st == null) return false;
        List<Transition> t = machine.skip(data(s), System.currentTimeMillis());
        present(s, st, t);
        return !t.isEmpty();
    }

    public void playIntro(Player p) {
        PlayerState st = states.get(p.getUniqueId());
        PlayerSession s = session(p);
        if (st == null || s == null || st.cinematic != null) return;
        if (peek(s).step != StepId.INTRO) return;
        hideGuidance(p, st);
        Cinematic c = new Cinematic(plugin, p, cfg.intro().scenes(), hooks.zones(), hooks.hud(), cfg.intro().minTicksBeforeSkip(),
                (pl, skipped) -> {
                    PlayerState cur = states.get(pl.getUniqueId());
                    if (cur != st) return;
                    st.cinematic = null;
                    complete(pl, "intro");
                });
        st.cinematic = c;
        c.start();
    }

    /**
     * Sneak: the next intro scene. At the intro step without a running cinematic (it never got a free moment, or the
     * player closed it from the step screen) sneaking finishes the intro, as the objective line says.
     */
    public void sneak(Player p) {
        PlayerState st = states.get(p.getUniqueId());
        if (st == null) return;
        if (st.cinematic != null) {
            st.cinematic.trySkip();
            return;
        }
        PlayerSession s = session(p);
        if (!st.arrived || s == null) return;
        TutorialData d = peek(s);
        if (d.status() == Status.ACTIVE && d.step == StepId.INTRO) complete(p, "intro");
    }

    public boolean inCinematic(Player p) {
        PlayerState st = states.get(p.getUniqueId());
        return st != null && st.cinematic != null;
    }

    /** Completes an objective of the current step (screens, admin). */
    public void complete(Player p, String objective) {
        PlayerSession s = session(p);
        PlayerState st = states.get(p.getUniqueId());
        if (s == null || st == null) return;
        present(s, st, machine.complete(data(s), objective, System.currentTimeMillis()));
    }

    /** Routes a game event to the first pending objective of the current step that it satisfies. */
    void progress(Player p, ObjectiveKind kind, String target, int amount) {
        PlayerSession s = session(p);
        PlayerState st = s == null ? null : states.get(p.getUniqueId());
        if (s == null || st == null) return;
        TutorialData d = peek(s);
        if (d.status() != Status.ACTIVE) return;
        for (Objective o : machine.pending(d)) {
            if (o.kind() != kind || (!o.target().isEmpty() && !o.target().equals(target))) continue;
            present(s, st, machine.progress(data(s), o.id(), amount, System.currentTimeMillis()));
            return;
        }
    }

    // ------------------------------------------------------------------ admin

    public List<Transition> jump(Player p, StepId step) {
        PlayerSession s = session(p);
        PlayerState st = states.get(p.getUniqueId());
        if (s == null || st == null) return List.of();
        if (st.cinematic != null) {
            st.cinematic.abort();
            st.cinematic = null;
        }
        List<Transition> t = machine.jump(data(s), step, System.currentTimeMillis());
        present(s, st, t);
        if (peek(s).step == StepId.INTRO) playIntro(p);
        return t;
    }

    public boolean forceComplete(Player p) {
        PlayerSession s = session(p);
        PlayerState st = states.get(p.getUniqueId());
        if (s == null || st == null) return false;
        List<Transition> t = machine.forceComplete(data(s), System.currentTimeMillis());
        present(s, st, t);
        return !t.isEmpty();
    }

    public void reset(Player p) {
        PlayerSession s = session(p);
        PlayerState st = states.get(p.getUniqueId());
        if (s == null || st == null) return;
        cleanup(p, st);
        TutorialMachine.reset(data(s));
        st.stepChanged(System.currentTimeMillis());
    }

    public boolean showTip(Player p, String id) {
        Optional<TipDef> tip = tips.find(id);
        if (tip.isEmpty()) return false;
        tips.show(p, tip.get());
        return true;
    }

    public boolean trigger(Player p, TipTrigger trigger) {
        return tips.trigger(p, trigger);
    }

    public List<TipDef> allTips() {
        return tips.all();
    }

    public TutorialText text() {
        return text;
    }

    // ------------------------------------------------------------------ presentation

    private void present(PlayerSession s, PlayerState st, List<Transition> ts) {
        if (ts.isEmpty()) return;
        Player p = s.player();
        TutorialData d = data(s);
        StepId entered = null;
        Status finished = null;
        boolean objectiveDone = false;
        for (Transition t : ts) {
            switch (t) {
                case Transition.Started started -> listeners.forEach(l -> safe(() -> l.started(p)));
                case Transition.StepEntered e -> entered = e.step();
                case Transition.ObjectiveDone o -> objectiveDone = true;
                case Transition.StepCompleted c -> {
                    RpgActivityEvent.fire(p, Activity.TUTORIAL, c.step().id(), 1, Map.of("status", "active"));
                    listeners.forEach(l -> safe(() -> l.stepCompleted(p, c.step())));
                }
                case Transition.Finished f -> finished = f.status();
                case Transition.Progressed pr -> {
                }
            }
        }
        st.lastActivity = System.currentTimeMillis();
        rewards.claimDue(s, d);
        if (finished != null) {
            presentFinish(s, st, finished);
        } else if (entered != null) {
            presentStep(s, st, entered);
        } else if (objectiveDone) {
            p.playSound(Sound.sound(org.bukkit.Sound.ENTITY_EXPERIENCE_ORB_PICKUP, Sound.Source.MASTER, 0.4f, 1.3f));
        }
        st.barSig = Long.MIN_VALUE;
        if (finished == null && entered != null) poll(s, st);
    }

    private void presentStep(PlayerSession s, PlayerState st, StepId step) {
        Player p = s.player();
        st.stepChanged(System.currentTimeMillis());
        yard.removeConstruct(p.getUniqueId());
        if (step != StepId.INTRO && st.cinematic == null) {
            p.showTitle(Title.title(TutorialText.stepName(step), Messages.get("tutorial.title.step_sub",
                            Text.ph("pos", TutorialText.position(machine, step))),
                    Title.Times.times(Duration.ofMillis(400), Duration.ofMillis(2200), Duration.ofMillis(700))));
            p.playSound(Sound.sound(org.bukkit.Sound.BLOCK_NOTE_BLOCK_CHIME, Sound.Source.MASTER, 0.5f, 1.2f));
            p.sendMessage(Messages.get("tutorial.chat.step", Text.ph("pos", TutorialText.position(machine, step)),
                    Text.ph("step", TutorialText.stepName(step)),
                    Text.ph("button", Buttons.of("tutorial.button.review", "tutorial.button.review_hover", Buttons.sub("안내")))));
            p.sendMessage(Messages.get("tutorial.chat.hint", Text.ph("hint", TutorialText.stepHint(step))));
        }
        if (step == StepId.GROWTH) {
            p.sendMessage(Messages.get("tutorial.chat.growth_buttons",
                    Text.ph("attributes", Buttons.of("tutorial.button.attributes", "tutorial.button.attributes_hover", Buttons.sub("능력치"))),
                    Text.ph("equipment", Buttons.of("tutorial.button.equipment", "tutorial.button.equipment_hover", Buttons.sub("장비")))));
        }
        if (step == StepId.CLASS && screens != null) {
            later(10, () -> whenFree(p, st, 0, () -> {
                PlayerSession now = session(p);
                if (now != null && peek(now).step == StepId.CLASS) screens.classWelcome(p);
            }));
        }
        listeners.forEach(l -> safe(() -> l.stepEntered(p, step)));
    }

    private void presentFinish(PlayerSession s, PlayerState st, Status status) {
        Player p = s.player();
        if (st.cinematic != null) {
            st.cinematic.abort();
            st.cinematic = null;
        }
        hideGuidance(p, st);
        yard.removeConstruct(p.getUniqueId());
        saveSettings(s, set -> set.veteran = true);
        boolean done = status == Status.COMPLETED;
        if (done) {
            p.showTitle(Title.title(Messages.get("tutorial.title.complete"), Messages.get("tutorial.title.complete_sub"),
                    Title.Times.times(Duration.ofMillis(500), Duration.ofMillis(3000), Duration.ofMillis(900))));
            p.playSound(Sound.sound(org.bukkit.Sound.UI_TOAST_CHALLENGE_COMPLETE, Sound.Source.MASTER, 0.45f, 1.1f));
            HudService hud = hooks.hud();
            if (hud != null) hud.notify(p, Toast.of(Toast.Kind.ACHIEVE, Messages.get("tutorial.toast.complete")).withKey("tutorial:done"));
            Messages.send(p, "tutorial.chat.complete");
        } else {
            Messages.send(p, "tutorial.chat.skipped");
        }
        p.sendMessage(Messages.get("tutorial.chat.after", Text.ph("button",
                Buttons.of("tutorial.button.menu", "tutorial.button.menu_hover", Buttons.COMMAND))));
        RpgActivityEvent.fire(p, Activity.TUTORIAL, done ? "complete" : "skip", 1, Map.of("status", status.name().toLowerCase(java.util.Locale.ROOT)));
        listeners.forEach(l -> safe(() -> l.finished(p, status)));
    }

    private void safe(Runnable r) {
        try {
            r.run();
        } catch (RuntimeException ex) {
            plugin.getLogger().log(Level.SEVERE, "Tutorial listener failed", ex);
        }
    }

    // ------------------------------------------------------------------ state polling

    /** Completes objectives whose condition already holds (stance, points spent, accessory, quest, zone). */
    private void poll(PlayerSession s, PlayerState st) {
        TutorialData d = peek(s);
        if (d.status() != Status.ACTIVE) return;
        Player p = s.player();
        for (Objective o : machine.pending(d)) {
            if (satisfied(s, p, o)) {
                complete(p, o.id());
                return; // complete() re-polls when the step changed
            }
        }
    }

    private boolean satisfied(PlayerSession s, Player p, Objective o) {
        return switch (o.kind()) {
            case STANCE -> hooks.skills() != null && hooks.skills().isInStance(s);
            case SKILL -> {
                if (hooks.skills() == null) yield true;
                List<String> bar = hooks.skills().loadout(s);
                int slot = Integer.parseInt(o.target()) - 1;
                yield slot < 0 || slot >= bar.size() || bar.get(slot) == null || bar.get(slot).isEmpty();
            }
            case ATTRIBUTES -> s.character().peek(ProfileService.ATTRIBUTES).unspent <= 0;
            case EQUIP -> {
                ItemService items = hooks.items();
                if (items == null) yield true;
                boolean any = false;
                for (AccessorySlot slot : AccessorySlot.values()) any |= items.accessory(p, slot).isPresent();
                yield any;
            }
            case QUEST_ACCEPT -> {
                QuestService q = hooks.quests();
                if (q == null) yield true;
                QuestState state = q.state(p, o.target());
                yield state == QuestState.ACTIVE || state == QuestState.READY || state == QuestState.COMPLETED;
            }
            case DEPART -> {
                ZoneService z = hooks.zones();
                ZoneDef cur = z == null ? null : z.currentZone(p);
                yield cur != null && cfg.quest().departTypes().contains(cur.type().id());
            }
            default -> false;
        };
    }

    // ------------------------------------------------------------------ periodic work

    public void tick() {
        tick++;
        long now = System.currentTimeMillis();
        for (PlayerState st : List.copyOf(states.values())) {
            Player p = Bukkit.getPlayer(st.uuid);
            PlayerSession s = session(p);
            if (s == null || s.character().id() != st.characterId || !st.arrived) continue;
            try {
                tickPlayer(p, s, st, now);
            } catch (RuntimeException ex) {
                plugin.getLogger().log(Level.SEVERE, "Tutorial tick failed for " + p.getName(), ex);
            }
        }
        if (tick % Math.max(1, cfg.training().dummyCheckSeconds() * 20L / PERIOD) == 1) yard.maintainDummies();
        if (tick % (600 / PERIOD) == 0) {
            ZoneService zones = hooks.zones();
            int n = zones == null ? 0 : zones.anchors().size();
            if (n != anchorCount) rebuildPlan();
        }
    }

    private void tickPlayer(Player p, PlayerSession s, PlayerState st, long now) {
        TutorialData d = peek(s);
        if (d.status() != Status.ACTIVE || d.step == null) {
            hideGuidance(p, st);
            return;
        }
        if (st.cinematic != null) return;
        guidance(p, s, st, d);
        if (tick % (20 / PERIOD) == 0) poll(s, st);
        d = peek(s);
        if (d.status() != Status.ACTIVE) return;
        if (d.step == StepId.TRAINING) training(p, s, st, d, now);
        else if (yard.hasConstruct(p.getUniqueId())) yard.removeConstruct(p.getUniqueId());
        if (tick % Math.max(1, cfg.trail().intervalTicks() / PERIOD) == 0) trail(p, s, st);
        if (tick % (5000 / 50 / PERIOD) == 0) remind(p, s, st, d, now);
    }

    private void training(Player p, PlayerSession s, PlayerState st, TutorialData d, long now) {
        boolean dodgePending = machine.pending(d).stream().anyMatch(o -> o.kind() == ObjectiveKind.DODGE);
        if (!dodgePending || !inYard(p)) {
            if (yard.hasConstruct(p.getUniqueId())) yard.removeConstruct(p.getUniqueId());
            return;
        }
        if (!yard.ensureConstruct(p, now)) {
            if (!st.yardFullWarned) {
                st.yardFullWarned = true;
                Messages.send(p, "tutorial.training.yard_full");
            }
            return;
        }
        switch (yard.sample(p, now)) {
            case DODGED -> {
                p.playSound(Sound.sound(org.bukkit.Sound.ENTITY_PLAYER_ATTACK_SWEEP, Sound.Source.MASTER, 0.5f, 1.6f));
                progress(p, ObjectiveKind.DODGE, "", 1);
            }
            case STALLED -> {
                // the construct never attacked while the player stood next to it: do not hold the player here
                plugin.getLogger().fine("Tutorial: dodge construct idle for " + p.getName() + ", objective credited");
                progress(p, ObjectiveKind.DODGE, "", 1);
            }
            case HIT -> {
                if (now - st.lastDodgeHint > 8000) {
                    st.lastDodgeHint = now;
                    HudService hud = hooks.hud();
                    Component line = Messages.get("tutorial.training.dodge_hit");
                    if (hud != null) hud.notify(p, Toast.of(Toast.Kind.WARN, line).withKey("tutorial:dodge"));
                    else p.sendMessage(line);
                }
            }
            default -> {
            }
        }
    }

    private boolean inYard(Player p) {
        ZoneService z = hooks.zones();
        if (z == null) return false;
        ZoneDef cur = z.currentZone(p);
        if (cur != null && cur.id().equals(cfg.training().zone())) return true;
        Location a = z.anchor(cfg.training().anchor()).orElse(null);
        return a != null && a.getWorld() == p.getWorld() && a.distanceSquared(p.getLocation()) <= 20 * 20;
    }

    private void remind(Player p, PlayerSession s, PlayerState st, TutorialData d, long now) {
        if (!cfg.reminders().due(now, st.lastActivity, st.lastReminder, st.reminders)) return;
        if (!free(p) || s.inCombat() || !settings(s).guidance) return;
        Objective cur = machine.current(d).orElse(null);
        if (cur == null) return;
        st.lastReminder = now;
        st.reminders++;
        p.sendMessage(Messages.get("tutorial.chat.remind", Text.ph("objective", text.objective(s, machine, d, cur)),
                Text.ph("button", Buttons.of("tutorial.button.review", "tutorial.button.review_hover", Buttons.sub("안내")))));
        p.playSound(Sound.sound(org.bukkit.Sound.BLOCK_NOTE_BLOCK_PLING, Sound.Source.MASTER, 0.25f, 1.4f));
    }

    // ------------------------------------------------------------------ guidance

    private void guidance(Player p, PlayerSession s, PlayerState st, TutorialData d) {
        if (!settings(s).guidance) {
            hideGuidance(p, st);
            return;
        }
        Objective cur = machine.current(d).orElse(null);
        if (cur == null) {
            hideGuidance(p, st);
            return;
        }
        Component line = Messages.get("tutorial.bar.line", Text.ph("pos", TutorialText.position(machine, d.step)),
                Text.ph("step", TutorialText.stepName(d.step)), Text.ph("objective", text.objective(s, machine, d, cur)));
        long sig = Text.plain(line).hashCode() * 31L + machine.pending(d).size();
        if (sig != st.barSig) {
            st.barSig = sig;
            st.bar.name(line);
        }
        if (!st.barShown) {
            p.showBossBar(st.bar);
            st.barShown = true;
        }
        Location target = target(p, s, cur);
        st.target = target;
        String msig = target == null ? "" : cur.id() + "@" + target.getWorld().getName() + ":" + target.getBlockX() + "," + target.getBlockY() + "," + target.getBlockZ();
        if (!msig.equals(st.markerSig)) {
            st.markerSig = msig;
            HudService hud = hooks.hud();
            if (hud != null) {
                if (target == null) hud.removeMarker(p, MARKER);
                else hud.setMarker(p, MARKER, MarkerKind.WAYPOINT, target);
            }
        }
    }

    /** Hub bar listener: the HUD re-showed its own boss bars, so ours goes back below them. */
    public void reshowBar(Player p) {
        PlayerState st = states.get(p.getUniqueId());
        if (st == null || !st.barShown) return;
        p.hideBossBar(st.bar);
        p.showBossBar(st.bar);
    }

    private void hideGuidance(Player p, PlayerState st) {
        if (p == null) return;
        if (st.barShown) {
            p.hideBossBar(st.bar);
            st.barShown = false;
        }
        if (st.markerSig != null && !st.markerSig.isEmpty()) {
            HudService hud = hooks.hud();
            if (hud != null) hud.removeMarker(p, MARKER);
        }
        st.markerSig = null;
        st.target = null;
    }

    /** Where the current objective happens, or null for screen objectives. */
    private Location target(Player p, PlayerSession s, Objective o) {
        ZoneService zones = hooks.zones();
        return switch (o.kind()) {
            case TALK -> {
                NpcService npcs = hooks.npcs();
                Location l = npcs == null ? null : npcs.location(o.target());
                yield l == null ? null : l.clone().add(0, 1.0, 0);
            }
            case WAYSTONE -> hooks.waystones() == null ? null : hooks.waystones().core(o.target()).orElse(null);
            case DUMMY_HITS, STANCE, SKILL, DODGE -> {
                if (o.kind() == ObjectiveKind.DODGE) {
                    LivingEntity c = yard.construct(p.getUniqueId()).orElse(null);
                    if (c != null) yield c.getLocation().add(0, 1.0, 0);
                }
                if (inYard(p) && o.kind() != ObjectiveKind.DUMMY_HITS) yield null;
                if (o.kind() == ObjectiveKind.DUMMY_HITS && zones != null) yield nearest(p, zones.anchors(cfg.training().dummyPrefix()));
                yield zones == null ? null : zones.anchor(cfg.training().anchor()).orElse(null);
            }
            case QUEST_ACCEPT -> {
                QuestService q = hooks.quests();
                NpcService npcs = hooks.npcs();
                QuestDef def = q == null ? null : q.quest(o.target()).orElse(null);
                Location l = def == null || def.giver() == null || npcs == null ? null : npcs.location(def.giver());
                yield l == null ? null : l.clone().add(0, 1.0, 0);
            }
            case DEPART -> zones == null || cfg.quest().departAnchor().isEmpty() ? null : zones.anchor(cfg.quest().departAnchor()).orElse(null);
            default -> null;
        };
    }

    private static Location nearest(Player p, List<Location> list) {
        Location best = null;
        double bd = Double.MAX_VALUE;
        for (Location l : list) {
            if (l.getWorld() != p.getWorld()) continue;
            double d = l.distanceSquared(p.getLocation());
            if (d < bd) {
                bd = d;
                best = l;
            }
        }
        return best == null ? null : best.clone().add(0, 1.0, 0);
    }

    /** Client-side particles from the player towards the target: only this player sees them. */
    private void trail(Player p, PlayerSession s, PlayerState st) {
        Location target = st.target;
        if (target == null || target.getWorld() != p.getWorld() || !settings(s).guidance) return;
        Location from = p.getLocation().add(0, 0.25, 0);
        Vector dir = target.toVector().subtract(from.toVector());
        double dist = dir.length();
        TutorialConfig.Trail t = cfg.trail();
        if (dist < t.minDistance() || dist > 200) return;
        dir.multiply(1.0 / dist);
        double len = Math.min(t.length(), dist - 1.5);
        for (double k = 1.5; k <= len; k += t.spacing()) {
            Location at = from.clone().add(dir.clone().multiply(k));
            p.spawnParticle(t.particle(), at, 1, 0, 0, 0, 0);
        }
    }

    // ------------------------------------------------------------------ events (from the listener)

    void activity(RpgActivityEvent e) {
        Player p = e.player();
        switch (e.activity()) {
            case TALK -> progress(p, ObjectiveKind.TALK, e.key(), 1);
            case INTERACT -> {
                if (e.key().startsWith("waystone:")) {
                    progress(p, ObjectiveKind.WAYSTONE, e.key().substring("waystone:".length()), 1);
                    trigger(p, TipTrigger.WAYSTONE);
                }
            }
            case SKILL_CAST -> progress(p, ObjectiveKind.SKILL, e.context("slot", ""), 1);
            case REACH -> {
                if (cfg.quest().departTypes().contains(e.context("type", ""))) progress(p, ObjectiveKind.DEPART, "", 1);
            }
            case DEATH -> {
                PlayerState st = states.get(p.getUniqueId());
                if (st != null) st.deathTipPending = true;
            }
            default -> {
            }
        }
    }

    void dummyHit(Player attacker) {
        progress(attacker, ObjectiveKind.DUMMY_HITS, "", 1);
    }

    UUID constructOwner(UUID entity) {
        return yard.ownerOf(entity);
    }

    /** The construct took a hit that would have dropped it: it mends to full next tick (told once per step). */
    void mendConstruct(LivingEntity entity, UUID owner, Player attacker) {
        later(1, () -> {
            if (!entity.isValid() || yard.ownerOf(entity.getUniqueId()) == null) return;
            var combat = hooks.combat();
            var c = combat == null ? null : combat.resolve(entity);
            if (c == null || c.health() <= 0) return;
            c.setHealth(c.maxHealth());
            entity.getWorld().playSound(entity.getLocation(), org.bukkit.Sound.BLOCK_GRASS_PLACE, 0.8f, 0.7f);
        });
        Player p = attacker != null ? attacker : Bukkit.getPlayer(owner);
        PlayerState st = p == null ? null : states.get(p.getUniqueId());
        if (st != null && !st.mendTold) {
            st.mendTold = true;
            Messages.send(p, "tutorial.training.construct_mends");
        }
    }

    void constructHit(Entity attacker, UUID target, String skill) {
        yard.onHit(attacker, target, skill, System.currentTimeMillis());
    }

    void zoneEntered(Player p, ZoneDef zone) {
        PlayerState st = states.get(p.getUniqueId());
        PlayerSession s = session(p);
        if (st == null || s == null) return;
        TutorialData d = peek(s);
        if (d.status() != Status.ACTIVE || d.step == null || d.step == StepId.QUEST || zone.type() == ZoneType.SAFE_TOWN
                || zone.type() == ZoneType.DUNGEON_ENTRY || st.leftTownWarned || !settings(s).guidance) return;
        st.leftTownWarned = true;
        p.sendMessage(Messages.get("tutorial.chat.left_town", Text.ph("button",
                Buttons.of("tutorial.button.review", "tutorial.button.review_hover", Buttons.sub("안내")))));
    }

    void inventoryClicked(Player p) {
        PlayerState st = states.get(p.getUniqueId());
        if (st != null) st.inventoryClicked = true;
    }

    void inventoryClosed(Player p) {
        PlayerState st = states.get(p.getUniqueId());
        if (st == null || !st.inventoryClicked) return;
        st.inventoryClicked = false;
        trigger(p, TipTrigger.INVENTORY);
    }

    void respawned(Player p) {
        PlayerState st = states.get(p.getUniqueId());
        if (st == null || !st.deathTipPending) return;
        st.deathTipPending = false;
        later(60, () -> {
            if (p.isOnline()) trigger(p, TipTrigger.DEATH);
        });
    }

    boolean knows(Player p) {
        return states.containsKey(p.getUniqueId());
    }
}
