package gg.resona.dungeon.run;

import gg.resona.core.balance.Balance.MobRank;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.dungeon.RiftConfig;
import gg.resona.dungeon.api.RiftRunView;
import gg.resona.dungeon.build.BuildPlan;
import gg.resona.dungeon.build.RiftBuilder;
import gg.resona.dungeon.build.RoomFeatures;
import gg.resona.dungeon.content.ModifierDef;
import gg.resona.dungeon.content.ModifierEffect;
import gg.resona.dungeon.content.StyleRole;
import gg.resona.dungeon.content.ThemeDef;
import gg.resona.dungeon.layout.RiftLayout;
import gg.resona.dungeon.layout.RoomType;
import gg.resona.dungeon.layout.Side;
import gg.resona.dungeon.logic.DamageLog;
import gg.resona.dungeon.logic.RiftScaling;
import gg.resona.dungeon.logic.WavePlanner;
import gg.resona.dungeon.world.BlockWriter;
import gg.resona.hud.Toast;
import gg.resona.mob.MobView;
import gg.resona.mob.SpawnOptions;
import gg.resona.mob.runtime.MobFactory;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlotGroup;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.UUID;

/**
 * One rift instance from opening to cleanup.
 *
 * <pre>
 * PREPARING  layout built in the background, gate countdown, members must stay near the gate
 * RUNNING    clock running; rooms seal and fight as members walk in; kills fill the meter; guardian door opens at 100%
 * COMPLETE   guardian down, rewards paid, exit countdown
 * FAILED     everyone left, overtime cap reached or the opener cancelled
 * CLOSED     players out, enemies gone, blocks being cleared
 * </pre>
 * Main thread only.
 */
public final class RiftRun {

    public enum State { PREPARING, RUNNING, COMPLETE, FAILED, CLOSED }

    static final NamespacedKey HASTE = new NamespacedKey("resona", "rift_haste");

    final RiftManager mgr;
    final long id;
    final String runId;
    final String tag;
    final ThemeDef theme;
    final int tier;
    final List<ModifierDef> modifiers;
    final long seed;
    final int slot;
    final World world;
    /** Instance origin. x/z start at the slot centre and are shifted so the layout is centred on it. */
    int ox, oy, oz;
    /** Gate the party gathers at during the countdown. */
    Location gate;
    final Map<UUID, RunMember> members = new LinkedHashMap<>();
    final UUID opener;

    RiftLayout layout;
    List<RoomFeatures> features;
    long[] positions;
    final List<int[]> dynamicCells = new ArrayList<>();
    BlockWriter.Tickets tickets;
    RoomRuntime[] rooms;

    State state = State.PREPARING;
    boolean built;
    boolean buildFailed;
    /** Blocks are being (or have been) removed; set once by the manager. */
    boolean clearing;
    int countdown;
    long startedAt;
    long penaltyMillis;
    long limitMillis;
    long finishedAt;
    long closeAt;
    long tickCount;
    int meter;
    int meterTarget;
    boolean bossOpen;
    UUID guardian;
    private final DamageLog damage = new DamageLog();
    private long guardianAt;
    int guardianAdds;
    /** Time warnings already announced: 0 none, 1 half left, 2 quarter left, 3 last minute, 4 overtime. */
    int timeWarned;
    final int mobLevel;
    final double hpMult, dmgMult, takenMult, speedBonus, healingMult;
    final List<ModifierEffect.MobAffix> affixes = new ArrayList<>();
    final List<ModifierEffect.FireZones> fire = new ArrayList<>();
    FireZones hazards;
    BossBar bar;

    RiftRun(RiftManager mgr, long id, ThemeDef theme, int tier, List<ModifierDef> modifiers, long seed, int slot,
            World world, int ox, int oy, int oz, UUID opener, int mobLevel) {
        this.mgr = mgr;
        this.id = id;
        this.runId = UUID.randomUUID().toString();
        this.tag = "rift:" + id;
        this.theme = theme;
        this.tier = tier;
        this.modifiers = List.copyOf(modifiers);
        this.seed = seed;
        this.slot = slot;
        this.world = world;
        this.ox = ox;
        this.oy = oy;
        this.oz = oz;
        this.opener = opener;
        this.mobLevel = mobLevel;
        double hp = 1, dmg = 1, taken = 1, speed = 0, heal = 1;
        for (ModifierDef m : modifiers) {
            for (ModifierEffect e : m.effects()) {
                switch (e) {
                    case ModifierEffect.MobHealth h -> hp *= h.multiplier();
                    case ModifierEffect.MobDamage d -> dmg *= d.multiplier();
                    case ModifierEffect.MobDamageTaken t -> taken *= t.multiplier();
                    case ModifierEffect.MobSpeed s -> speed += s.bonus();
                    case ModifierEffect.PlayerHealing p -> heal *= p.multiplier();
                    case ModifierEffect.MobAffix a -> affixes.add(a);
                    case ModifierEffect.FireZones f -> fire.add(f);
                }
            }
        }
        this.hpMult = hp;
        this.dmgMult = dmg;
        this.takenMult = taken;
        this.speedBonus = speed;
        this.healingMult = Math.max(0.1, heal);
    }

    RiftConfig cfg() {
        return mgr.config();
    }

    // ------------------------------------------------------------------ preparation

    /** Called with the generated layout (main thread). Plans waves and queues the build. */
    void layoutReady(RiftLayout layout, List<RoomFeatures> features, BuildPlan plan) {
        this.layout = layout;
        this.features = features;
        int[] bounds = layout.bounds();
        ox -= (bounds[0] + bounds[2]) / 2;
        oz -= (bounds[1] + bounds[3]) / 2;
        this.positions = plan.positions();
        int n = activeMembers().size();
        SplittableRandom rng = new SplittableRandom(seed ^ 0x5DEECE66DL);
        rooms = new RoomRuntime[layout.rooms().size()];
        int planned = 0;
        int fightRooms = 0;
        for (RiftLayout.Room r : layout.rooms()) {
            List<WavePlanner.Wave> waves = WavePlanner.plan(r.type(), n, tier, theme.normals(), theme.elites(), rng.split(), cfg().waves());
            rooms[r.index()] = new RoomRuntime(r, features.get(r.index()), waves);
            planned += rooms[r.index()].plannedPoints();
            if (r.type().combat) fightRooms++;
            for (List<int[]> cells : features.get(r.index()).doorCells.values()) dynamicCells.addAll(cells);
            RoomFeatures f = features.get(r.index());
            if (f.chest != null) dynamicCells.add(f.chest);
            dynamicCells.addAll(f.levers);
        }
        meterTarget = Math.max(1, (int) Math.round(planned * cfg().meterFraction()));
        limitMillis = RiftScaling.timeLimitSeconds(cfg().timeBase(), cfg().timePerRoom(), fightRooms) * 1000L;
        tickets = mgr.writer().build(world, plan, ox, oy, oz, ok -> {
            if (!ok) {
                buildFailed = true;
                if (state == State.CLOSED) {
                    mgr.closed(this);
                    return;
                }
                broadcast("dungeon.gate.build_failed");
                fail(false);
                return;
            }
            built = true;
            if (state == State.CLOSED) {
                mgr.closed(this);
                return;
            }
            // the guardian door stays sealed until the meter is full
            RoomRuntime boss = rooms[layout.boss().index()];
            setDoors(boss, StyleRole.BOSS_SEAL);
            if (state == State.PREPARING && countdown <= 0) enter();
        });
    }

    /** One countdown second. Members who walked away from the gate are dropped. */
    void countdownSecond(Location gate) {
        if (state != State.PREPARING) return;
        double r2 = cfg().gateRadius() * cfg().gateRadius();
        for (RunMember m : List.copyOf(members.values())) {
            if (!m.present && !m.opener) {
                // left during the countdown (quit, character switch): already announced and released
                members.remove(m.uuid);
                continue;
            }
            Player p = Bukkit.getPlayer(m.uuid);
            boolean near = m.present && p != null && p.isOnline() && !p.isDead() && p.getWorld() == gate.getWorld()
                    && p.getLocation().distanceSquared(gate) <= r2;
            if (near) continue;
            if (m.opener) {
                broadcast("dungeon.gate.cancel_opener");
                fail(false);
                return;
            }
            members.remove(m.uuid);
            mgr.release(m.uuid, this);
            if (p != null) Messages.send(p, "dungeon.gate.dropped");
            broadcast("dungeon.gate.member_dropped", Text.ph("name", m.name));
        }
        if (countdown > 0) {
            for (Player p : online()) {
                p.showTitle(Title.title(Messages.get("dungeon.gate.countdown_title", Text.ph("seconds", countdown)),
                        Messages.get("dungeon.gate.countdown_sub", Text.ph("theme", themeName()), Text.ph("tier", tier)),
                        Title.Times.times(Duration.ZERO, Duration.ofMillis(1100), Duration.ofMillis(200))));
                p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 0.7f, 1.4f);
            }
            countdown--;
            return;
        }
        if (built) enter();
        else for (Player p : online()) p.sendActionBar(Messages.get("dungeon.gate.forming"));
    }

    private void enter() {
        if (state != State.PREPARING) return;
        state = State.RUNNING;
        startedAt = System.currentTimeMillis();
        RoomRuntime start = rooms[layout.start().index()];
        bar = BossBar.bossBar(Component.empty(), 1f, BossBar.Color.PURPLE, BossBar.Overlay.NOTCHED_10);
        updateBar();
        int i = 0;
        for (RunMember m : members.values()) {
            Player p = Bukkit.getPlayer(m.uuid);
            if (p == null || !m.present) continue;
            m.index = i++;
            mgr.markReturn(p, m.returnTo);
            p.teleportAsync(respawnPoint(m.index)).thenAccept(ok -> {
                if (!ok || state != State.RUNNING) return;
                p.showTitle(Title.title(themeName(), Messages.get("dungeon.enter.subtitle", Text.ph("tier", tier),
                                Text.ph("modifiers", modifierNames())),
                        Title.Times.times(Duration.ofMillis(300), Duration.ofMillis(2500), Duration.ofMillis(700))));
                p.playSound(p.getLocation(), Sound.BLOCK_PORTAL_TRAVEL, 0.25f, 1.6f);
                p.showBossBar(bar);
                Messages.send(p, "dungeon.enter.chat", Text.ph("theme", themeName()), Text.ph("tier", tier),
                        Text.ph("time", clock(limitMillis)), Text.ph("modifiers", modifierNames()));
            });
            mgr.statsDirty(p);
        }
        start.phase = RoomRuntime.Phase.CLEARED;
    }

    Location respawnPoint(int index) {
        RoomFeatures f = features.get(layout.start().index());
        int[] r = f.respawns.isEmpty() ? f.center : f.respawns.get(Math.floorMod(index, f.respawns.size()));
        Side out = layout.start().doors().keySet().stream().findFirst().orElse(Side.EAST);
        return new Location(world, ox + r[0] + 0.5, oy + r[1], oz + r[2] + 0.5, yaw(out), 0);
    }

    static float yaw(Side s) {
        return switch (s) {
            case SOUTH -> 0;
            case WEST -> 90;
            case NORTH -> 180;
            case EAST -> -90;
        };
    }

    // ------------------------------------------------------------------ ticking

    /** Every 5 ticks while not closed. */
    void tick(long now) {
        tickCount++;
        if (state == State.RUNNING) {
            checkMembers(now);
            if (state != State.RUNNING) return;
            for (RoomRuntime r : rooms) roomTick(r, now);
            if (hazards != null) hazards.tick(this, now);
            checkMeterFallback();
            long elapsed = elapsed(now);
            if (elapsed > limitMillis + cfg().overtimeCap() * 1000L) {
                broadcast("dungeon.run.timeout");
                fail(true);
                return;
            }
            if (tickCount % 2 == 0) updateBar();
            if (tickCount % 4 == 0) {
                ambient();
                mgr.records().live(this);
                timeWarnings(elapsed);
            }
        } else if (state == State.COMPLETE || state == State.FAILED) {
            if (tickCount % 4 == 0) {
                long left = Math.max(0, closeAt - now);
                for (Player p : online()) {
                    p.sendActionBar(Messages.get("dungeon.run.exit_in", Text.ph("seconds", (left + 999) / 1000)));
                }
            }
            if (now >= closeAt) close();
        }
    }

    DamageLog.Part part() {
        return guardianAt > 0 ? DamageLog.Part.GUARDIAN : DamageLog.Part.ROOMS;
    }

    /** Damage of every member, with the parts' lengths up to now (or the end). */
    DamageLog damage() {
        for (RunMember m : members.values()) damage.join(m.uuid);
        long end = finishedAt > 0 ? finishedAt : System.currentTimeMillis();
        if (startedAt > 0) damage.time(DamageLog.Part.ROOMS, (guardianAt > 0 ? guardianAt : end) - startedAt);
        if (guardianAt > 0) damage.time(DamageLog.Part.GUARDIAN, Math.max(1, end - guardianAt));
        return damage;
    }

    void dealt(RunMember m, double amount) {
        if (state == State.RUNNING) damage.hit(m.uuid, part(), amount);
    }

    long elapsed(long now) {
        if (startedAt == 0) return 0;
        long end = finishedAt > 0 ? finishedAt : now;
        return end - startedAt + penaltyMillis;
    }

    private void checkMembers(long now) {
        long grace = cfg().disconnectGrace() * 1000L;
        for (RunMember m : List.copyOf(members.values())) {
            if (!m.present) continue;
            if (!m.online && now - m.disconnectedAt > grace) {
                m.present = false;
                mgr.release(m.uuid, this);
                broadcast("dungeon.run.disconnect_expired", Text.ph("name", m.name));
                if (m.opener) depleteOpener(m);
            }
        }
        if (presentCount() == 0) fail(false);
    }

    int presentCount() {
        int n = 0;
        for (RunMember m : members.values()) if (m.present) n++;
        return n;
    }

    List<RunMember> activeMembers() {
        List<RunMember> out = new ArrayList<>();
        for (RunMember m : members.values()) if (m.present) out.add(m);
        return out;
    }

    /** Online players currently inside the instance. */
    List<Player> online() {
        List<Player> out = new ArrayList<>();
        for (RunMember m : members.values()) {
            if (!m.present || !m.online) continue;
            Player p = Bukkit.getPlayer(m.uuid);
            if (p != null && p.isOnline()) out.add(p);
        }
        return out;
    }

    private List<Player> livingIn(RoomRuntime r) {
        List<Player> out = new ArrayList<>();
        for (Player p : online()) {
            if (p.isDead() || p.getWorld() != world) continue;
            Location l = p.getLocation();
            if (r.room.containsInterior(l.getX() - ox, l.getZ() - oz)) out.add(p);
        }
        return out;
    }

    private void roomTick(RoomRuntime r, long now) {
        RoomType type = r.room.type();
        if (!type.combat || r.phase == RoomRuntime.Phase.CLEARED) return;
        if (type == RoomType.BOSS && !bossOpen) return;
        List<Player> inside = livingIn(r);
        if (r.phase == RoomRuntime.Phase.IDLE) {
            if (!inside.isEmpty()) activate(r, now);
            return;
        }
        // ACTIVE
        if (inside.isEmpty()) {
            if (r.emptySince == 0) r.emptySince = now;
            else if (now - r.emptySince > cfg().roomReset() * 1000L) reset(r);
            return;
        }
        r.emptySince = 0;
        r.alive.removeIf(u -> {
            Entity e = Bukkit.getEntity(u);
            boolean gone = e == null || !e.isValid() || e.isDead();
            if (gone) mgr.forgetMob(u);
            return gone;
        });
        if (r.spawnAt > 0) {
            if (!r.telegraphed && now >= r.spawnAt - 1500) {
                r.telegraphed = true;
                telegraph(r);
            }
            if (now >= r.spawnAt) {
                r.spawnAt = 0;
                r.telegraphed = false;
                if (type == RoomType.BOSS && guardian == null) spawnGuardian(r);
                else spawnNextWave(r);
            }
            return;
        }
        if (type == RoomType.BOSS) {
            guardianPhaseAdds(r);
            return;
        }
        if (!r.alive.isEmpty() || strays(r) > 0) return;
        if (r.wavesLeft()) {
            r.spawnAt = now + 2500;
            return;
        }
        clearRoom(r);
    }

    /** Tagged enemies inside a room that the run does not track individually (split copies, summons). */
    private int strays(RoomRuntime r) {
        Location c = loc(r.features.center);
        int n = 0;
        double radius = Math.max(r.room.halfX(), r.room.halfZ()) + 2;
        for (MobView v : mgr.mobs().near(c, radius)) {
            if (!tag.equals(v.tag())) continue;
            Location l = v.entity().getLocation();
            if (r.room.containsInterior(l.getX() - ox, l.getZ() - oz)) n++;
        }
        return n;
    }

    private void activate(RoomRuntime r, long now) {
        r.phase = RoomRuntime.Phase.ACTIVE;
        r.emptySince = 0;
        setDoors(r, StyleRole.SEAL);
        pullStragglers(r);
        for (Player p : online()) {
            p.playSound(p.getLocation(), Sound.BLOCK_IRON_DOOR_CLOSE, 0.8f, 0.7f);
        }
        if (r.room.type() == RoomType.BOSS) {
            broadcast("dungeon.boss.awaken", Text.ph("theme", themeName()));
            r.spawnAt = now + 3000;
        } else {
            r.spawnAt = now + 1500;
        }
        if (!fire.isEmpty()) {
            if (hazards == null) hazards = new FireZones(fire);
            hazards.roomStarted(r, now);
        }
    }

    /** Members standing in a door or the passages of a room that just sealed are pulled inside. */
    private void pullStragglers(RoomRuntime r) {
        for (Player p : online()) {
            if (p.isDead() || p.getWorld() != world) continue;
            Location l = p.getLocation();
            double lx = l.getX() - ox, lz = l.getZ() - oz;
            if (layout.roomAt(lx, lz) >= 0) continue;
            for (Map.Entry<Side, List<int[]>> e : r.features.doorCells.entrySet()) {
                int[] mid = e.getValue().get(5); // centre column, second cell from the floor
                double dx = mid[0] + 0.5 - lx, dz = mid[2] + 0.5 - lz;
                if (dx * dx + dz * dz > (cfg().layout().gap() + 4) * (cfg().layout().gap() + 4)) continue;
                Side s = e.getKey();
                Location in = new Location(world, ox + mid[0] + 0.5 - s.dx * 2, oy + 1, oz + mid[2] + 0.5 - s.dz * 2,
                        yaw(s.opposite()), 0);
                p.teleportAsync(in);
                break;
            }
        }
    }

    void setDoors(RoomRuntime r, StyleRole role) {
        r.sealed = role != null;
        for (Map.Entry<Side, List<int[]>> e : r.features.doorCells.entrySet()) {
            BlockData data = role == null ? org.bukkit.Material.AIR.createBlockData()
                    : mgr.blockData(RiftBuilder.seal(theme.style(), role, !e.getKey().alongX()));
            for (int[] c : e.getValue()) world.getBlockAt(ox + c[0], oy + c[1], oz + c[2]).setBlockData(data, false);
        }
    }

    private void telegraph(RoomRuntime r) {
        List<int[]> pts = r.room.type() == RoomType.BOSS && guardian == null
                ? List.of(r.features.guardian) : r.features.spawns;
        for (int[] s : pts) {
            Location l = loc(s).add(0, 0.2, 0);
            world.spawnParticle(Particle.TRIAL_SPAWNER_DETECTION, l, 12, 0.35, 0.1, 0.35, 0.01);
            world.spawnParticle(Particle.OMINOUS_SPAWNING, l.clone().add(0, 1, 0), 6, 0.2, 0.4, 0.2, 0.02);
        }
        Location c = loc(r.features.center);
        world.playSound(c, Sound.BLOCK_TRIAL_SPAWNER_ABOUT_TO_SPAWN_ITEM, 1f, 0.8f);
    }

    private void spawnNextWave(RoomRuntime r) {
        List<WavePlanner.SpawnEntry> list;
        if (!r.pending.isEmpty()) {
            list = new ArrayList<>(r.pending);
            r.pending.clear();
        } else {
            r.wave++;
            if (r.wave >= r.waves.size()) return;
            list = r.waves.get(r.wave).mobs();
        }
        List<int[]> pts = r.features.spawns.isEmpty() ? List.of(r.features.center) : r.features.spawns;
        SplittableRandom rng = new SplittableRandom(seed ^ (r.room.index() * 7919L) ^ r.wave);
        int offset = rng.nextInt(pts.size());
        for (int i = 0; i < list.size(); i++) {
            WavePlanner.SpawnEntry e = list.get(i);
            int[] p = pts.get((offset + i) % pts.size());
            spawn(r, e, loc(p), rng);
        }
        world.playSound(loc(r.features.center), Sound.BLOCK_TRIAL_SPAWNER_SPAWN_MOB, 1f, 0.9f);
        if (r.waves.size() > 1) {
            for (Player p : livingIn(r)) {
                p.sendActionBar(Messages.get("dungeon.room.wave", Text.ph("wave", Math.max(1, r.wave + 1)), Text.ph("waves", r.waves.size())));
            }
        }
    }

    private void spawn(RoomRuntime r, WavePlanner.SpawnEntry e, Location at, SplittableRandom rng) {
        spawn(r, e, at, rng, true);
    }

    private void spawn(RoomRuntime r, WavePlanner.SpawnEntry e, Location at, SplittableRandom rng, boolean loot) {
        int n = activeMembers().size();
        SpawnOptions.Builder b = SpawnOptions.builder()
                .hpScale(RiftScaling.health(tier, n, cfg().healthPerMember(), hpMult))
                .damageScale(RiftScaling.damage(tier, dmgMult))
                .noLoot(true).zone("rift").tag(tag).home(at).leash(Math.max(r.room.halfX(), r.room.halfZ()) + 10);
        if (e.rank() != MobRank.NORMAL) b.rank(e.rank());
        if (e.rank() == MobRank.NORMAL && !affixes.isEmpty()) {
            List<String> fixed = new ArrayList<>();
            for (ModifierEffect.MobAffix a : affixes) if (rng.nextDouble() < a.chance()) fixed.add(a.affix());
            if (!fixed.isEmpty()) b.affixes(fixed);
        }
        MobView v = mgr.mobs().spawn(e.mobId(), at, mobLevel, b.build()).orElse(null);
        if (v == null) return;
        haste(v.entity());
        r.alive.add(v.entity().getUniqueId());
        mgr.trackMob(v.entity().getUniqueId(), new RiftManager.MobRef(this, r.room.index(), e, loot));
    }

    void haste(LivingEntity e) {
        if (speedBonus <= 0) return;
        AttributeInstance a = e.getAttribute(Attribute.MOVEMENT_SPEED);
        if (a == null || a.getModifier(HASTE) != null) return;
        a.addTransientModifier(new AttributeModifier(HASTE, speedBonus, AttributeModifier.Operation.MULTIPLY_SCALAR_1,
                EquipmentSlotGroup.ANY));
    }

    /** Widest body (blocks) that still walks freely round the guardian room and between its columns. */
    static final double GUARDIAN_WIDTH = 4.0;

    private void spawnGuardian(RoomRuntime r) {
        String id = guardianId();
        int n = activeMembers().size();
        SpawnOptions o = SpawnOptions.builder().rank(MobRank.BOSS)
                .hpScale(RiftScaling.bossHealth(tier, n, cfg().healthPerMember(), cfg().bossHealthPerMember(), hpMult))
                .damageScale(RiftScaling.damage(tier, dmgMult)).noLoot(true).zone("rift").tag(tag)
                .home(loc(r.features.guardian)).leash(r.room.halfX() + 2)
                // bosses built for an open field arena come into the closed room at a size they can turn round in
                .scaleMult(mgr.mobs().def(id).map(d -> MobFactory.fit(d, GUARDIAN_WIDTH)).orElse(1.0)).build();
        MobView v = mgr.mobs().spawn(id, loc(r.features.guardian), mobLevel, o).orElse(null);
        if (v == null) {
            mgr.plugin().getLogger().warning("Rift guardian '" + id + "' could not spawn; completing run " + id);
            complete();
            return;
        }
        haste(v.entity());
        guardian = v.entity().getUniqueId();
        if (guardianAt == 0) guardianAt = System.currentTimeMillis();
        world.spawnParticle(Particle.SONIC_BOOM, loc(r.features.guardian).add(0, 1.2, 0), 1);
        world.playSound(loc(r.features.guardian), Sound.ENTITY_WITHER_SPAWN, 0.6f, 1.3f);
        for (Player p : online()) {
            p.showTitle(Title.title(Messages.get("dungeon.boss.title", Text.ph("name", Text.mm(v.name()))),
                    Messages.get("dungeon.boss.subtitle"),
                    Title.Times.times(Duration.ofMillis(200), Duration.ofMillis(2000), Duration.ofMillis(600))));
        }
    }

    private String guardianId() {
        int total = 0;
        for (int w : theme.guardians().values()) total += w;
        int pick = new SplittableRandom(seed ^ 0xB055L).nextInt(Math.max(1, total));
        for (Map.Entry<String, Integer> e : new java.util.TreeMap<>(theme.guardians()).entrySet()) {
            pick -= e.getValue();
            if (pick < 0) return e.getKey();
        }
        return theme.guardians().keySet().iterator().next();
    }

    /** Add waves at 60% and 30% guardian health. A guardian lost without a kill is summoned again. */
    private void guardianPhaseAdds(RoomRuntime r) {
        if (guardian == null) return;
        Entity e = Bukkit.getEntity(guardian);
        if (e == null || !e.isValid()) {
            guardian = null;
            guardianAdds = 0;
            r.spawnAt = System.currentTimeMillis() + 3000;
            return;
        }
        if (e.isDead()) return;
        MobView v = mgr.mobs().mob(e).orElse(null);
        if (v == null || v.maxHealth() <= 0) return;
        double frac = v.health() / v.maxHealth();
        int due = frac <= 0.3 ? 2 : frac <= 0.6 ? 1 : 0;
        if (due <= guardianAdds) return;
        guardianAdds = due;
        int n = activeMembers().size();
        SplittableRandom rng = new SplittableRandom(seed ^ due);
        int count = Math.min(cfg().waves().maxPerWave(), 2 + n);
        List<int[]> pts = r.features.spawns;
        for (int i = 0; i < count && !pts.isEmpty(); i++) {
            String id = theme.normals().get(rng.nextInt(theme.normals().size()));
            spawn(r, new WavePlanner.SpawnEntry(id, MobRank.NORMAL), loc(pts.get((i * 3 + due) % pts.size())), rng, false);
        }
        broadcast("dungeon.boss.adds");
    }

    /** Despawns the room's enemies and opens it; the remaining enemies come back when someone returns. */
    private void reset(RoomRuntime r) {
        for (UUID u : List.copyOf(r.alive)) {
            RiftManager.MobRef ref = mgr.forgetMob(u);
            Entity e = Bukkit.getEntity(u);
            if (e != null) mgr.mobs().despawn(e);
            if (ref != null) r.pending.add(ref.entry());
        }
        r.alive.clear();
        for (MobView v : mgr.mobs().near(loc(r.features.center), Math.max(r.room.halfX(), r.room.halfZ()) + 3)) {
            if (tag.equals(v.tag())) mgr.mobs().despawn(v.entity());
        }
        if (r.room.type() == RoomType.BOSS && guardian != null) {
            Entity g = Bukkit.getEntity(guardian);
            if (g != null) mgr.mobs().despawn(g);
            guardian = null;
            guardianAdds = 0;
            r.pending.clear();
        }
        r.phase = RoomRuntime.Phase.IDLE;
        r.spawnAt = 0;
        r.telegraphed = false;
        r.emptySince = 0;
        setDoors(r, null);
        if (hazards != null) hazards.roomEnded(r);
        broadcast("dungeon.room.reset");
    }

    private void clearRoom(RoomRuntime r) {
        r.phase = RoomRuntime.Phase.CLEARED;
        setDoors(r, null);
        if (hazards != null) hazards.roomEnded(r);
        Location c = loc(r.features.center);
        world.playSound(c, Sound.BLOCK_TRIAL_SPAWNER_OPEN_SHUTTER, 1f, 1f);
        world.spawnParticle(Particle.TRIAL_SPAWNER_DETECTION, c.clone().add(0, 0.3, 0), 40, 2.5, 0.2, 2.5, 0.02);
        for (Player p : online()) {
            mgr.toast(p, Toast.Kind.INFO, Messages.get("dungeon.room.cleared", Text.ph("meter", meterPercent())), "rift.room");
        }
        checkMeterFallback();
    }

    /** All fighting rooms but the guardian's cleared: open the door even if splits or resets cost points. */
    private void checkMeterFallback() {
        if (bossOpen) return;
        boolean all = true;
        for (RoomRuntime r : rooms) {
            if (r.room.type().combat && r.room.type() != RoomType.BOSS && r.phase != RoomRuntime.Phase.CLEARED) {
                all = false;
                break;
            }
        }
        if (all) meter = Math.max(meter, meterTarget);
        if (meter >= meterTarget) openBoss();
    }

    void addMeter(int points) {
        if (points <= 0) return;
        meter += points;
        if (!bossOpen && meter >= meterTarget) openBoss();
    }

    private void openBoss() {
        if (bossOpen || !built) return;
        bossOpen = true;
        meter = Math.max(meter, meterTarget);
        RoomRuntime boss = rooms[layout.boss().index()];
        setDoors(boss, null);
        Location c = loc(boss.features.center);
        world.playSound(c, Sound.BLOCK_END_PORTAL_SPAWN, 0.8f, 1.2f);
        for (Player p : online()) {
            p.playSound(p.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 0.8f, 1.2f);
            mgr.toast(p, Toast.Kind.QUEST, Messages.get("dungeon.boss.door_open"), "rift.boss");
        }
        broadcast("dungeon.boss.door_open_chat");
        mgr.markerBoss(this, c);
    }

    // ------------------------------------------------------------------ kills, interactions

    void onKill(UUID uuid, RiftManager.MobRef ref, Location where, Collection<UUID> contributors) {
        RoomRuntime r = rooms[ref.room()];
        r.alive.remove(uuid);
        addMeter(WavePlanner.points(ref.entry().rank()));
        if (!ref.loot()) return;
        String table = ref.entry().rank() == MobRank.NORMAL ? cfg().normalTable() : cfg().eliteTable();
        long now = System.currentTimeMillis();
        for (RunMember m : members.values()) {
            if (!m.present || !m.online) continue;
            Player p = Bukkit.getPlayer(m.uuid);
            if (p == null || p.isDead() || p.getWorld() != world) continue;
            boolean active = contributors.contains(m.uuid) || now - m.lastActiveAt <= cfg().activityWindowMillis();
            if (!active || p.getLocation().distanceSquared(where) > 40 * 40) continue;
            mgr.dropLoot(table, p, where, rewardItemLevel(m), tier);
        }
    }

    void onGuardianKilled() {
        guardian = null;
        complete();
    }

    int rewardItemLevel(RunMember m) {
        return RiftScaling.rewardItemLevel(m.level, tier, cfg().ascendThreshold(), cfg().maxItemLevel());
    }

    /** Lever pulled in the lever room. Returns true when the click was consumed. */
    boolean lever(Player p, RoomRuntime r, int index) {
        if (r.solved || state != State.RUNNING) return true;
        int[] order = r.features.leverOrder;
        int[] pos = r.features.levers.get(index);
        // a lever already pulled in this attempt (held right click, double click) is not a wrong guess
        for (int i = 0; i < r.puzzleStep; i++) if (order[i] == index) return true;
        if (order[r.puzzleStep] == index) {
            r.puzzleStep++;
            world.getBlockAt(ox + pos[0], oy + pos[1], oz + pos[2]).setBlockData(
                    mgr.blockData(RiftBuilder.lever(r.features.chestFacing, true)), false);
            world.playSound(loc(pos), Sound.BLOCK_NOTE_BLOCK_CHIME, 1f, 0.8f + r.puzzleStep * 0.2f);
            if (r.puzzleStep >= order.length) solve(r);
            return true;
        }
        r.puzzleStep = 0;
        for (int[] l : r.features.levers) {
            world.getBlockAt(ox + l[0], oy + l[1], oz + l[2]).setBlockData(
                    mgr.blockData(RiftBuilder.lever(r.features.chestFacing, false)), false);
        }
        world.playSound(loc(pos), Sound.BLOCK_NOTE_BLOCK_BASS, 1f, 0.5f);
        world.spawnParticle(Particle.SMOKE, loc(pos).add(0, 0.5, 0), 10, 0.2, 0.2, 0.2, 0.01);
        mgr.sting(p);
        p.sendActionBar(Messages.get("dungeon.puzzle.wrong"));
        return true;
    }

    private void solve(RoomRuntime r) {
        r.solved = true;
        int[] c = r.features.chest;
        world.getBlockAt(ox + c[0], oy + c[1], oz + c[2]).setBlockData(
                mgr.blockData(RiftBuilder.chest(theme.style(), r.features.chestFacing)), false);
        world.spawnParticle(Particle.TRIAL_SPAWNER_DETECTION, loc(c).add(0, 0.5, 0), 30, 0.5, 0.3, 0.5, 0.02);
        world.playSound(loc(c), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.7f, 1.2f);
        addMeter((int) Math.round(meterTarget * cfg().puzzleBonus()));
        for (Player p : online()) mgr.toast(p, Toast.Kind.QUEST, Messages.get("dungeon.puzzle.solved",
                Text.ph("meter", meterPercent())), "rift.puzzle");
    }

    /** Personal chest roll (treasure vault, solved lever room). */
    boolean chest(Player p, RoomRuntime r) {
        if (r.room.type() == RoomType.PUZZLE && !r.solved) return false;
        RunMember m = members.get(p.getUniqueId());
        if (m == null || !m.present || state != State.RUNNING && state != State.COMPLETE) return true;
        // the vault opens once the room guarding it (the elite room) is cleared
        int guard = r.room.parent();
        if (r.room.type() == RoomType.TREASURE && guard >= 0 && rooms[guard].room.type().combat
                && rooms[guard].phase != RoomRuntime.Phase.CLEARED) {
            p.sendActionBar(Messages.get("dungeon.chest.locked"));
            return true;
        }
        if (!r.chestOpened.add(p.getUniqueId())) {
            p.sendActionBar(Messages.get("dungeon.chest.taken"));
            return true;
        }
        String table = r.room.type() == RoomType.TREASURE ? cfg().treasureTable() : cfg().puzzleTable();
        Location at = loc(r.features.chest).add(0, 1, 0);
        mgr.dropLoot(table, p, at, rewardItemLevel(m), tier);
        p.playSound(at, Sound.BLOCK_CHEST_OPEN, 0.8f, 1.1f);
        world.spawnParticle(Particle.WAX_ON, at, 12, 0.3, 0.2, 0.3, 0.05);
        return true;
    }

    // ------------------------------------------------------------------ deaths, leaving

    void onDeath(Player p) {
        RunMember m = members.get(p.getUniqueId());
        if (m == null || !m.present || state != State.RUNNING) return;
        m.deaths++;
        penaltyMillis += cfg().deathPenalty() * 1000L;
        broadcast("dungeon.run.death", Text.ph("name", m.name), Text.ph("seconds", cfg().deathPenalty()));
    }

    /** The member leaves on purpose or by teleporting out: forfeit. */
    void forfeit(RunMember m, boolean teleport) {
        if (!m.present) return;
        m.present = false;
        mgr.release(m.uuid, this);
        Player p = Bukkit.getPlayer(m.uuid);
        if (p != null) {
            if (bar != null) p.hideBossBar(bar);
            mgr.statsDirty(p);
            mgr.clearMarkers(p);
            if (teleport && p.getWorld() == world) p.teleportAsync(m.returnTo);
        }
        if (state == State.RUNNING || state == State.PREPARING) {
            broadcast("dungeon.run.left", Text.ph("name", m.name));
            if (m.opener && state == State.RUNNING) depleteOpener(m);
            if (presentCount() == 0) fail(false);
        }
    }

    private void depleteOpener(RunMember m) {
        mgr.adjustKeystone(m, k -> gg.resona.dungeon.logic.KeystoneRules.afterOvertime(k, tier, true));
    }

    void onQuit(RunMember m) {
        if (state == State.PREPARING) {
            forfeit(m, false);
            return;
        }
        m.online = false;
        m.disconnectedAt = System.currentTimeMillis();
        broadcast("dungeon.run.disconnected", Text.ph("name", m.name),
                Text.ph("seconds", cfg().disconnectGrace()));
    }

    void onRejoin(Player p, RunMember m) {
        m.online = true;
        m.rejoining = true;
        mgr.markReturn(p, m.returnTo);
        p.teleportAsync(respawnPoint(m.index)).whenComplete((ok, err) -> {
            m.rejoining = false;
            if (!m.present || state == State.CLOSED) return;
            if (!p.isOnline() || !m.online) return; // dropped again mid-teleport: the grace window still applies
            if (err != null || !Boolean.TRUE.equals(ok) || p.getWorld() != world) {
                forfeit(m, false);
                return;
            }
            if (bar != null) p.showBossBar(bar);
            mgr.statsDirty(p);
            Messages.send(p, "dungeon.run.rejoined");
            broadcast("dungeon.run.rejoined_party", Text.ph("name", m.name));
        });
    }

    // ------------------------------------------------------------------ end

    private void complete() {
        if (state != State.RUNNING) return;
        state = State.COMPLETE;
        finishedAt = System.currentTimeMillis();
        closeAt = finishedAt + cfg().exitCountdown() * 1000L;
        RoomRuntime boss = rooms[layout.boss().index()];
        boss.phase = RoomRuntime.Phase.CLEARED;
        setDoors(boss, null);
        if (hazards != null) hazards.stop();
        mgr.mobs().despawnTagged(tag);
        if (bar != null) {
            bar.color(BossBar.Color.GREEN);
            bar.progress(1f);
            bar.name(Messages.get("dungeon.bar.complete", Text.ph("theme", themeName()), Text.ph("tier", tier),
                    Text.ph("time", clock(elapsed(finishedAt)))));
        }
        for (Player p : online()) mgr.statsDirty(p);
        mgr.rewards().complete(this);
        mgr.records().finished(this, true);
    }

    void fail(boolean timeout) {
        if (state == State.CLOSED || state == State.FAILED) return;
        boolean wasRunning = state == State.RUNNING;
        state = State.FAILED;
        finishedAt = System.currentTimeMillis();
        closeAt = finishedAt + (wasRunning ? 10_000 : 0);
        if (hazards != null) hazards.stop();
        mgr.mobs().despawnTagged(tag);
        if (timeout) {
            // an opener who already left (forfeit, grace expired) paid for it then
            RunMember op = members.get(opener);
            if (op != null && op.present) depleteOpener(op);
        }
        if (wasRunning) for (Player p : online()) mgr.statsDirty(p);
        if (bar != null) {
            bar.color(BossBar.Color.RED);
            bar.name(Messages.get("dungeon.bar.failed", Text.ph("theme", themeName()), Text.ph("tier", tier)));
        }
        if (wasRunning) mgr.records().finished(this, false);
        else close();
    }

    /** Sends everyone out and clears the instance. Idempotent. */
    void close() {
        if (state == State.CLOSED) return;
        state = State.CLOSED;
        for (RunMember m : members.values()) {
            Player p = Bukkit.getPlayer(m.uuid);
            mgr.release(m.uuid, this);
            if (p == null) continue;
            if (bar != null) p.hideBossBar(bar);
            mgr.clearMarkers(p);
            if (m.present && p.getWorld() == world) p.teleportAsync(m.returnTo);
            m.present = false;
            mgr.statsDirty(p);
        }
        mgr.closed(this);
    }

    /** Server stop: synchronous teleport out, no rewards, no keystone change. */
    void shutdown() {
        state = State.CLOSED;
        for (RunMember m : members.values()) {
            Player p = Bukkit.getPlayer(m.uuid);
            if (p == null) continue;
            if (bar != null) p.hideBossBar(bar);
            if (p.getWorld() == world) p.teleport(m.returnTo);
        }
    }

    // ------------------------------------------------------------------ presentation

    Component themeName() {
        return Text.mm(theme.name()).color(Text.color(theme.color()));
    }

    Component modifierNames() {
        if (modifiers.isEmpty()) return Messages.get("dungeon.modifier.none");
        Component out = Component.empty();
        for (int i = 0; i < modifiers.size(); i++) {
            if (i > 0) out = out.append(Messages.get("dungeon.modifier.separator"));
            ModifierDef m = modifiers.get(i);
            out = out.append(Text.mm(m.name()).color(Text.color(m.color())));
        }
        return out;
    }

    int meterPercent() {
        return (int) Math.min(100, Math.floor(meter * 100.0 / Math.max(1, meterTarget)));
    }

    double meterFraction() {
        return Math.min(1, meter / (double) Math.max(1, meterTarget));
    }

    private void updateBar() {
        if (bar == null) return;
        long now = System.currentTimeMillis();
        long el = elapsed(now);
        boolean over = el > limitMillis;
        if (over) {
            bar.color(BossBar.Color.RED);
            bar.name(Messages.get("dungeon.bar.overtime", Text.ph("theme", themeName()), Text.ph("tier", tier),
                    Text.ph("over", clock(el - limitMillis)), Text.ph("meter", meterPercent())));
        } else {
            bar.color(bossOpen ? BossBar.Color.YELLOW : BossBar.Color.PURPLE);
            bar.name(Messages.get(bossOpen ? "dungeon.bar.guardian" : "dungeon.bar.running", Text.ph("theme", themeName()),
                    Text.ph("tier", tier), Text.ph("time", clock(limitMillis - el)), Text.ph("meter", meterPercent())));
        }
        bar.progress((float) meterFraction());
    }

    /**
     * Clock milestones as HUD notifications: half and a quarter of the limit left, the last minute, overtime. The boss
     * bar carries the live clock, but the HUD can push it out of view on small screens, so these never depend on it.
     */
    private void timeWarnings(long elapsed) {
        long left = limitMillis - elapsed;
        int due = left <= 0 ? 4 : left <= 60_000 ? 3 : left <= limitMillis / 4 ? 2 : left <= limitMillis / 2 ? 1 : 0;
        if (due <= timeWarned) return;
        timeWarned = due;
        if (due == 4) {
            broadcast("dungeon.time.overtime_chat", Text.ph("cap", clock(cfg().overtimeCap() * 1000L)));
            for (Player p : online()) {
                mgr.toast(p, Toast.Kind.WARN, Messages.get("dungeon.time.overtime"), "rift.time");
                p.playSound(p.getLocation(), Sound.BLOCK_BELL_RESONATE, 0.7f, 0.6f);
            }
            return;
        }
        Component text = Messages.get(due == 3 ? "dungeon.time.last_minute" : "dungeon.time.left",
                Text.ph("time", clock(left)), Text.ph("meter", meterPercent()));
        for (Player p : online()) {
            mgr.toast(p, due == 3 ? Toast.Kind.WARN : Toast.Kind.INFO, text, "rift.time");
            if (due == 3) p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_BELL, 0.7f, 0.8f);
        }
    }

    private void ambient() {
        if (theme.ambient() == null) return;
        Particle particle = mgr.ambient(theme.ambient());
        if (particle == null) return;
        for (Player p : online()) {
            if (p.getWorld() != world) continue;
            Location l = p.getLocation();
            p.spawnParticle(particle, l.getX(), l.getY() + 2, l.getZ(), 4, 6, 2.5, 6, 0.01);
        }
    }

    void broadcast(String key, net.kyori.adventure.text.minimessage.tag.resolver.TagResolver... resolvers) {
        for (Player p : online()) Messages.send(p, key, resolvers);
    }

    Location loc(int[] p) {
        return new Location(world, ox + p[0] + 0.5, oy + p[1], oz + p[2] + 0.5);
    }

    static String clock(long millis) {
        long s = Math.max(0, millis) / 1000;
        return String.format("%d:%02d", s / 60, s % 60);
    }

    RiftRunView view() {
        List<UUID> ids = new ArrayList<>();
        for (RunMember m : members.values()) if (m.present) ids.add(m.uuid);
        List<String> mods = new ArrayList<>();
        for (ModifierDef m : modifiers) mods.add(m.id());
        return new RiftRunView(id, theme.id(), tier, state.name(), elapsed(System.currentTimeMillis()), limitMillis,
                meterFraction(), ids, mods);
    }

    /**
     * Admin viewpoint of a room: by a doorless wall, looking across the room centre. Null before the
     * layout exists or for an unknown index.
     */
    Location viewpoint(int index) {
        if (layout == null || index < 0 || index >= layout.rooms().size()) return null;
        RiftLayout.Room r = layout.rooms().get(index);
        // the middle of a doorless wall (free of pillars and door paths), a little above head height
        Side wall = Side.SOUTH;
        for (Side s : Side.values()) {
            if (!r.doors().containsKey(s)) {
                wall = s;
                break;
            }
        }
        int d = r.wallOffset(wall) - 2;
        double x = ox + r.cx() + wall.dx * d + 0.5, z = oz + r.cz() + wall.dz * d + 0.5;
        return new Location(world, x, oy + 2, z, yaw(wall.opposite()), 12);
    }

    List<String> describeRooms() {
        List<String> out = new ArrayList<>();
        if (layout == null || rooms == null) return out;
        for (RoomRuntime r : rooms) {
            out.add(r.room.index() + " " + r.room.type().name().toLowerCase(java.util.Locale.ROOT) + " " + r.phase.name().toLowerCase(java.util.Locale.ROOT)
                    + " " + (2 * r.room.halfX() + 1) + "x" + (2 * r.room.halfZ() + 1) + " h" + r.room.height());
        }
        return out;
    }

    /** Room index at a world location, or -1. */
    int roomAt(Location l) {
        if (layout == null || l.getWorld() != world) return -1;
        return layout.roomAt(l.getX() - ox, l.getZ() - oz);
    }

    boolean contains(Location l) {
        if (layout == null || l.getWorld() != world) return false;
        int[] b = layout.bounds();
        double x = l.getX() - ox, z = l.getZ() - oz;
        return x >= b[0] - 2 && x <= b[2] + 3 && z >= b[1] - 2 && z <= b[3] + 3;
    }

    void forEachRoom(java.util.function.Consumer<RoomRuntime> c) {
        if (rooms != null) for (RoomRuntime r : rooms) c.accept(r);
    }

    Iterator<RunMember> memberIterator() {
        return members.values().iterator();
    }
}
