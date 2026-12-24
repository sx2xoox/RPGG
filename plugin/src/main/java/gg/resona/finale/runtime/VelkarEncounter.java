package gg.resona.finale.runtime;

import gg.resona.ResonaPlugin;
import gg.resona.combat.CombatService;
import gg.resona.combat.Combatant;
import gg.resona.combat.DamageRequest;
import gg.resona.combat.DamageType;
import gg.resona.combat.Element;
import gg.resona.core.event.Activity;
import gg.resona.core.event.RpgActivityEvent;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.finale.logic.Arena;
import gg.resona.finale.logic.EncounterLock;
import gg.resona.finale.logic.NameRoll;
import gg.resona.finale.logic.PartyScaling;
import gg.resona.finale.logic.TollClock;
import gg.resona.hud.dialogue.HudDialogues;
import gg.resona.hud.dialogue.Scene;
import gg.resona.mob.MobService;
import gg.resona.mob.MobView;
import gg.resona.mob.SpawnOptions;
import gg.resona.mob.ability.Telegraphs;
import gg.resona.npc.DialogueService;
import gg.resona.npc.runtime.NpcPortraits;
import gg.resona.profile.PlayerSession;
import gg.resona.quest.QuestService;
import gg.resona.quest.data.ActiveQuest;
import gg.resona.quest.data.QuestData;
import gg.resona.quest.model.QuestDef;
import gg.resona.zone.ZoneService;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * The fight against Velkar on the spire's crown (docs/modules/velkar.md).
 *
 * <ul>
 *   <li><b>Start.</b> A player with {@code ch7_08_velkar} on its last stage (or anyone who has already beaten him,
 *       {@code quest.ch7.velkar_down}) who walks onto the stage is asked once whether to step up. Everyone standing on
 *       the stage at that moment is a participant; Velkar's health scales with their number.</li>
 *   <li><b>Lock.</b> One fight at a time. Non-participants who climb up are sent back to the foot of the tower and
 *       queued; when the stage frees up the first in line gets it for 90 seconds. Participants who die may climb back
 *       in.</li>
 *   <li><b>Mechanics</b> (on top of the YAML abilities): a silent toll every 10 s counted out loud (the 42nd is the
 *       hard enrage); from phase 2 the hush: every participant is silenced until someone rings the lit bell on the
 *       frame; the shard calls a player's name (a circle to leave, an echo appears) and in phase 3 the names of the
 *       people who gave theirs up. The {@code quest.ch7.toll} choice of the starter changes who helps with the bell.</li>
 *   <li><b>End.</b> Win: credit is filled in for participants who did not get the kill (healers), so everyone with
 *       the quest active completes it. Wipe (no participant alive on the stage for 10 s): Velkar is removed and the
 *       stage reopens after 15 s.</li>
 * </ul>
 * Main thread.
 */
public final class VelkarEncounter implements Listener {

    public static final String MOB = "velkar";
    public static final String ECHO = "hush_echo";
    public static final String QUEST = "ch7_08_velkar";
    public static final String STAGE = "velkar";
    public static final String TAG = "velkar_encounter";
    public static final String DONE_FLAG = "quest.ch7.velkar_down";
    static final String ANCHOR_BOSS = "velkar_spire.boss";
    static final String ANCHOR_ENTRY = "velkar_spire.entry";
    static final String ANCHOR_BASE = "velkar_spire.base";

    /** Hush: seconds before the bell can be rung, recast delay after a ring (phase 2 / 3). */
    static final int HUSH_GRACE_TICKS = 40, HUSH_EVERY_P2 = 35 * 20, HUSH_EVERY_P3 = 28 * 20;
    /** Name calls: delay between calls (phase 2 / 3), telegraph, circle radius, damage coefficient. */
    static final int CALL_EVERY_P2 = 20 * 20, CALL_EVERY_P3 = 14 * 20, CALL_WINDUP = 60;
    static final double CALL_RADIUS = 3.5, CALL_COEFFICIENT = 1.6;
    static final int MAX_ECHOES = 6;
    static final int WIPE_TICKS = 200, WIN_COOLDOWN = 200, WIPE_COOLDOWN = 300;

    enum Outcome {WON, WIPED, ABORTED}

    private static final class Call {
        final Location at;
        final long resolveAt;
        final long start;
        boolean drawn;
        gg.resona.mob.ability.Omens.Mark omen;

        Call(Location at, long start) {
            this.at = at;
            this.start = start;
            this.resolveAt = start + CALL_WINDUP;
        }
    }

    private static final class Fight {
        final UUID boss;
        final Location anchor;
        final long start;
        final int toll;
        final List<String> names;
        final BellPost[] posts;
        int phase;
        int lastToll;
        long lastInside;
        int missing;
        boolean hush;
        long hushSince;
        long nextHush = Long.MAX_VALUE;
        int lit;
        int hushCount;
        int playerRings;
        boolean seelRang;
        long nextCall = Long.MAX_VALUE;
        boolean callPlayer = true;
        int nameIndex;
        Call call;
        long wordAt = -1;
        final Set<UUID> killers = new HashSet<>();
        boolean ending;

        Fight(UUID boss, Location anchor, long start, int toll, List<String> names, BellPost[] posts) {
            this.boss = boss;
            this.anchor = anchor;
            this.start = start;
            this.toll = toll;
            this.names = names;
            this.posts = posts;
            this.lastInside = start;
        }
    }

    private final ResonaPlugin plugin;
    private final EncounterLock lock = new EncounterLock();
    private final Map<UUID, Long> prompted = new HashMap<>();
    private final Map<UUID, Long> toldBusy = new HashMap<>();
    private Fight fight;
    private BukkitTask task;
    private long tick;

    public VelkarEncounter(ResonaPlugin plugin) {
        this.plugin = plugin;
    }

    public void start() {
        stop();
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 5L, 5L);
    }

    public void stop() {
        if (task != null) task.cancel();
        task = null;
        if (fight != null) end(Outcome.ABORTED, false);
    }

    // ------------------------------------------------------------------ services

    private <T> T svc(Class<T> type) {
        return plugin.services().find(type).orElse(null);
    }

    private @Nullable Location anchor(String name) {
        ZoneService zones = svc(ZoneService.class);
        return zones == null ? null : zones.anchor(name).orElse(null);
    }

    private int flag(PlayerSession s, String key) {
        DialogueService d = svc(DialogueService.class);
        return d == null || s == null ? 0 : d.flag(s, key);
    }

    private static boolean valid(Player p, ResonaPlugin plugin) {
        if (p == null || !p.isOnline() || p.isDead() || !p.isValid()) return false;
        GameMode gm = p.getGameMode();
        if (gm != GameMode.SURVIVAL && gm != GameMode.ADVENTURE) return false;
        PlayerSession s = plugin.sessions().active(p);
        return s != null && !s.isDead();
    }

    private static boolean inside(Player p, Location a) {
        Location l = p.getLocation();
        return l.getWorld() == a.getWorld() && Arena.inside(l.getX() - a.getX(), l.getY() - a.getY(), l.getZ() - a.getZ());
    }

    /** Whether the player is on the last stage of the final quest, or has beaten Velkar before (rematch). */
    public boolean eligible(Player p) {
        PlayerSession s = plugin.sessions().active(p);
        if (s == null) return false;
        if (flag(s, DONE_FLAG) >= 1) return true;
        QuestService quests = svc(QuestService.class);
        if (quests == null || !quests.isActive(p, QUEST)) return false;
        QuestData data = s.character().get(QuestService.DATA);
        ActiveQuest a = data == null ? null : data.active.get(QUEST);
        QuestDef d = quests.quest(QUEST).orElse(null);
        if (a == null || d == null || a.stage < 0 || a.stage >= d.stages().size()) return false;
        return STAGE.equals(d.stages().get(a.stage).id());
    }

    /** Whether the player holds the final quest (gets credit for the kill), as opposed to a helper. */
    private boolean onQuest(Player p) {
        QuestService quests = svc(QuestService.class);
        return quests != null && quests.isActive(p, QUEST);
    }

    // ------------------------------------------------------------------ tick

    private void tick() {
        tick += 5;
        try {
            UUID turn = lock.tick(tick, id -> {
                Player q = Bukkit.getPlayer(id);
                return q != null && eligible(q);
            });
            if (turn != null) {
                Player q = Bukkit.getPlayer(turn);
                if (q != null) Messages.send(q, "finale.encounter.your_turn");
            }
            if (fight != null) {
                fightTick(fight);
                return;
            }
            if (tick % 20 != 0) return;
            Location a = anchor(ANCHOR_BOSS);
            if (a == null || a.getWorld() == null || !a.isChunkLoaded()) return;
            for (Player p : a.getWorld().getNearbyPlayers(a, Arena.PROMPT_RADIUS + 2)) maybePrompt(p, a);
        } catch (RuntimeException ex) {
            plugin.getLogger().log(java.util.logging.Level.SEVERE, "[finale] encounter tick failed", ex);
        }
    }

    private void maybePrompt(Player p, Location a) {
        Location l = p.getLocation();
        if (!Arena.nearCentre(l.getX() - a.getX(), l.getY() - a.getY(), l.getZ() - a.getZ())) return;
        if (!valid(p, plugin) || !eligible(p)) return;
        if (!lock.canStart(p.getUniqueId(), tick)) {
            if (lock.state() == EncounterLock.State.IDLE && tick - toldBusy.getOrDefault(p.getUniqueId(), -9999L) > 600) {
                toldBusy.put(p.getUniqueId(), tick);
                Messages.send(p, "finale.encounter.reserved");
            }
            return;
        }
        Long last = prompted.get(p.getUniqueId());
        if (last != null && tick - last < 600) return;
        PlayerSession s = plugin.sessions().active(p);
        if (s == null || s.inCombat() || HudDialogues.talking(p)) return;
        prompted.put(p.getUniqueId(), tick);
        boolean rematch = flag(s, DONE_FLAG) >= 1;
        Scene scene = Scene.builder()
                .speaker(Messages.get("finale.encounter.prompt_speaker"))
                .portrait(NpcPortraits.NARRATOR)
                .text(Messages.get(rematch ? "finale.encounter.prompt_again" : "finale.encounter.prompt"))
                .owner(this)
                .choice(Scene.Choice.of(Messages.get("finale.encounter.prompt_go"), pl -> begin(pl, false)))
                .choice(Scene.Choice.of(Messages.get("finale.encounter.prompt_wait"), pl -> Messages.send(pl, "finale.encounter.later")))
                .build();
        HudDialogues.present(p, scene);
    }

    // ------------------------------------------------------------------ start

    /**
     * Starts the fight for {@code p} and everyone on the stage. {@code force} (admin) skips eligibility and the
     * on-stage check, not the lock.
     */
    public boolean begin(Player p, boolean force) {
        Location a = anchor(ANCHOR_BOSS);
        if (a == null || a.getWorld() == null || !a.isChunkLoaded()) {
            Messages.send(p, "finale.encounter.no_stage");
            return false;
        }
        if (fight != null || !lock.canStart(p.getUniqueId(), tick)) {
            Messages.send(p, "finale.encounter.busy");
            return false;
        }
        if (!force && (!eligible(p) || !inside(p, a))) {
            Messages.send(p, "finale.encounter.too_far");
            return false;
        }
        List<Player> onStage = new ArrayList<>();
        for (Player q : a.getWorld().getNearbyPlayers(a, Arena.RADIUS + 1)) {
            if (valid(q, plugin) && inside(q, a)) onStage.add(q);
        }
        if (!onStage.contains(p)) onStage.add(p);
        MobService mobs = svc(MobService.class);
        if (mobs == null) return false;
        double scale = PartyScaling.healthScale(onStage.size());
        SpawnOptions o = SpawnOptions.builder().hpScale(scale).home(a.clone()).tag(TAG).build();
        Optional<MobView> v = mobs.spawn(MOB, a.clone(), 100, o);
        if (v.isEmpty()) {
            Messages.send(p, "finale.encounter.no_stage");
            return false;
        }
        List<UUID> ids = new ArrayList<>();
        for (Player q : onStage) ids.add(q.getUniqueId());
        lock.start(p.getUniqueId(), ids, tick);
        PlayerSession s = plugin.sessions().active(p);
        int toll = flag(s, "quest.ch7.toll");
        List<String> names = NameRoll.pool(flag(s, "quest.ch6.names"), flag(s, "quest.ch7.serban"), flag(s, "quest.ch4.orvin_named"));
        fight = new Fight(v.get().entity().getUniqueId(), a.clone(), tick, toll, names, posts(a));
        for (BellPost b : fight.posts) b.spawn();
        for (Player q : onStage) {
            Messages.send(q, "finale.encounter.started", Text.ph("count", onStage.size()));
            Messages.send(q, "finale.encounter.rules");
        }
        mobs.taunt(v.get().entity(), p);
        return true;
    }

    private BellPost[] posts(Location a) {
        Location e = anchor(ANCHOR_ENTRY);
        double ex = e == null ? 1 : e.getX() - a.getX(), ez = e == null ? 0 : e.getZ() - a.getZ();
        double[] r = Arena.ropes(ex, ez);
        return new BellPost[]{new BellPost(a.clone().add(r[0], 0, r[1])), new BellPost(a.clone().add(r[2], 0, r[3]))};
    }

    // ------------------------------------------------------------------ fight

    private @Nullable LivingEntity boss(Fight f) {
        Entity e = Bukkit.getEntity(f.boss);
        return e instanceof LivingEntity le && le.isValid() && !le.isDead() ? le : null;
    }

    private void fightTick(Fight f) {
        if (f.ending) return;
        LivingEntity boss = boss(f);
        MobService mobs = svc(MobService.class);
        MobView v = boss == null || mobs == null ? null : mobs.mob(boss).orElse(null);
        if (v == null) {
            if (!f.killers.isEmpty()) {
                end(Outcome.WON, true);
            } else if (++f.missing > 8) {
                end(Outcome.ABORTED, true);
            }
            return;
        }
        f.missing = 0;
        if (v.phase() > f.phase) {
            for (int ph = f.phase + 1; ph <= v.phase(); ph++) onPhase(f, ph);
            f.phase = v.phase();
        }
        if (f.call != null) drawCall(f, boss);
        if (tick % 5 == 0) keepOnStage(f, boss);
        if (tick % 20 == 0) second(f, boss);
    }

    private List<Player> viewers(Fight f) {
        List<Player> out = new ArrayList<>();
        for (Player p : f.anchor.getWorld().getNearbyPlayers(f.anchor, Arena.RADIUS + 20)) {
            if (p.getGameMode() != GameMode.SPECTATOR) out.add(p);
        }
        return out;
    }

    private List<Player> participantsInside(Fight f) {
        List<Player> out = new ArrayList<>();
        for (UUID id : lock.participants()) {
            Player p = Bukkit.getPlayer(id);
            if (valid(p, plugin) && inside(p, f.anchor)) out.add(p);
        }
        return out;
    }

    private void second(Fight f, LivingEntity boss) {
        List<Player> in = participantsInside(f);
        if (!in.isEmpty()) f.lastInside = tick;
        else if (tick - f.lastInside > WIPE_TICKS) {
            end(Outcome.WIPED, true);
            return;
        }
        bounce(f);
        List<Player> viewers = viewers(f);
        // the silent toll
        int toll = TollClock.toll(tick - f.start);
        while (f.lastToll < toll) {
            f.lastToll++;
            for (Player p : viewers) p.playSound(f.anchor, Sound.BLOCK_BELL_USE, 0.35f, 0.5f);
            if (TollClock.announced(f.lastToll)) {
                String key = f.lastToll == TollClock.LAST ? "finale.fight.toll_last" : "finale.fight.toll";
                for (Player p : viewers) Messages.send(p, key, Text.ph("count", TollClock.ordinal(f.lastToll)));
            }
        }
        // the hush
        if (f.hush) {
            for (Player p : in) silence(p, boss);
            for (BellPost b : f.posts) b.shimmer();
            long held = tick - f.hushSince;
            if (f.toll == 3 && held >= 18 * 20) {
                say(viewers, "finale.fight.wind_rings");
                ring(f, boss, null);
            } else if (f.toll == 1 && f.phase >= 2 && !f.seelRang && held >= 6 * 20) {
                f.seelRang = true;
                say(viewers, "finale.fight.seel_rings");
                ring(f, boss, null);
            }
        } else if (f.phase >= 1 && tick >= f.nextHush) {
            startHush(f, boss, viewers, in);
        }
        // name calls
        if (f.phase >= 1 && f.call == null && tick >= f.nextCall) call(f, boss, viewers, in);
        // Velkar's first word, a moment after someone called his
        if (f.wordAt >= 0 && tick >= f.wordAt) {
            f.wordAt = -1;
            for (Player p : viewers) {
                Messages.send(p, "mob.boss.say", Text.ph("name", Messages.get("finale.fight.velkar")),
                        Text.ph("line", Messages.get("finale.fight.velkar_word")));
            }
        }
    }

    /** The spire top has no rail: thrown or lured over the edge, he is back over the seal at once. */
    private static void keepOnStage(Fight f, LivingEntity boss) {
        Location at = boss.getLocation();
        double dx = at.getX() - f.anchor.getX(), dz = at.getZ() - f.anchor.getZ(), out = Arena.RADIUS + 2;
        if (at.getWorld() == f.anchor.getWorld() && dx * dx + dz * dz <= out * out && at.getY() >= f.anchor.getY() - 4) return;
        Location back = f.anchor.clone();
        back.setYaw(at.getYaw());
        boss.setVelocity(new org.bukkit.util.Vector());
        boss.setFallDistance(0);
        boss.teleport(back, PlayerTeleportEvent.TeleportCause.PLUGIN);
        back.getWorld().playSound(back, Sound.BLOCK_BELL_RESONATE, 2f, 0.5f);
        back.getWorld().spawnParticle(Particle.SOUL_FIRE_FLAME, back.add(0, 3, 0), 40, 1.2, 2, 1.2, 0.04);
    }

    /** The great bell behind him bursts: bronze flies out of the place it hung in, and the sound is cut short. */
    private static void bellBreaks(Entity boss) {
        if (boss == null) return;
        Location at = boss.getLocation();
        at.add(at.getDirection().setY(0).normalize().multiply(-1.5)).add(0, 8.2, 0);
        at.getWorld().spawnParticle(Particle.BLOCK, at, 160, 1.4, 1.5, 1.4, 0.6, Material.WAXED_EXPOSED_COPPER.createBlockData());
        at.getWorld().spawnParticle(Particle.BLOCK, at, 60, 1.6, 1.6, 1.6, 0.4, Material.BROWN_TERRACOTTA.createBlockData());
        at.getWorld().playSound(at, Sound.BLOCK_BELL_USE, 3f, 0.5f);
        at.getWorld().playSound(at, Sound.ITEM_MACE_SMASH_GROUND_HEAVY, 2f, 0.6f);
    }

    private void onPhase(Fight f, int phase) {
        List<Player> viewers = viewers(f);
        if (phase == 1) {
            f.nextHush = tick + 60;
            f.nextCall = tick + 8 * 20;
            bellBreaks(Bukkit.getEntity(f.boss));
        } else if (phase == 2) {
            String key = switch (f.toll) {
                case 2 -> "finale.fight.called_self";
                case 3 -> "finale.fight.called_wind";
                default -> "finale.fight.called_seel";
            };
            for (Player p : viewers) {
                if (f.toll == 1 || f.toll == 0) {
                    Messages.send(p, "mob.boss.say", Text.ph("name", Messages.get("finale.fight.seel")), Text.ph("line", Messages.get(key)));
                } else {
                    Messages.send(p, key);
                }
            }
            f.wordAt = tick + 50;
            f.nextCall = Math.min(f.nextCall, tick + 6 * 20);
        }
    }

    // ------------------------------------------------------------------ hush and bells

    private void silence(Player p, LivingEntity boss) {
        CombatService combat = svc(CombatService.class);
        if (combat == null) return;
        combat.applyEffect(p, "silence", combat.resolve(boss), 30, 1, 0, "velkar.hush");
    }

    private void startHush(Fight f, LivingEntity boss, List<Player> viewers, List<Player> in) {
        f.hush = true;
        f.hushSince = tick;
        f.hushCount++;
        f.lit = (f.hushCount - 1) % 2;
        f.posts[f.lit].light(true);
        f.posts[1 - f.lit].light(false);
        for (Player p : viewers) {
            Messages.send(p, "finale.fight.hush");
            p.playSound(f.anchor, Sound.BLOCK_BEACON_DEACTIVATE, 1f, 0.5f);
        }
        for (Player p : in) {
            silence(p, boss);
            Messages.send(p, "finale.fight.hush_rule");
        }
    }

    /** A player tries the bell at post {@code i}. */
    private void tryRing(Player p, int i) {
        Fight f = fight;
        if (f == null || f.ending) return;
        if (!lock.isParticipant(p.getUniqueId()) || !valid(p, plugin)) return;
        if (!f.hush) {
            Messages.send(p, "finale.fight.bell_quiet");
            return;
        }
        if (i != f.lit) {
            Messages.send(p, "finale.fight.bell_other");
            return;
        }
        if (tick - f.hushSince < HUSH_GRACE_TICKS) return;
        if (p.getLocation().distanceSquared(f.posts[i].at) > 4.5 * 4.5) return;
        LivingEntity boss = boss(f);
        if (boss == null) return;
        f.playerRings++;
        for (Player q : viewers(f)) Messages.send(q, "finale.fight.rung", Text.ph("player", p.getName()));
        ring(f, boss, p);
    }

    /** The lit bell rings: the hush breaks, Velkar staggers. {@code by} null = the wind or Seel. */
    private void ring(Fight f, LivingEntity boss, @Nullable Player by) {
        f.hush = false;
        BellPost b = f.posts[f.lit];
        b.light(false);
        b.swing(true);
        Bukkit.getScheduler().runTaskLater(plugin, () -> b.swing(false), 6L);
        f.anchor.getWorld().playSound(b.at, Sound.BLOCK_BELL_USE, 3f, 0.8f);
        f.anchor.getWorld().playSound(b.at, Sound.BLOCK_BELL_RESONATE, 2f, 1f);
        Telegraphs.puff(Particle.END_ROD, b.at.clone().add(0, 2, 0), 40, 0.6, 0.2);
        CombatService combat = svc(CombatService.class);
        for (Player p : participantsInside(f)) {
            if (combat != null) combat.removeEffect(p, "silence");
        }
        if (combat != null) {
            // the player who chose to ring the 42nd themselves rings harder
            int stun = by != null && f.toll == 2 ? 80 : 60;
            combat.applyEffect(boss, "stun", null, stun, 1, 0, "velkar.bell");
            combat.applyEffect(boss, "weaken", null, 200, 1, 0, "velkar.bell");
        }
        f.nextHush = tick + (f.phase >= 2 ? HUSH_EVERY_P3 : HUSH_EVERY_P2);
    }

    // ------------------------------------------------------------------ name calls

    private void call(Fight f, LivingEntity boss, List<Player> viewers, List<Player> in) {
        boolean usePlayer = f.callPlayer || f.phase < 2 || f.names.isEmpty();
        f.callPlayer = !f.callPlayer;
        f.nextCall = tick + (f.phase >= 2 ? CALL_EVERY_P3 : CALL_EVERY_P2);
        if (usePlayer) {
            if (in.isEmpty()) return;
            Player t = in.get(ThreadLocalRandom.current().nextInt(in.size()));
            f.call = new Call(t.getLocation().clone(), tick);
            for (Player p : viewers) Messages.send(p, "finale.fight.name_call", Text.ph("name", t.getName()));
            Messages.send(t, "finale.fight.name_call_you");
            t.playSound(t.getLocation(), Sound.ENTITY_WARDEN_HEARTBEAT, 1f, 1.4f);
        } else {
            String name = f.names.get(f.nameIndex++ % f.names.size());
            for (Player p : viewers) Messages.send(p, "finale.fight.name_call", Text.ph("name", name));
            Location at = boss.getLocation();
            double ang = ThreadLocalRandom.current().nextDouble(Math.PI * 2);
            echo(f, boss, at.clone().add(Math.cos(ang) * 3, 0, Math.sin(ang) * 3));
        }
    }

    private void drawCall(Fight f, LivingEntity boss) {
        Call c = f.call;
        double progress = Math.min(1, (tick - c.start) / (double) CALL_WINDUP);
        if (!c.drawn) c.omen = gg.resona.mob.ability.Omens.area(c.at, CALL_RADIUS, 0, false, Element.VOID, (int) Math.max(1, c.resolveAt - tick));
        c.drawn = true;
        if (c.omen == null) Telegraphs.circle(c.at, CALL_RADIUS, progress, Element.VOID);
        if (tick < c.resolveAt) return;
        f.call = null;
        if (c.omen != null) c.omen.remove();
        Telegraphs.impact(c.at, 0, CALL_RADIUS, Element.VOID);
        c.at.getWorld().playSound(c.at, Sound.ENTITY_WARDEN_SONIC_BOOM, 0.8f, 1.3f);
        CombatService combat = svc(CombatService.class);
        Combatant src = combat == null ? null : combat.resolve(boss);
        for (Player p : participantsInside(f)) {
            Location l = p.getLocation();
            double dx = l.getX() - c.at.getX(), dz = l.getZ() - c.at.getZ();
            if (dx * dx + dz * dz > CALL_RADIUS * CALL_RADIUS || Math.abs(l.getY() - c.at.getY()) > 3) continue;
            if (combat == null || src == null) continue;
            Combatant target = combat.resolve(p);
            if (target == null) continue;
            combat.deal(DamageRequest.builder(src, target).type(DamageType.SKILL).element(Element.VOID)
                    .coefficient(CALL_COEFFICIENT).aoe(true).skill("velkar.name_call").build());
            combat.applyEffect(p, "silence", src, 60, 1, 0, "velkar.name_call");
        }
        echo(f, boss, c.at);
    }

    private void echo(Fight f, LivingEntity boss, Location at) {
        MobService mobs = svc(MobService.class);
        if (mobs == null) return;
        int alive = 0;
        for (MobView m : mobs.near(f.anchor, Arena.RADIUS + 4)) if (ECHO.equals(m.mobId()) && TAG.equals(m.tag())) alive++;
        if (alive >= MAX_ECHOES) return;
        SpawnOptions o = SpawnOptions.builder().summoner(boss.getUniqueId()).minion(true).noLoot(true).tag(TAG)
                .home(f.anchor.clone()).build();
        mobs.spawn(ECHO, at, 95, o).ifPresent(e -> {
            Telegraphs.puff(Particle.SOUL, at.clone().add(0, 1, 0), 20, 0.4, 0.05);
            Player near = null;
            double best = Double.MAX_VALUE;
            for (Player p : participantsInside(f)) {
                double d = p.getLocation().distanceSquared(at);
                if (d < best) {
                    best = d;
                    near = p;
                }
            }
            if (near != null) mobs.taunt(e.entity(), near);
        });
    }

    // ------------------------------------------------------------------ lock

    private void bounce(Fight f) {
        Location base = anchor(ANCHOR_BASE);
        for (Player p : f.anchor.getWorld().getNearbyPlayers(f.anchor, Arena.RADIUS + 1)) {
            if (!valid(p, plugin) || !inside(p, f.anchor) || lock.isParticipant(p.getUniqueId())) continue;
            int place = eligible(p) ? lock.enqueue(p.getUniqueId()) : 0;
            if (base != null) {
                p.setVelocity(new Vector());
                p.teleport(base, PlayerTeleportEvent.TeleportCause.PLUGIN);
            } else {
                Vector out = p.getLocation().toVector().subtract(f.anchor.toVector()).setY(0);
                if (out.lengthSquared() < 1e-4) out = new Vector(1, 0, 0);
                p.setVelocity(out.normalize().multiply(1.6).setY(0.5));
            }
            if (place > 0) Messages.send(p, "finale.encounter.occupied_queued", Text.ph("place", place));
            else Messages.send(p, "finale.encounter.occupied");
        }
    }

    private void end(Outcome outcome, boolean announce) {
        Fight f = fight;
        if (f == null) return;
        f.ending = true;
        fight = null;
        for (BellPost b : f.posts) b.remove();
        MobService mobs = svc(MobService.class);
        Set<UUID> participants = lock.participants();
        if (mobs != null) {
            LivingEntity boss = boss(f);
            if (boss != null && outcome != Outcome.WON) mobs.despawn(boss);
            mobs.despawnTagged(TAG);
        }
        CombatService combat = svc(CombatService.class);
        for (UUID id : participants) {
            Player p = Bukkit.getPlayer(id);
            if (p == null) continue;
            if (combat != null) combat.removeEffect(p, "silence");
            if (!announce) continue;
            switch (outcome) {
                case WON -> Messages.send(p, "finale.encounter.won");
                case WIPED -> Messages.send(p, "finale.encounter.wiped");
                case ABORTED -> Messages.send(p, "finale.encounter.aborted");
            }
        }
        if (outcome == Outcome.WON) credit(f, participants);
        lock.finish(tick, outcome == Outcome.WON ? WIN_COOLDOWN : WIPE_COOLDOWN);
    }

    /**
     * After the kill: participants the mob module did not credit (a healer under the loot share) get the kill event
     * too, so the final quest completes for everyone who held it on the stage; then the challenge marks.
     */
    private void credit(Fight f, Set<UUID> participants) {
        Map<String, String> ctx = Map.of("rank", "boss", "tag", TAG, "assist", "1");
        int toll = f.lastToll;
        for (UUID id : participants) {
            Player p = Bukkit.getPlayer(id);
            if (p == null || plugin.sessions().active(p) == null) continue;
            if (!f.killers.contains(id) && onQuest(p) && p.getWorld() == f.anchor.getWorld()
                    && p.getLocation().distanceSquared(f.anchor) <= 48 * 48) {
                RpgActivityEvent.fire(p, Activity.KILL, MOB, 1, ctx);
            }
            if (participants.size() == 1) RpgActivityEvent.fire(p, Activity.INTERACT, "velkar:solo", 1);
            if (f.hushCount > 0 && f.playerRings == 0) RpgActivityEvent.fire(p, Activity.INTERACT, "velkar:no_bell", 1);
            if (toll < 30) RpgActivityEvent.fire(p, Activity.INTERACT, "velkar:before_thirty", 1);
        }
    }

    private static void say(List<Player> viewers, String key) {
        for (Player p : viewers) Messages.send(p, key);
    }

    // ------------------------------------------------------------------ events

    @EventHandler(priority = EventPriority.MONITOR)
    public void onKill(RpgActivityEvent e) {
        Fight f = fight;
        if (f == null || e.activity() != Activity.KILL || !MOB.equals(e.key())) return;
        if (!TAG.equals(e.context("tag", "")) || "1".equals(e.context("assist", ""))) return;
        f.killers.add(e.player().getUniqueId());
    }

    @EventHandler(ignoreCancelled = true)
    public void onInteract(PlayerInteractEntityEvent e) {
        if (handleBell(e.getPlayer(), e.getRightClicked())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent e) {
        if (e.getDamager() instanceof Player p && handleBell(p, e.getEntity())) e.setCancelled(true);
    }

    private boolean handleBell(Player p, Entity clicked) {
        Fight f = fight;
        if (f == null) return false;
        for (int i = 0; i < f.posts.length; i++) {
            if (f.posts[i].owns(clicked)) {
                tryRing(p, i);
                return true;
            }
        }
        return false;
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        lock.leaveQueue(e.getPlayer().getUniqueId());
        prompted.remove(e.getPlayer().getUniqueId());
        toldBusy.remove(e.getPlayer().getUniqueId());
    }

    // ------------------------------------------------------------------ admin

    /** One status line for {@code /rpgfinale status}. */
    public Component status() {
        Fight f = fight;
        if (f == null) {
            return Messages.get("finale.cmd.status_idle", Text.ph("state", lock.state().name().toLowerCase()),
                    Text.ph("queue", lock.queued()));
        }
        return Messages.get("finale.cmd.status_fight", Text.ph("phase", f.phase + 1), Text.ph("toll", f.lastToll),
                Text.ph("players", lock.participants().size()), Text.ph("hush", f.hush ? "on" : "off"),
                Text.ph("queue", lock.queued()));
    }

    /** Ends a running fight without a winner ({@code /rpgfinale stop}). */
    public boolean abort() {
        if (fight == null) return false;
        end(Outcome.ABORTED, true);
        return true;
    }
}
