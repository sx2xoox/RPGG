package gg.resona.dungeon.run;

import gg.resona.ResonaPlugin;
import gg.resona.combat.CombatService;
import gg.resona.combat.Combatant;
import gg.resona.combat.DamageRequest;
import gg.resona.combat.DamageType;
import gg.resona.combat.Element;
import gg.resona.core.content.ContentRegistry;
import gg.resona.core.economy.WalletService;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.dungeon.RiftConfig;
import gg.resona.dungeon.api.RiftPartyHook;
import gg.resona.dungeon.build.BuildPlan;
import gg.resona.dungeon.build.RiftBuilder;
import gg.resona.dungeon.build.RoomFeatures;
import gg.resona.dungeon.content.ModifierDef;
import gg.resona.dungeon.content.ThemeDef;
import gg.resona.dungeon.data.LeaderboardRepo;
import gg.resona.dungeon.data.RiftProgress;
import gg.resona.dungeon.layout.LayoutGenerator;
import gg.resona.dungeon.layout.RiftLayout;
import gg.resona.dungeon.logic.KeystoneRules;
import gg.resona.dungeon.logic.ModifierPicker;
import gg.resona.dungeon.logic.RiftScaling;
import gg.resona.dungeon.logic.RiftSeason;
import gg.resona.dungeon.logic.SlotAllocator;
import gg.resona.dungeon.logic.WavePlanner;
import gg.resona.dungeon.world.BlockWriter;
import gg.resona.dungeon.world.InstanceWorld;
import gg.resona.hud.HudService;
import gg.resona.hud.MarkerKind;
import gg.resona.hud.Toast;
import gg.resona.item.ItemService;
import gg.resona.mob.MobService;
import gg.resona.profile.DataKey;
import gg.resona.profile.PlayerSession;
import gg.resona.profile.ProfileService;
import gg.resona.profile.VanillaState;
import gg.resona.zone.ZoneService;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.SplittableRandom;
import java.util.UUID;
import java.util.function.IntUnaryOperator;

/**
 * Owns every rift instance: opening (validation, slot, background layout), the shared tick, kill and member routing,
 * and cleanup. Main thread.
 */
public final class RiftManager {

    public static final DataKey<RiftProgress> PROGRESS = DataKey.character("dungeon.progress", RiftProgress.class, RiftProgress::new);

    /**
     * A tracked enemy: which run and room it belongs to and what it is worth. {@code loot} is false for guardian phase
     * adds, which come back every time the guardian is pulled again and must not be farmable.
     */
    record MobRef(RiftRun run, int room, WavePlanner.SpawnEntry entry, boolean loot) {
    }

    /** Outcome of an open attempt for the gate menu. */
    public enum OpenResult { OPENED, REFUSED }

    private final ResonaPlugin plugin;
    private final ContentRegistry<ThemeDef> themes;
    private final ContentRegistry<ModifierDef> modifierDefs;
    private final InstanceWorld instance;
    private final LeaderboardRepo repo;
    private RiftConfig config;
    private BlockWriter writer;
    private SlotAllocator slots;
    private final RiftRewards rewards;
    private final FightRecords records;
    /** Explicit hook from {@link gg.resona.dungeon.RiftService#partyHook}; null = social's PartyService, else solo. */
    private RiftPartyHook partyOverride;

    private final Map<Long, RiftRun> runs = new LinkedHashMap<>();
    private final Map<UUID, RiftRun> byMember = new HashMap<>();
    private final Map<UUID, MobRef> mobs = new HashMap<>();
    private final Map<Long, IntUnaryOperator> pendingKeystone = new HashMap<>();
    private final Map<String, BlockData> blockCache = new HashMap<>();
    private final Map<String, Optional<Particle>> particleCache = new HashMap<>();
    private long nextId = 1;
    private int lastSeason = -1;
    private List<String> weekly = List.of();
    private int weeklySeason = -1;

    public RiftManager(ResonaPlugin plugin, RiftConfig config, ContentRegistry<ThemeDef> themes,
                       ContentRegistry<ModifierDef> modifiers, InstanceWorld instance, LeaderboardRepo repo) {
        this.plugin = plugin;
        this.config = config;
        this.themes = themes;
        this.modifierDefs = modifiers;
        this.instance = instance;
        this.repo = repo;
        this.writer = new BlockWriter(plugin, config.buildBlocksPerTick(), config.clearBlocksPerTick());
        this.slots = new SlotAllocator(config.maxInstances());
        this.rewards = new RiftRewards(this);
        this.records = new FightRecords(this);
    }

    // ------------------------------------------------------------------ accessors

    public ResonaPlugin plugin() {
        return plugin;
    }

    public RiftConfig config() {
        return config;
    }

    /** Applies a reloaded config. Capacity changes take effect once every instance has closed. */
    public void config(RiftConfig c) {
        this.config = c;
        writer.budgets(c.buildBlocksPerTick(), c.clearBlocksPerTick());
        applyCapacity();
        repo.cacheSeconds(c.cacheSeconds());
        weeklySeason = -1;
    }

    /**
     * Resizes the slot grid once nothing holds a slot. A run closed while its layout or blocks were still being made
     * keeps its slot ACTIVE until that callback releases it, so the check is on slot states, not on {@link #runs}.
     */
    private void applyCapacity() {
        if (slots.capacity() == config.maxInstances()) return;
        if (!runs.isEmpty() || slots.count(SlotAllocator.State.FREE) != slots.capacity()) return;
        slots = new SlotAllocator(config.maxInstances());
    }

    BlockWriter writer() {
        return writer;
    }

    RiftRewards rewards() {
        return rewards;
    }

    public FightRecords records() {
        return records;
    }

    public LeaderboardRepo repo() {
        return repo;
    }

    public World world() {
        return instance.world();
    }

    MobService mobs() {
        return plugin.services().get(MobService.class);
    }

    CombatService combat() {
        return plugin.services().get(CombatService.class);
    }

    @Nullable
    ItemService items() {
        return plugin.services().find(ItemService.class).orElse(null);
    }

    @Nullable
    WalletService wallet() {
        return plugin.services().find(WalletService.class).orElse(null);
    }

    @Nullable
    HudService hud() {
        return plugin.services().find(HudService.class).orElse(null);
    }

    /** Display name of a class id (MiniMessage-free plain name), the id itself when unknown. */
    public String className(String classId) {
        return plugin.services().find(gg.resona.clazz.ClassService.class).flatMap(c -> c.find(classId))
                .map(gg.resona.clazz.model.ClassDef::name).orElse(classId);
    }

    public Collection<ThemeDef> themes() {
        return themes.all();
    }

    public Optional<ThemeDef> theme(String id) {
        return themes.find(id);
    }

    public Map<String, ModifierDef> modifierDefs() {
        return modifierDefs.asMap();
    }

    public RiftPartyHook partyHook() {
        if (partyOverride != null) return partyOverride;
        gg.resona.social.PartyService parties = plugin.services().find(gg.resona.social.PartyService.class).orElse(null);
        if (parties == null) return RiftPartyHook.SOLO;
        return new RiftPartyHook() {
            @Override
            public Collection<Player> members(Player player) {
                return parties.onlineMembers(player);
            }

            @Override
            public boolean canOpen(Player player) {
                return parties.party(player).map(p -> p.isLeader(player.getUniqueId())).orElse(true);
            }
        };
    }

    public void partyHook(@Nullable RiftPartyHook hook) {
        this.partyOverride = hook;
    }

    public SlotAllocator slots() {
        return slots;
    }

    public Collection<RiftRun> runs() {
        return List.copyOf(runs.values());
    }

    public Optional<RiftRun> run(long id) {
        return Optional.ofNullable(runs.get(id));
    }

    public Optional<gg.resona.dungeon.api.RiftRunView> view(Player p) {
        RiftRun r = runOf(p);
        return r == null ? Optional.empty() : Optional.of(r.view());
    }

    public List<gg.resona.dungeon.api.RiftRunView> views() {
        List<gg.resona.dungeon.api.RiftRunView> out = new ArrayList<>();
        for (RiftRun r : runs.values()) out.add(r.view());
        return out;
    }

    /** Asks the player to leave their run (forfeit while it is running). */
    public void confirmLeave(Player p) {
        RiftRun run = runOf(p);
        RunMember m = run == null ? null : run.members.get(p.getUniqueId());
        if (m == null || !m.present) {
            Messages.send(p, "dungeon.cmd.not_in_rift");
            return;
        }
        boolean done = run.state == RiftRun.State.COMPLETE || run.state == RiftRun.State.FAILED;
        boolean opener = run.opener.equals(p.getUniqueId());
        gg.resona.ui.screen.ConfirmScreen.builder(p).frame(gg.resona.ui.screen.Screen.Frame.INVENTORY)
                .title(Messages.get("dungeon.exit.title"))
                .heading(Messages.get(done ? "dungeon.exit.heading_done" : "dungeon.exit.heading"))
                .body(Messages.get(done ? "dungeon.exit.body_done" : opener ? "dungeon.exit.body_opener" : "dungeon.exit.body"))
                .note(Messages.get("dungeon.exit.note"))
                .confirm(Messages.get("dungeon.exit.confirm"), done ? gg.resona.ui.screen.Art.Style.PRIMARY : gg.resona.ui.screen.Art.Style.DANGER,
                        pl -> {
                            RunMember mm = run.members.get(pl.getUniqueId());
                            if (mm != null && mm.present && runOf(pl) == run) run.forfeit(mm, true);
                        })
                .cancel(Messages.get("dungeon.exit.cancel"), pl -> {
                })
                .build().show();
    }

    /** Admin: ends a run without rewards. */
    public boolean end(long id) {
        RiftRun r = runs.get(id);
        if (r == null) return false;
        r.broadcast("dungeon.run.ended_by_admin");
        r.fail(false);
        r.close();
        return true;
    }

    /** Status line for a member: theme, tier, clock, meter. */
    public void sendStatus(Player p) {
        RiftRun r = runOf(p);
        if (r == null) {
            Messages.send(p, "dungeon.cmd.not_in_rift");
            return;
        }
        long el = r.elapsed(System.currentTimeMillis());
        Messages.send(p, "dungeon.cmd.status", Text.ph("theme", r.themeName()), Text.ph("tier", r.tier),
                Text.ph("time", RiftRun.clock(el)), Text.ph("limit", RiftRun.clock(r.limitMillis)), Text.ph("meter", r.meterPercent()),
                Text.ph("modifiers", r.modifierNames()), Text.ph("members", r.presentCount()));
    }

    /** Admin listing line per run. */
    public List<String> describeRuns() {
        List<String> out = new ArrayList<>();
        long now = System.currentTimeMillis();
        for (RiftRun r : runs.values()) {
            out.add("#" + r.id + " " + r.theme.id() + " +" + r.tier + " " + r.state + " slot " + r.slot + " members " + r.presentCount()
                    + " " + RiftRun.clock(r.elapsed(now)) + "/" + RiftRun.clock(r.limitMillis) + " meter " + r.meterPercent() + "%"
                    + (r.built ? "" : " (building)"));
        }
        return out;
    }

    /** Admin: room list of the player's run (index, type, phase, size). Empty when not in a built run. */
    public List<String> describeRooms(Player p) {
        RiftRun r = runOf(p);
        return r == null ? List.of() : r.describeRooms();
    }

    /** Admin: teleports a member of a running rift to a room's viewpoint (inspection, screenshots). */
    public boolean gotoRoom(Player p, int index) {
        RiftRun r = runOf(p);
        if (r == null || r.state == RiftRun.State.PREPARING || r.state == RiftRun.State.CLOSED) return false;
        Location at = r.viewpoint(index);
        if (at == null) return false;
        p.teleportAsync(at);
        return true;
    }

    // ------------------------------------------------------------------ season and modifiers

    public RiftSeason season() {
        return RiftSeason.at(System.currentTimeMillis(), config.seasonZone(), config.seasonDay(), config.seasonTime());
    }

    /** This week's modifier ids. */
    public List<String> weeklyModifiers() {
        RiftSeason s = season();
        if (s.index() != weeklySeason) {
            weekly = ModifierPicker.pick(modifierDefs.asMap(), s.index(), config.modifierSalt(), config.modifierCount(),
                    config.forcedModifiers());
            weeklySeason = s.index();
        }
        return weekly;
    }

    public List<ModifierDef> weeklyModifierDefs() {
        List<ModifierDef> out = new ArrayList<>();
        for (String id : weeklyModifiers()) modifierDefs.find(id).ifPresent(out::add);
        return out;
    }

    /** Content reloaded: themes or modifiers may have changed. */
    public void contentReloaded() {
        weeklySeason = -1;
        blockCache.clear();
    }

    /** Every minute: stores the season row and announces a new season. */
    public void seasonCheck() {
        RiftSeason s = season();
        if (s.index() == lastSeason) return;
        boolean rollover = lastSeason >= 0;
        lastSeason = s.index();
        weeklySeason = -1;
        repo.ensureSeason(s.index(), s.startMillis(), s.endMillis(), String.join(",", weeklyModifiers()))
                .whenComplete((v, err) -> {
                    if (err != null) plugin.getLogger().log(java.util.logging.Level.WARNING, "Could not store rift season " + s.index(), err);
                });
        if (rollover) {
            Component mods = Component.empty();
            List<ModifierDef> defs = weeklyModifierDefs();
            for (int i = 0; i < defs.size(); i++) {
                if (i > 0) mods = mods.append(Messages.get("dungeon.modifier.separator"));
                mods = mods.append(Text.mm(defs.get(i).name()).color(Text.color(defs.get(i).color())));
            }
            for (Player p : Bukkit.getOnlinePlayers()) {
                Messages.send(p, "dungeon.season.new", Text.ph("season", s.index()), Text.ph("modifiers", mods));
            }
        }
    }

    // ------------------------------------------------------------------ progress

    public RiftProgress progress(PlayerSession s) {
        return s.character().get(PROGRESS);
    }

    public RiftProgress peekProgress(PlayerSession s) {
        return s.character().peek(PROGRESS);
    }

    public int keystone(PlayerSession s) {
        return s.hasCharacter() ? Math.max(KeystoneRules.MIN, s.character().peek(PROGRESS).keystone) : KeystoneRules.MIN;
    }

    /** Changes a member's keystone now, or when their character next loads. */
    void adjustKeystone(RunMember m, IntUnaryOperator fn) {
        Player p = Bukkit.getPlayer(m.uuid);
        PlayerSession s = p == null ? null : plugin.sessions().active(p);
        if (s != null && s.hasCharacter() && s.character().id() == m.characterId) {
            RiftProgress pr = progress(s);
            int before = pr.keystone;
            pr.keystone = Math.clamp(fn.applyAsInt(Math.max(1, pr.keystone)), KeystoneRules.MIN, config.keystoneCap());
            if (pr.keystone < before) Messages.send(p, "dungeon.keystone.lowered", Text.ph("from", before), Text.ph("to", pr.keystone));
            return;
        }
        pendingKeystone.merge(m.characterId, fn, (a, b) -> k -> b.applyAsInt(a.applyAsInt(k)));
    }

    /** Applies keystone changes queued while the character was offline. */
    public void applyPending(PlayerSession s) {
        IntUnaryOperator fn = pendingKeystone.remove(s.character().id());
        if (fn == null) return;
        RiftProgress pr = progress(s);
        int before = pr.keystone;
        pr.keystone = Math.clamp(fn.applyAsInt(Math.max(1, pr.keystone)), KeystoneRules.MIN, config.keystoneCap());
        if (pr.keystone < before) Messages.send(s.player(), "dungeon.keystone.lowered", Text.ph("from", before), Text.ph("to", pr.keystone));
    }

    /** Admin override. */
    public void setKeystone(PlayerSession s, int value) {
        progress(s).keystone = Math.clamp(value, KeystoneRules.MIN, config.keystoneCap());
    }

    // ------------------------------------------------------------------ membership

    public @Nullable RiftRun runOf(Player p) {
        return byMember.get(p.getUniqueId());
    }

    public boolean busy(Player p) {
        return byMember.containsKey(p.getUniqueId());
    }

    @Nullable
    RunMember member(Player p) {
        RiftRun r = runOf(p);
        return r == null ? null : r.members.get(p.getUniqueId());
    }

    void release(UUID player, RiftRun run) {
        if (byMember.remove(player, run)) records.hideLive(Bukkit.getPlayer(player));
    }

    /** Character reconnecting within the grace window: returns them to the start room. */
    public void onCharacterLoad(PlayerSession s) {
        applyPending(s);
        Player p = s.player();
        RiftRun run = byMember.get(p.getUniqueId());
        if (run == null) return;
        RunMember m = run.members.get(p.getUniqueId());
        if (m == null) return;
        if (m.characterId != s.character().id()) {
            // came back on another character: the rift character forfeits
            run.forfeit(m, false);
            return;
        }
        if (!m.present || m.online) return;
        if (run.state != RiftRun.State.RUNNING) {
            // back after the run ended (or while it is closing): the login put them at the gate, nothing to rejoin
            m.present = false;
            release(p.getUniqueId(), run);
            return;
        }
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (p.isOnline() && run.state == RiftRun.State.RUNNING && m.present && !m.online) run.onRejoin(p, m);
        }, 10L);
    }

    // ------------------------------------------------------------------ opening

    /**
     * Opens a rift for the opener's party. Sends the reason to the opener on refusal.
     *
     * @param themeId theme id, or null/"" for a random theme
     * @param bypass  admin start: no gate distance check, any tier
     */
    public OpenResult open(Player opener, @Nullable String themeId, int tier, boolean bypass) {
        PlayerSession os = plugin.sessions().active(opener);
        if (os == null || !os.hasCharacter()) {
            Messages.send(opener, "dungeon.gate.no_character");
            return OpenResult.REFUSED;
        }
        if (busy(opener)) {
            Messages.send(opener, "dungeon.gate.busy");
            return OpenResult.REFUSED;
        }
        World world = instance.world();
        if (world == null) {
            Messages.send(opener, "dungeon.gate.unavailable");
            return OpenResult.REFUSED;
        }
        if (!bypass && !KeystoneRules.selectable(tier, keystone(os), config.keystoneCap())) {
            Messages.send(opener, "dungeon.gate.tier_locked", Text.ph("keystone", keystone(os)));
            return OpenResult.REFUSED;
        }
        if (!bypass) {
            Location g = gateLocation().orElse(null);
            double r = Math.max(config.gateRadius(), config.commandRadius());
            if (g != null && (g.getWorld() != opener.getWorld() || g.distanceSquared(opener.getLocation()) > r * r)) {
                Messages.send(opener, "dungeon.cmd.too_far");
                return OpenResult.REFUSED;
            }
        }
        RiftPartyHook party = partyHook();
        if (!bypass && !party.canOpen(opener)) {
            Messages.send(opener, "dungeon.gate.not_leader");
            return OpenResult.REFUSED;
        }
        ThemeDef theme = pickTheme(themeId);
        if (theme == null) {
            Messages.send(opener, "dungeon.gate.no_theme");
            return OpenResult.REFUSED;
        }
        List<Player> group = new ArrayList<>();
        for (Player p : party.members(opener)) if (p != null && p.isOnline() && !group.contains(p)) group.add(p);
        group.remove(opener);
        group.addFirst(opener);
        if (group.size() > 5) {
            Messages.send(opener, "dungeon.gate.too_many");
            return OpenResult.REFUSED;
        }
        double r2 = config.gateRadius() * config.gateRadius();
        for (Player p : group) {
            PlayerSession s = plugin.sessions().active(p);
            if (s == null || !s.hasCharacter() || p.isDead()) {
                Messages.send(opener, "dungeon.gate.member_unready", Text.ph("name", p.getName()));
                return OpenResult.REFUSED;
            }
            if (busy(p)) {
                Messages.send(opener, "dungeon.gate.member_busy", Text.ph("name", p.getName()));
                return OpenResult.REFUSED;
            }
            if (p != opener && (p.getWorld() != opener.getWorld() || p.getLocation().distanceSquared(opener.getLocation()) > r2)) {
                Messages.send(opener, "dungeon.gate.member_far", Text.ph("name", p.getName()), Text.ph("radius", (int) config.gateRadius()));
                return OpenResult.REFUSED;
            }
        }
        OptionalInt slot = slots.acquire();
        if (slot.isEmpty()) {
            Messages.send(opener, "dungeon.gate.full");
            return OpenResult.REFUSED;
        }
        int maxLevel = 1;
        for (Player p : group) maxLevel = Math.max(maxLevel, plugin.sessions().active(p).level());
        long id = nextId++;
        long seed = new SplittableRandom(System.nanoTime() ^ (id * 0x9E3779B97F4A7C15L)).nextLong();
        int[] origin = SlotAllocator.origin(slot.getAsInt(), config.spacing(), config.perRow());
        List<ModifierDef> mods = weeklyModifierDefs();
        // the party gathers around the opener; everyone returns to where they stood (the gate when that is not possible)
        Location gate = opener.getLocation();
        Location anchor = gateLocation().filter(l -> l.getWorld() != null && plugin.isPersistentWorld(l.getWorld()))
                .orElse(plugin.spawnLocation());
        // x/z are the slot centre; layoutReady shifts them once the layout bounds are known
        RiftRun run = new RiftRun(this, id, theme, tier, mods, seed, slot.getAsInt(), world, origin[0], config.baseY(), origin[1],
                opener.getUniqueId(), RiftScaling.mobLevel(maxLevel));
        for (Player p : group) {
            PlayerSession s = plugin.sessions().active(p);
            Location back = plugin.isPersistentWorld(p.getWorld()) ? p.getLocation() : anchor;
            RunMember m = new RunMember(p.getUniqueId(), s.character().id(), p.getName(), s.classId(), s.level(), p == opener,
                    keystone(s), back);
            m.active(System.currentTimeMillis());
            run.members.put(p.getUniqueId(), m);
            byMember.put(p.getUniqueId(), run);
        }
        run.countdown = bypass ? 0 : config.countdownSeconds();
        runs.put(id, run);
        progress(os).lastTheme = themeId == null ? "" : themeId;
        for (Player p : group) {
            Messages.send(p, "dungeon.gate.opened", Text.ph("name", opener.getName()), Text.ph("theme", run.themeName()),
                    Text.ph("tier", tier), Text.ph("seconds", config.countdownSeconds()));
        }
        generate(run, gate);
        return OpenResult.OPENED;
    }

    private @Nullable ThemeDef pickTheme(@Nullable String id) {
        if (id != null && !id.isEmpty()) return themes.find(id).orElse(null);
        List<ThemeDef> list = new ArrayList<>(themes.all());
        int total = 0;
        for (ThemeDef t : list) total += Math.max(0, t.weight());
        if (total <= 0) return list.isEmpty() ? null : list.getFirst();
        int r = new SplittableRandom(System.nanoTime()).nextInt(total);
        for (ThemeDef t : list) {
            r -= Math.max(0, t.weight());
            if (r < 0) return t;
        }
        return list.getLast();
    }

    /** Opens the gate menu (gate NPC, veil, command). */
    public void openGate(Player p) {
        openGate(p, null);
    }

    /** {@link #openGate(Player)} with a back button (null = close button) at slot 45. */
    public void openGate(Player p, Runnable back) {
        PlayerSession s = plugin.sessions().active(p);
        if (s == null || !s.hasCharacter()) {
            Messages.send(p, "dungeon.gate.no_character");
            return;
        }
        if (busy(p)) {
            Messages.send(p, "dungeon.gate.busy");
            return;
        }
        new gg.resona.dungeon.ui.RiftGateMenu(p, s, this, back).open();
    }

    public Optional<Location> gateLocation() {
        return plugin.services().find(ZoneService.class).flatMap(z -> z.anchor("rift_gate"));
    }

    /** Layout and blocks are computed off the main thread; the plan is pure data. */
    private void generate(RiftRun run, Location gate) {
        ThemeDef theme = run.theme;
        RiftConfig c = config;
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            RiftLayout layout;
            List<RoomFeatures> features;
            BuildPlan plan = new BuildPlan();
            try {
                layout = LayoutGenerator.generate(run.seed, c.layout());
                features = RiftBuilder.build(layout, theme.style(), plan);
                plan.seal();
            } catch (RuntimeException e) {
                plugin.getLogger().log(java.util.logging.Level.SEVERE, "Rift layout generation failed", e);
                Bukkit.getScheduler().runTask(plugin, () -> {
                    run.buildFailed = true;
                    if (run.state == RiftRun.State.CLOSED) {
                        if (!run.clearing) {
                            run.clearing = true;
                            slots.release(run.slot);
                        }
                        return;
                    }
                    run.broadcast("dungeon.gate.build_failed");
                    run.fail(false);
                });
                return;
            }
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (run.state == RiftRun.State.CLOSED) {
                    if (!run.clearing) {
                        run.clearing = true;
                        slots.release(run.slot);
                    }
                    return;
                }
                run.layoutReady(layout, features, plan);
            });
        });
        // countdown seconds are driven by the shared tick (see tick)
        run.gate = gate;
    }

    // ------------------------------------------------------------------ ticking

    /** Every tick: block writer. Every 5 ticks: runs. Every 20 ticks: countdowns. */
    public void tick(long tick) {
        writer.tick();
        if (tick % 5 != 0) return;
        if (tick % 100 == 0) applyCapacity();
        long now = System.currentTimeMillis();
        for (RiftRun run : List.copyOf(runs.values())) {
            try {
                if (run.state == RiftRun.State.PREPARING) {
                    if (tick % 20 == 0) run.countdownSecond(run.gate);
                } else {
                    run.tick(now);
                }
            } catch (RuntimeException e) {
                plugin.getLogger().log(java.util.logging.Level.SEVERE, "Rift " + run.id + " tick failed; closing it", e);
                run.fail(false);
                run.close();
            }
        }
    }

    // ------------------------------------------------------------------ mobs

    void trackMob(UUID entity, MobRef ref) {
        mobs.put(entity, ref);
    }

    @Nullable
    MobRef forgetMob(UUID entity) {
        return mobs.remove(entity);
    }

    /** Whether the entity is an enemy of a running rift (tracked, or a tagged split/summon). */
    public boolean isRiftMob(Entity e) {
        if (mobs.containsKey(e.getUniqueId())) return true;
        return mobs().mob(e).map(v -> v.tag() != null && v.tag().startsWith("rift:")).orElse(false);
    }

    /** Damage-taken multiplier of a rift enemy (강철 피부), 1 when none. */
    public double damageTakenMultiplier(Entity e) {
        MobRef ref = mobs.get(e.getUniqueId());
        if (ref != null) return ref.run().takenMult;
        String tag = mobs().mob(e).map(v -> v.tag()).orElse(null);
        if (tag == null || !tag.startsWith("rift:")) return 1;
        try {
            RiftRun run = runs.get(Long.parseLong(tag.substring(5)));
            return run == null ? 1 : run.takenMult;
        } catch (NumberFormatException ex) {
            return 1;
        }
    }

    /** A tracked enemy or a guardian died (combat kill or any other death). Second calls are no-ops. */
    public void onKill(UUID victim, Location where, Collection<UUID> contributors) {
        MobRef ref = mobs.remove(victim);
        if (ref == null) {
            for (RiftRun run : runs.values()) {
                if (victim.equals(run.guardian) && run.state == RiftRun.State.RUNNING) {
                    run.onGuardianKilled();
                    return;
                }
            }
            return;
        }
        RiftRun run = ref.run();
        if (run.state != RiftRun.State.RUNNING) return;
        run.onKill(victim, ref, where, contributors);
    }

    // ------------------------------------------------------------------ helpers used by runs

    BlockData blockData(String s) {
        return blockCache.computeIfAbsent(s, k -> {
            try {
                return Bukkit.createBlockData(k);
            } catch (IllegalArgumentException e) {
                plugin.getLogger().warning("Invalid rift block '" + k + "'");
                return Material.STONE.createBlockData();
            }
        });
    }

    @Nullable
    Particle ambient(String name) {
        return particleCache.computeIfAbsent(name, n -> {
            try {
                Particle p = Particle.valueOf(n);
                return p.getDataType() == Void.class ? Optional.of(p) : Optional.empty();
            } catch (IllegalArgumentException e) {
                return Optional.empty();
            }
        }).orElse(null);
    }

    void markReturn(Player p, Location to) {
        PlayerSession s = plugin.sessions().active(p);
        if (s == null || !s.hasCharacter() || to == null || to.getWorld() == null) return;
        VanillaState vs = s.character().get(ProfileService.VANILLA);
        vs.world = to.getWorld().getName();
        vs.x = to.getX();
        vs.y = to.getY();
        vs.z = to.getZ();
        vs.yaw = to.getYaw();
        vs.pitch = to.getPitch();
        vs.hasLocation = true;
    }

    /** Start-room respawn for members of a rift that is underway, else null. */
    public @Nullable Location respawnPoint(Player p) {
        RiftRun run = runOf(p);
        if (run == null || run.layout == null || run.state == RiftRun.State.PREPARING || run.state == RiftRun.State.CLOSED) return null;
        RunMember m = run.members.get(p.getUniqueId());
        if (m == null || !m.present) return null;
        return run.respawnPoint(m.index);
    }

    /**
     * HUD listener: the HUD just (re)showed its own boss-bar lines (respawn, mode change), so the rift timer bar is
     * shown again to stay below them.
     */
    public void reshowBar(Player p) {
        RiftRun run = runOf(p);
        if (run == null || run.bar == null || run.state == RiftRun.State.PREPARING || run.state == RiftRun.State.CLOSED) return;
        RunMember m = run.members.get(p.getUniqueId());
        if (m == null || !m.present || !m.online || p.getWorld() != run.world) return;
        p.hideBossBar(run.bar);
        p.showBossBar(run.bar);
    }

    /**
     * A player arrived in the instance world. Members (entering, rejoining, admin room hops) stay; anyone else without
     * the admin permission is sent to the spawn, since an instance belongs to its party alone.
     */
    public void arrivedInInstance(Player p) {
        RiftRun run = runOf(p);
        if (run != null) return;
        if (p.hasPermission("resona.admin")) return;
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!p.isOnline() || p.getWorld() != instance.world() || runOf(p) != null) return;
            Messages.send(p, "dungeon.run.not_member");
            p.teleportAsync(plugin.spawnLocation());
        });
    }

    public void sweepRecords() {
        records.sweep();
    }

    void statsDirty(Player p) {
        PlayerSession s = plugin.sessions().active(p);
        if (s != null) plugin.stats().markDirty(s);
    }

    /** Healing multiplier for the player's stats (저주받은 회복), 1 outside rifts. */
    public double healingMultiplier(Player p) {
        RiftRun run = runOf(p);
        if (run == null || run.state != RiftRun.State.RUNNING) return 1;
        RunMember m = run.members.get(p.getUniqueId());
        if (m == null || !m.present || p.getWorld() != run.world) return 1;
        return run.healingMult;
    }

    void toast(Player p, Toast.Kind kind, Component text, String key) {
        HudService h = hud();
        if (h != null) h.notify(p, Toast.of(kind, text).withKey(key));
        else p.sendActionBar(text);
    }

    void markerBoss(RiftRun run, Location at) {
        HudService h = hud();
        if (h == null) return;
        for (Player p : run.online()) h.setMarker(p, "rift.guardian", MarkerKind.DANGER, at);
    }

    void clearMarkers(Player p) {
        HudService h = hud();
        if (h != null) h.removeMarkers(p, "rift.");
    }

    /** Personal ground loot owned by {@code p}; higher tiers roll rarer gear. */
    void dropLoot(String table, Player p, Location at, int itemLevel, int tier) {
        ItemService items = items();
        if (items == null || !items.hasLootTable(table)) return;
        items.dropLoot(p, at, items.roll(table, lootContext(items, p, itemLevel, tier)));
    }

    static gg.resona.item.loot.LootContext lootContext(ItemService items, Player p, int itemLevel, int tier) {
        gg.resona.item.loot.LootContext base = items.lootContext(p, itemLevel);
        return new gg.resona.item.loot.LootContext(itemLevel, base.itemFind() + RiftScaling.itemFindBonus(tier), base.classId(),
                base.rng());
    }

    /** Fire-zone damage: a share of max health as fire, mitigated by fire resistance. */
    void burn(Player p, double fraction) {
        CombatService c = combat();
        Combatant target = c.player(p);
        if (target == null) return;
        c.deal(DamageRequest.builder(null, target).type(DamageType.ENVIRONMENT).element(Element.FIRE)
                .flat(target.maxHealth() * fraction).environmentCause("fire").noThorns(true).noLifeSteal(true).build());
    }

    /** Wrong lever: a jolt of 4% max health. */
    void sting(Player p) {
        CombatService c = combat();
        Combatant target = c.player(p);
        if (target == null) return;
        c.deal(DamageRequest.builder(null, target).type(DamageType.ENVIRONMENT).element(Element.LIGHTNING)
                .flat(target.maxHealth() * 0.04).environmentCause("lightning").noThorns(true).noLifeSteal(true).build());
    }

    // ------------------------------------------------------------------ closing

    /** Called when a run closes, and again by the build callback if it closed mid-build. Clears once. */
    void closed(RiftRun run) {
        runs.remove(run.id);
        for (RunMember m : run.members.values()) byMember.remove(m.uuid, run);
        if (run.clearing) return;
        if (run.layout == null && !run.buildFailed) return; // layout still generating: its callback releases the slot
        if (run.buildFailed) {
            run.clearing = true;
            slots.release(run.slot);
            return;
        }
        if (!run.built) return; // build still running: its callback calls closed() again
        run.clearing = true;
        mobs().despawnTagged(run.tag);
        mobs.values().removeIf(ref -> ref.run() == run);
        World w = run.world;
        if (Bukkit.getWorld(w.getUID()) != null) {
            for (Entity e : w.getEntities()) {
                if (e instanceof Player || !run.contains(e.getLocation())) continue;
                if (mobs().isCustom(e)) mobs().despawn(e);
                else e.remove();
            }
        }
        slots.startCleaning(run.slot);
        writer.clear(w, run.positions, run.dynamicCells, run.ox, run.oy, run.oz, run.tickets, () -> slots.release(run.slot));
    }

    /** Server stop: everyone out synchronously, chunks released, nothing saved. */
    public void shutdown() {
        for (RiftRun run : List.copyOf(runs.values())) {
            try {
                run.shutdown();
            } catch (RuntimeException e) {
                plugin.getLogger().log(java.util.logging.Level.WARNING, "Rift " + run.id + " shutdown failed", e);
            }
            mobs().despawnTagged(run.tag);
        }
        runs.clear();
        byMember.clear();
        mobs.clear();
        writer.shutdown();
        World w = instance.world();
        if (w != null) {
            for (Player p : w.getPlayers()) p.teleport(plugin.spawnLocation());
            for (Entity e : w.getEntities()) if (!(e instanceof Player)) e.remove();
            w.removePluginChunkTickets(plugin);
        }
    }
}
