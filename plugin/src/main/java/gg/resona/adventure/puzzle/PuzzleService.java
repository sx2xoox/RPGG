package gg.resona.adventure.puzzle;

import gg.resona.adventure.Adv;
import gg.resona.adventure.Sites;
import gg.resona.adventure.content.AdventureValidator;
import gg.resona.adventure.data.AdventureData;
import gg.resona.adventure.event.ActiveEvent;
import gg.resona.adventure.fx.Displays;
import gg.resona.adventure.logic.BeamGrid;
import gg.resona.adventure.logic.Bearing;
import gg.resona.adventure.logic.DayClock;
import gg.resona.adventure.logic.SequenceLock;
import gg.resona.adventure.model.PuzzleDef;
import gg.resona.adventure.model.PuzzleType;
import gg.resona.core.balance.Balance;
import gg.resona.core.balance.Balance.MobRank;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.hud.Toast;
import gg.resona.npc.DialogueService;
import gg.resona.profile.PlayerSession;
import gg.resona.progression.codex.CodexService;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Environment puzzles. A puzzle's devices exist only while someone is within {@code activation-radius} of its site;
 * the state is shared by everyone there and resets after {@code idle-reset-seconds} without input. On a solve every
 * player who touched a device, and their party members within {@code credit-radius}, get credit: the first solve pays the first-solve
 * chest (and lore, and the hidden-place clue), later solves pay the daily chest once a day.
 */
public final class PuzzleService {

    private static final Particle.DustOptions BEAM = new Particle.DustOptions(Color.fromRGB(0xFFE6A0), 0.9f);
    private static final Particle.DustOptions SOLVED = new Particle.DustOptions(Color.fromRGB(0x7FE3E0), 1.4f);
    /** Note pitches (0..24 note block steps) to playback pitch. */
    private static float pitch(int note) {
        return (float) Math.pow(2, (Math.clamp(note, 0, 24) - 12) / 12.0);
    }

    private final Adv adv;
    private final Sites sites;
    private final Map<String, Site> live = new LinkedHashMap<>();
    private final Map<String, Location> origins = new HashMap<>();
    private final Map<String, Long> resolvedAt = new HashMap<>();
    private long nextScan;

    public PuzzleService(Adv adv, Sites sites) {
        this.adv = adv;
        this.sites = sites;
    }

    private final class Device {
        final PuzzleDef.Element el;
        final int index;
        final Location at;
        final List<Entity> parts = new ArrayList<>();
        Interaction hitbox;
        ItemDisplay main;

        Device(PuzzleDef.Element el, int index, Location at) {
            this.el = el;
            this.index = index;
            this.at = at;
        }
    }

    final class Site {
        final PuzzleDef def;
        final Location origin;
        final String owner;
        final List<Device> devices = new ArrayList<>();
        final Set<UUID> touched = new HashSet<>();
        final Map<UUID, Integer> standing = new HashMap<>();
        final Map<BeamGrid.Cell, Integer> mirrors = new HashMap<>();
        final List<Entity> beam = new ArrayList<>();
        SequenceLock lock;
        long lastInput;
        long solvedUntil;
        long playingUntil;
        int mistakes;

        Site(PuzzleDef def, Location origin) {
            this.def = def;
            this.origin = origin;
            this.owner = "puz:" + def.id();
            if (def.type() != PuzzleType.LIGHT_BEAM) lock = new SequenceLock(def.solution());
        }
    }

    // ------------------------------------------------------------------ site lookup

    /** Where a puzzle is, re-resolving at most every 30 s (anchors may appear when a builder pastes a site). */
    public @Nullable Location origin(PuzzleDef def, long now) {
        Long at = resolvedAt.get(def.id());
        if (at == null || now - at > 30_000) {
            resolvedAt.put(def.id(), now);
            Location l = sites.resolve(def.site(), "puzzle." + def.id());
            if (l == null) origins.remove(def.id());
            else origins.put(def.id(), l);
        }
        Location l = origins.get(def.id());
        return l == null ? null : l.clone();
    }

    public void forgetOrigin(String id) {
        resolvedAt.remove(id);
        origins.remove(id);
        Site s = live.remove(id);
        if (s != null) despawn(s);
    }

    public boolean isLive(String id) {
        return live.containsKey(id);
    }

    // ------------------------------------------------------------------ ticking

    /** Once a second: spawn sites with players near, remove empty ones, idle resets. */
    public void tick(long now) {
        if (now >= nextScan) {
            nextScan = now + 3000;
            double r = adv.config.puzzleActivation();
            for (PuzzleDef def : adv.puzzles.all()) {
                Location o = origin(def, now);
                boolean near = false;
                if (o != null) {
                    for (Player p : o.getWorld().getPlayers()) {
                        double dx = p.getX() - o.getX(), dz = p.getZ() - o.getZ();
                        if (dx * dx + dz * dz <= r * r) {
                            near = true;
                            break;
                        }
                    }
                }
                Site s = live.get(def.id());
                if (near && s == null && o.getWorld().isChunkLoaded(o.getBlockX() >> 4, o.getBlockZ() >> 4)) spawn(def, o);
                else if (!near && s != null) {
                    live.remove(def.id());
                    despawn(s);
                }
            }
        }
        for (Site s : live.values()) {
            if (s.solvedUntil > 0) {
                if (now >= s.solvedUntil) reset(s, false);
                else s.origin.getWorld().spawnParticle(Particle.DUST, s.origin.clone().add(0, 1.5, 0), 6, 2, 0.6, 2, 0, SOLVED);
                continue;
            }
            if (s.lastInput > 0 && now - s.lastInput > adv.config.puzzleIdleReset() * 1000L) reset(s, true);
            if (s.def.type() == PuzzleType.LIGHT_BEAM) drawBeamParticles(s);
            else if (s.def.type() == PuzzleType.PRESSURE_PLATES) {
                for (Device d : s.devices) {
                    if (d.el.role().equals("clue")) {
                        d.at.getWorld().spawnParticle(Particle.ENCHANT, d.at.clone().add(0, 1.2, 0), 2, 0.2, 0.2, 0.2, 0.4);
                    }
                }
            }
        }
    }

    /** Every 4 ticks: plate stepping. */
    public void fastTick(long now) {
        for (Site s : live.values()) {
            if (s.def.type() != PuzzleType.PRESSURE_PLATES || s.solvedUntil > 0) continue;
            for (Player p : s.origin.getWorld().getNearbyPlayers(s.origin, 24)) {
                Device on = null;
                for (Device d : s.devices) {
                    if (!d.el.role().equals("plate")) continue;
                    if (Math.abs(p.getX() - d.at.getX()) <= 0.6 && Math.abs(p.getZ() - d.at.getZ()) <= 0.6
                            && Math.abs(p.getY() - d.at.getY()) <= 0.8) {
                        on = d;
                        break;
                    }
                }
                Integer was = s.standing.get(p.getUniqueId());
                if (on == null) {
                    s.standing.remove(p.getUniqueId());
                } else if (was == null || was != on.index) {
                    s.standing.put(p.getUniqueId(), on.index);
                    press(s, on, p, now);
                }
            }
        }
    }

    // ------------------------------------------------------------------ spawning

    private Location place(Site s, PuzzleDef.Element el) {
        double x = s.origin.getX() + el.x(), z = s.origin.getZ() + el.z();
        if (!Double.isNaN(el.y())) {
            double baseY = Double.isNaN(s.origin.getY()) ? groundY(s.origin) : s.origin.getY();
            return new Location(s.origin.getWorld(), Math.floor(x) + 0.5, baseY + el.y(), Math.floor(z) + 0.5);
        }
        Location g = ActiveEvent.ground(s.origin.getWorld(), x, z);
        if (g != null) return g;
        return new Location(s.origin.getWorld(), Math.floor(x) + 0.5, groundY(s.origin), Math.floor(z) + 0.5);
    }

    private static double groundY(Location o) {
        Location g = ActiveEvent.ground(o.getWorld(), o.getX(), o.getZ());
        if (g != null) return g.getY();
        return o.getWorld().getHighestBlockYAt(o.getBlockX(), o.getBlockZ()) + 1;
    }

    private void spawn(PuzzleDef def, Location origin) {
        Location o = origin.clone();
        if (Double.isNaN(o.getY())) o.setY(groundY(o));
        Site s = new Site(def, o);
        int bell = 0, plate = 0;
        for (PuzzleDef.Element el : def.elements()) {
            int idx = switch (el.role()) {
                case "bell" -> bell++;
                case "plate" -> plate++;
                default -> -1;
            };
            Device d = new Device(el, idx, place(s, el));
            build(s, d);
            s.devices.add(d);
            if (el.role().equals("mirror")) s.mirrors.put(AdventureValidator.cell(el), el.value() & 1);
        }
        live.put(def.id(), s);
        if (def.type() == PuzzleType.LIGHT_BEAM) redrawBeam(s);
    }

    private void build(Site s, Device d) {
        Location at = d.at;
        switch (d.el.role()) {
            case "bell" -> {
                // a bell hung from a wooden frame; the bell (pivot at its crown) sways when it rings
                ItemDisplay frame = add(s, d, Displays.item(at.clone().add(0, 0.5, 0), Displays.model("adventure/puzzle_bell_frame", Material.OAK_FENCE), 1.0f, s.owner));
                frame.setRotation(at.getYaw(), 0);
                d.main = add(s, d, Displays.item(at.clone().add(0, 1.55, 0), Displays.model("adventure/puzzle_bell", Material.BELL), 1.0f, s.owner));
                d.main.setRotation(at.getYaw(), 0);
                d.hitbox = add(s, d, Displays.hitbox(at, 0.9f, 2.2f, s.owner));
            }
            case "listen" -> {
                d.main = add(s, d, Displays.item(at.clone().add(0, 0.6, 0), Displays.model("adventure/listening_stone", Material.LODESTONE), 1.0f, s.owner));
                d.hitbox = add(s, d, Displays.hitbox(at, 1.0f, 1.3f, s.owner));
                add(s, d, Displays.text(at.clone().add(0, 1.7, 0), Messages.get("adventure.puzzle.listen_plate"), 0.7f, s.owner));
            }
            case "plate" -> {
                // the rune_plate models are flat slabs drawn just above the ground line
                d.main = add(s, d, Displays.item(at.clone().add(0, 0.04, 0), Displays.model("adventure/rune_plate_" + Math.clamp(d.el.value(), 1, 6), Material.POLISHED_TUFF_SLAB), 1.0f, s.owner));
            }
            case "clue" -> {
                d.main = add(s, d, Displays.item(at.clone().add(0, 0.7, 0), Displays.model("adventure/clue_tablet", Material.CHISELED_TUFF), 1.0f, s.owner));
                d.hitbox = add(s, d, Displays.hitbox(at, 1.0f, 1.5f, s.owner));
            }
            case "emitter" -> {
                d.main = add(s, d, Displays.item(at.clone().add(0, 0.6, 0), Displays.model("adventure/beam_emitter", Material.END_ROD), 1.0f, s.owner));
                Displays.animate(d.main, new Vector3f(), -90f * d.el.value(), 1.0f, 1);
            }
            case "mirror" -> {
                d.main = add(s, d, Displays.item(at.clone().add(0, 0.75, 0), Displays.model("adventure/beam_mirror", Material.GLASS_PANE), 1.0f, s.owner));
                Displays.animate(d.main, new Vector3f(), mirrorYaw(d.el.value() & 1), 1.0f, 1);
                d.hitbox = add(s, d, Displays.hitbox(at, 1.0f, 1.6f, s.owner));
            }
            case "target" -> {
                d.main = add(s, d, Displays.item(at.clone().add(0, 0.7, 0), Displays.model("adventure/beam_target", Material.AMETHYST_CLUSTER), 1.0f, s.owner));
            }
            case "blocker" -> {
                d.main = add(s, d, Displays.item(at.clone().add(0, 0.6, 0), Displays.model("adventure/beam_blocker", Material.MOSSY_COBBLESTONE_WALL), 1.0f, s.owner));
            }
            default -> {
            }
        }
    }

    private <E extends Entity> E add(Site s, Device d, E e) {
        d.parts.add(e);
        return e;
    }

    /** '/' runs south-west to north-east. */
    private static float mirrorYaw(int state) {
        return state == 0 ? 45f : -45f;
    }

    private void despawn(Site s) {
        for (Device d : s.devices) for (Entity e : d.parts) Displays.remove(e);
        for (Entity e : s.beam) Displays.remove(e);
        s.devices.clear();
        s.beam.clear();
    }

    public void cleanup() {
        for (Site s : live.values()) despawn(s);
        live.clear();
    }

    /** Whether an owner tag belongs to a live puzzle (entity sweep). */
    public boolean live(String owner) {
        return owner != null && owner.startsWith("puz:") && live.containsKey(owner.substring(4));
    }

    // ------------------------------------------------------------------ input

    /** Right-click on a device hitbox. True when it was one of ours. */
    public boolean onInteract(Player p, Entity e, long now) {
        String owner = Displays.owner(e);
        if (owner == null || !owner.startsWith("puz:")) return false;
        Site s = live.get(owner.substring(4));
        if (s == null) return true;
        for (Device d : s.devices) {
            if (!e.equals(d.hitbox)) continue;
            switch (d.el.role()) {
                case "listen" -> playMelody(s, now);
                case "clue" -> showClue(s, p);
                case "bell" -> press(s, d, p, now);
                case "mirror" -> turnMirror(s, d, p, now);
                default -> {
                }
            }
            return true;
        }
        return true;
    }

    private void playMelody(Site s, long now) {
        if (now < s.playingUntil || s.solvedUntil > 0) return;
        List<Device> bells = s.devices.stream().filter(d -> d.el.role().equals("bell")).toList();
        long step = 14; // ticks between notes
        s.playingUntil = now + s.def.solution().size() * step * 50 + 400;
        int i = 0;
        for (int idx : s.def.solution()) {
            if (idx < 0 || idx >= bells.size()) continue;
            Device b = bells.get(idx);
            Bukkit.getScheduler().runTaskLater(adv.plugin, () -> {
                if (live.get(s.def.id()) == s) ring(b, 0.6f);
            }, 10 + i * step);
            i++;
        }
    }

    private void ring(Device bell, float volume) {
        Location at = bell.at.clone().add(0, 1.6, 0);
        at.getWorld().playSound(Sound.sound(org.bukkit.Sound.BLOCK_NOTE_BLOCK_BELL, Sound.Source.BLOCK, volume * 2f, pitch(bell.el.value())),
                at.getX(), at.getY(), at.getZ());
        at.getWorld().playSound(Sound.sound(org.bukkit.Sound.BLOCK_BELL_RESONATE, Sound.Source.BLOCK, volume * 0.4f, pitch(bell.el.value())),
                at.getX(), at.getY(), at.getZ());
        at.getWorld().spawnParticle(Particle.NOTE, at.clone().add(0, 0.6, 0), 1, 0, 0, 0, bell.el.value() / 24.0);
        if (bell.main != null && bell.main.isValid()) {
            ItemDisplay m = bell.main;
            Displays.animate(m, new Vector3f(), 0, 1.0f, 1);
            m.setInterpolationDelay(0);
            m.setInterpolationDuration(4);
            m.setTransformation(new Transformation(new Vector3f(), new Quaternionf(new AxisAngle4f((float) Math.toRadians(18), 1, 0, 0)),
                    new Vector3f(1f), new Quaternionf()));
            Bukkit.getScheduler().runTaskLater(adv.plugin, () -> {
                if (!m.isValid()) return;
                m.setInterpolationDelay(0);
                m.setInterpolationDuration(8);
                m.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(1f), new Quaternionf()));
            }, 4L);
        }
    }

    private void showClue(Site s, Player p) {
        Messages.send(p, "adventure.puzzle.clue.head", Text.ph("name", Text.mm(s.def.name())));
        for (String line : s.def.hint()) Messages.send(p, "adventure.puzzle.clue.line", Text.ph("line", Text.mm(line)));
        p.playSound(Sound.sound(org.bukkit.Sound.ITEM_BOOK_PAGE_TURN, Sound.Source.PLAYER, 1f, 1f));
    }

    private void press(Site s, Device d, Player p, long now) {
        if (s.solvedUntil > 0 || now < s.playingUntil) return;
        s.touched.add(p.getUniqueId());
        s.lastInput = now;
        if (d.el.role().equals("bell")) ring(d, 1f);
        else plateFx(d, true);
        SequenceLock.Result r = s.lock.press(d.index);
        switch (r) {
            case WRONG -> {
                s.mistakes++;
                Location at = d.at.clone().add(0, 1, 0);
                at.getWorld().playSound(Sound.sound(org.bukkit.Sound.BLOCK_NOTE_BLOCK_DIDGERIDOO, Sound.Source.BLOCK, 1f, 0.6f),
                        at.getX(), at.getY(), at.getZ());
                at.getWorld().spawnParticle(Particle.SMOKE, at, 10, 0.3, 0.3, 0.3, 0.01);
                Bukkit.getScheduler().runTaskLater(adv.plugin, () -> {
                    for (Device x : s.devices) if (x.el.role().equals("plate")) plateFx(x, false);
                }, 10L);
                p.sendActionBar(Messages.get("adventure.puzzle.wrong." + s.def.type().id()));
            }
            case SOLVED -> solve(s, now);
            case PROGRESS -> p.sendActionBar(Messages.get("adventure.puzzle.progress", Text.ph("done", s.lock.progress()),
                    Text.ph("total", s.lock.length())));
            default -> {
            }
        }
    }

    private void plateFx(Device d, boolean lit) {
        if (d.main == null || !d.main.isValid()) return;
        d.main.setGlowing(lit);
        d.main.setGlowColorOverride(Color.fromRGB(0x7FE3E0));
        d.main.setBrightness(lit ? new Display.Brightness(15, 15) : null);
        if (lit) {
            d.at.getWorld().playSound(Sound.sound(org.bukkit.Sound.BLOCK_STONE_PRESSURE_PLATE_CLICK_ON, Sound.Source.BLOCK, 1f, 0.8f),
                    d.at.getX(), d.at.getY(), d.at.getZ());
        }
    }

    private void turnMirror(Site s, Device d, Player p, long now) {
        if (s.solvedUntil > 0) return;
        s.touched.add(p.getUniqueId());
        s.lastInput = now;
        BeamGrid.Cell c = AdventureValidator.cell(d.el);
        int st = s.mirrors.getOrDefault(c, 0) ^ 1;
        s.mirrors.put(c, st);
        if (d.main != null) Displays.animate(d.main, new Vector3f(), mirrorYaw(st), 1.0f, 5);
        d.at.getWorld().playSound(Sound.sound(org.bukkit.Sound.BLOCK_GRINDSTONE_USE, Sound.Source.BLOCK, 0.6f, 1.6f),
                d.at.getX(), d.at.getY(), d.at.getZ());
        if (redrawBeam(s)) solve(s, now);
    }

    // ------------------------------------------------------------------ beam

    private BeamGrid.Trace trace(Site s) {
        PuzzleDef.Element em = s.def.elements("emitter").getFirst();
        PuzzleDef.Element tg = s.def.elements("target").getFirst();
        Set<BeamGrid.Cell> blockers = new HashSet<>();
        for (PuzzleDef.Element b : s.def.elements("blocker")) blockers.add(AdventureValidator.cell(b));
        return BeamGrid.trace(AdventureValidator.cell(em), em.value() & 3, s.mirrors, AdventureValidator.cell(tg), blockers, 64);
    }

    /** Rebuilds the beam bars. True when the target is lit. */
    private boolean redrawBeam(Site s) {
        for (Entity e : s.beam) Displays.remove(e);
        s.beam.clear();
        BeamGrid.Trace t = trace(s);
        double y = beamY(s);
        List<BeamGrid.Cell> c = t.corners();
        for (int i = 0; i + 1 < c.size(); i++) {
            BeamGrid.Cell a = c.get(i), b = c.get(i + 1);
            double ax = Math.floor(s.origin.getX()) + a.x() + 0.5, az = Math.floor(s.origin.getZ()) + a.z() + 0.5;
            double bx = ax + (b.x() - a.x()), bz = az + (b.z() - a.z());
            double len = Math.hypot(bx - ax, bz - az);
            if (len < 0.01) continue;
            Location mid = new Location(s.origin.getWorld(), (ax + bx) / 2, y, (az + bz) / 2);
            ItemDisplay bar = Displays.item(mid, Displays.model("adventure/light_beam", Material.END_ROD), 1f, s.owner);
            float yaw = (float) Math.atan2(bx - ax, bz - az);
            bar.setTransformation(new Transformation(new Vector3f(), new Quaternionf(new AxisAngle4f(yaw, 0, 1, 0)),
                    new Vector3f(0.18f, 0.18f, (float) len), new Quaternionf()));
            bar.setBrightness(new Display.Brightness(15, 15));
            bar.setViewRange(1.0f);
            s.beam.add(bar);
        }
        for (Device d : s.devices) {
            if (d.el.role().equals("target") && d.main != null) {
                d.main.setGlowing(t.hit());
                d.main.setGlowColorOverride(Color.fromRGB(0xFFE6A0));
                d.main.setBrightness(t.hit() ? new Display.Brightness(15, 15) : null);
            }
        }
        return t.hit();
    }

    private double beamY(Site s) {
        for (Device d : s.devices) if (d.el.role().equals("emitter")) return d.at.getY() + 0.75;
        return s.origin.getY() + 0.75;
    }

    private void drawBeamParticles(Site s) {
        if (s.beam.isEmpty()) return;
        Entity last = s.beam.getLast();
        last.getWorld().spawnParticle(Particle.DUST, last.getLocation(), 3, 0.2, 0.05, 0.2, 0, BEAM);
    }

    // ------------------------------------------------------------------ solving

    private void solve(Site s, long now) {
        s.solvedUntil = now + 20_000;
        Location c = s.origin.clone().add(0, 1.2, 0);
        c.getWorld().spawnParticle(Particle.DUST, c, 80, 2.5, 1, 2.5, 0, SOLVED);
        c.getWorld().playSound(Sound.sound(org.bukkit.Sound.BLOCK_AMETHYST_BLOCK_RESONATE, Sound.Source.BLOCK, 2f, 1.2f), c.getX(), c.getY(), c.getZ());
        c.getWorld().playSound(Sound.sound(org.bukkit.Sound.UI_TOAST_CHALLENGE_COMPLETE, Sound.Source.BLOCK, 0.6f, 1.4f), c.getX(), c.getY(), c.getZ());
        // credit: everyone who touched a device, plus nearby party members of theirs (§4.3) — not every bystander,
        // or anyone could stand next to a solver and collect the first-solve lore and chest without playing
        Set<UUID> credit = new HashSet<>(s.touched);
        var parties = adv.find(gg.resona.social.PartyService.class).orElse(null);
        if (parties != null) {
            for (Player p : c.getWorld().getNearbyPlayers(c, adv.config.puzzleCredit())) {
                for (UUID t : s.touched) {
                    if (parties.sameParty(t, p.getUniqueId())) {
                        credit.add(p.getUniqueId());
                        break;
                    }
                }
            }
        }
        boolean clean = s.mistakes == 0;
        for (UUID id : credit) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) reward(s, p, clean, now);
        }
    }

    /** Dialogue flag set on a character's first solve; puzzle lore unlocks on it. */
    public static String flag(String puzzleId) {
        return "adv_puz_" + puzzleId;
    }

    private void reward(Site s, Player p, boolean clean, long now) {
        PlayerSession ses = adv.session(p);
        if (ses == null) return;
        AdventureData d = adv.data(ses);
        AdventureData.PuzzleRecord rec = d.puzzles.computeIfAbsent(s.def.id(), k -> new AdventureData.PuzzleRecord());
        long day = DayClock.day(now, adv.config.zone());
        int level = Math.max(1, adv.levelAt(s.origin));
        long baseXp = Math.round(Balance.mobXp(level, MobRank.NORMAL) * s.def.rewards().xp()
                * Balance.levelDiffXpFactor(level, ses.level()));
        boolean first = rec.firstAt == 0;
        rec.solves++;
        if (clean) rec.clean = true;
        Map<String, String> ctx = new HashMap<>();
        ctx.put("type", s.def.type().id());
        ctx.put("zone", s.def.zone());
        ctx.put("clean", Boolean.toString(clean));
        Location drop = p.getLocation();
        if (first) {
            rec.firstAt = now;
            rec.dailyDay = day;
            long xp = adv.grantXp(ses, baseXp * 2);
            if (s.def.rewards().first() != null) adv.items().rollAndDrop(s.def.rewards().first(), p, drop, level);
            // the flag backs the lore's own unlock entry, so a codex re-sync still finds it
            adv.find(DialogueService.class).ifPresent(ds -> ds.setFlag(ses, flag(s.def.id()), 1));
            if (s.def.lore() != null) adv.find(CodexService.class).ifPresent(cx -> cx.unlockLore(ses, s.def.lore(), true));
            adv.toast(p, Toast.Kind.ACHIEVE, Messages.get("adventure.puzzle.solved_first", Text.ph("name", Text.mm(s.def.name()))), "adv:puz");
            Messages.send(p, "adventure.puzzle.reward_first", Text.ph("name", Text.mm(s.def.name())), Text.ph("xp", xp));
            if (s.def.hidden() != null) {
                adv.zones().poi(s.def.hidden()).ifPresent(hp -> {
                    double dx = hp.x() - s.origin.getX(), dz = hp.z() - s.origin.getZ();
                    Messages.send(p, "adventure.puzzle.hidden_clue", Text.ph("dir", Messages.get("adventure.dir." + Bearing.point(dx, dz))),
                            Text.ph("steps", Bearing.roughSteps(Math.hypot(dx, dz))));
                });
            }
        } else if (rec.dailyDay != day) {
            rec.dailyDay = day;
            long xp = adv.grantXp(ses, baseXp);
            if (s.def.rewards().daily() != null) adv.items().rollAndDrop(s.def.rewards().daily(), p, drop, level);
            Messages.send(p, "adventure.puzzle.reward_daily", Text.ph("name", Text.mm(s.def.name())), Text.ph("xp", xp));
        } else {
            Messages.send(p, "adventure.puzzle.reward_none", Text.ph("name", Text.mm(s.def.name())));
        }
        Adv.activity(p, "puzzle:" + s.def.id(), ctx);
        if (clean) Adv.activity(p, "puzzle_clean:" + s.def.id(), ctx);
    }

    private void reset(Site s, boolean idle) {
        s.solvedUntil = 0;
        s.lastInput = 0;
        s.mistakes = 0;
        s.touched.clear();
        if (s.lock != null) s.lock.reset();
        for (Device d : s.devices) if (d.el.role().equals("plate")) plateFx(d, false);
        if (s.def.type() == PuzzleType.LIGHT_BEAM) {
            for (Device d : s.devices) {
                if (!d.el.role().equals("mirror")) continue;
                s.mirrors.put(AdventureValidator.cell(d.el), d.el.value() & 1);
                if (d.main != null) Displays.animate(d.main, new Vector3f(), mirrorYaw(d.el.value() & 1), 1.0f, 8);
            }
            redrawBeam(s);
        }
        if (idle) {
            Location c = s.origin.clone().add(0, 1, 0);
            c.getWorld().playSound(Sound.sound(org.bukkit.Sound.BLOCK_BEACON_DEACTIVATE, Sound.Source.BLOCK, 0.6f, 1.4f), c.getX(), c.getY(), c.getZ());
        }
    }

    /** Admin: solve state for a puzzle id. */
    public List<String> describe() {
        List<String> out = new ArrayList<>();
        long now = System.currentTimeMillis();
        for (PuzzleDef def : adv.puzzles.all()) {
            Location o = origin(def, now);
            out.add(def.id() + " " + def.type().id() + " " + (o == null ? "unplaced"
                    : o.getWorld().getName() + " " + o.getBlockX() + "," + o.getBlockZ()) + (live.containsKey(def.id()) ? " live" : ""));
        }
        return out;
    }

    public Component name(PuzzleDef def) {
        return Text.mm(def.name());
    }
}
