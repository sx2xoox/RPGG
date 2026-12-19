package gg.resona.adventure.event;

import gg.resona.adventure.fx.Displays;
import gg.resona.adventure.logic.RewardMath;
import gg.resona.adventure.model.EventTwist;
import gg.resona.combat.CombatService;
import gg.resona.combat.Combatant;
import gg.resona.combat.DamageRequest;
import gg.resona.combat.DamageType;
import gg.resona.combat.Element;
import gg.resona.core.text.Messages;
import gg.resona.hud.Toast;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Runtime of a zone twist (docs/modules/diversity_world.md §2.5). Owned by one {@link ActiveEvent}: its displays go
 * through {@link ActiveEvent#keep} so the event's cleanup removes them, and it only touches players near the event's
 * heart and the event's own monsters. {@link #tick} once a second, {@link #fastTick} every 4 ticks. Main thread.
 */
abstract class Twist {

    /** Players this far from the heart take part in the twist. */
    static final double RANGE = 40;

    protected final ActiveEvent ev;
    protected final EventTwist t;

    Twist(ActiveEvent ev, EventTwist t) {
        this.ev = ev;
        this.t = t;
    }

    static Twist of(ActiveEvent ev, EventTwist t) {
        if (t == null) return null;
        return switch (t.type()) {
            case STORM -> new Storm(ev, t);
            case CHILL -> new Chill(ev, t);
            case HAZARD -> new Hazard(ev, t);
            case BOON -> new Boon(ev, t);
            case BREAKDOWN -> null; // the caravan runs its own breakdowns
        };
    }

    /** Called once when the event's fight opens (shard impact, tear open, caravan start). */
    void open(long now) {
    }

    abstract void tick(long now);

    void fastTick(long now) {
    }

    /** Short state for the journal while the twist is doing something, or null. */
    Component status() {
        return null;
    }

    String key(String what) {
        return "adventure.twist." + t.type().id() + "." + t.kind() + "." + what;
    }

    long jitter(long baseMs) {
        return Math.round(baseMs * (0.8 + ThreadLocalRandom.current().nextDouble() * 0.4));
    }

    List<Player> players() {
        Location h = ev.heart();
        List<Player> out = new ArrayList<>();
        for (Player p : h.getWorld().getNearbyPlayers(h, RANGE)) {
            if (ev.adv.session(p) != null && !p.isDead()) out.add(p);
        }
        return out;
    }

    boolean sheltered(Player p) {
        Location h = ev.heart();
        return p.getWorld() == h.getWorld() && p.getLocation().distanceSquared(h) <= t.shelter() * t.shelter();
    }

    List<LivingEntity> eventMobs() {
        List<LivingEntity> out = new ArrayList<>();
        for (UUID id : ev.mobs) {
            if (Bukkit.getEntity(id) instanceof LivingEntity le && le.isValid() && !le.isDead()) out.add(le);
        }
        return out;
    }

    void toast(Toast.Kind kind, String what) {
        for (Player p : players()) ev.adv.toast(p, kind, Messages.get(key(what)), "adv:tw:" + ev.instance);
    }

    /** Environmental damage of {@code share} of the target's max health (mitigated like any environment hit). */
    void hurt(LivingEntity e, double share, Element element, String cause) {
        CombatService c = ev.adv.combat();
        Combatant target = e instanceof Player p ? c.player(p) : c.resolve(e);
        if (target == null || share <= 0) return;
        c.deal(DamageRequest.builder(null, target).type(DamageType.ENVIRONMENT).element(element)
                .flat(target.maxHealth() * share).environmentCause(cause).noThorns(true).noLifeSteal(true).build());
    }

    void effect(Player p, String effect, int ticks) {
        ev.adv.combat().applyEffect(p, effect, null, ticks, 1, 0, null);
    }

    // ================================================================== storm

    /**
     * Gusts that come round every {@code every} seconds (±20%) after a 3 s warning and last {@code lasts} seconds.
     * Sand: everyone outside the shelter of the heart is weakened (eyes full of sand). Wind: everyone outside the
     * shelter, monsters included, is shoved along the gust; a harvest or a dig breaks if it pushes you far enough.
     */
    static final class Storm extends Twist {

        private static final BlockData SAND = Material.SAND.createBlockData();
        private long nextAt;
        private long warnUntil;
        private long endsAt;
        private Vector dir = new Vector(1, 0, 0);

        Storm(ActiveEvent ev, EventTwist t) {
            super(ev, t);
        }

        @Override
        void open(long now) {
            nextAt = now + jitter(t.every() * 600L);
        }

        boolean blowing(long now) {
            return now >= warnUntil && now < endsAt;
        }

        @Override
        void tick(long now) {
            if (nextAt == 0) return;
            if (endsAt == 0 || now >= endsAt) {
                if (endsAt != 0) {
                    endsAt = 0;
                    nextAt = now + jitter(t.every() * 1000L);
                }
                if (now >= nextAt && warnUntil < nextAt) {
                    double a = ThreadLocalRandom.current().nextDouble(Math.PI * 2);
                    dir = new Vector(Math.cos(a), 0, Math.sin(a));
                    warnUntil = now + 3000;
                    endsAt = warnUntil + t.lasts() * 1000L;
                    toast(Toast.Kind.WARN, "warn");
                    Location h = ev.heart();
                    h.getWorld().playSound(Sound.sound(t.kind().equals("sand") ? org.bukkit.Sound.WEATHER_RAIN_ABOVE
                            : org.bukkit.Sound.ITEM_ELYTRA_FLYING, Sound.Source.WEATHER, 1.2f, 0.6f), h.getX(), h.getY(), h.getZ());
                }
                return;
            }
            boolean blowing = blowing(now);
            for (Player p : players()) {
                Location l = p.getLocation();
                if (t.kind().equals("sand")) {
                    p.spawnParticle(Particle.FALLING_DUST, l.clone().add(0, 1.2, 0), blowing ? 18 : 5, 2.5, 1.2, 2.5, 0, SAND);
                    p.spawnParticle(Particle.DUST, l.clone().add(dir.clone().multiply(-3)).add(0, 1, 0), blowing ? 14 : 4,
                            3, 1, 3, 0, new Particle.DustOptions(Color.fromRGB(0xD9C08A), 1.4f));
                    if (blowing && !sheltered(p)) effect(p, "weaken", 40);
                } else {
                    p.spawnParticle(Particle.CLOUD, l.clone().add(dir.clone().multiply(-4)).add(0, 1.4, 0), blowing ? 10 : 3,
                            2.5, 1, 2.5, 0.05);
                }
                if (blowing && !sheltered(p)) p.sendActionBar(Messages.get(key("exposed")));
            }
        }

        @Override
        void fastTick(long now) {
            if (!t.kind().equals("wind") || !blowing(now)) return;
            Vector push = dir.clone().multiply(0.12 + t.power() * 0.25);
            for (Player p : players()) {
                if (sheltered(p) || p.isFlying() || p.isGliding()) continue;
                p.setVelocity(p.getVelocity().add(push));
            }
            for (LivingEntity m : eventMobs()) {
                if (m.getLocation().distanceSquared(ev.heart()) <= t.shelter() * t.shelter()) continue;
                m.setVelocity(m.getVelocity().add(push.clone().multiply(0.8)));
            }
        }

        @Override
        Component status() {
            long now = System.currentTimeMillis();
            if (endsAt == 0 || now >= endsAt) return null;
            return Messages.get(key(now < warnUntil ? "status_warn" : "status"));
        }
    }

    // ================================================================== chill

    /**
     * Braziers burn around the event. Anyone within the shelter of the heart or 3.5 blocks of a brazier warms up;
     * everyone else gets colder each second. Past {@code lasts} seconds of cold the frost bites: a chill stack every
     * two seconds (three stacks freeze).
     */
    static final class Chill extends Twist {

        private final List<Location> braziers = new ArrayList<>();
        private final Map<UUID, Integer> cold = new HashMap<>();
        private int beat;

        Chill(ActiveEvent ev, EventTwist t) {
            super(ev, t);
        }

        @Override
        void open(long now) {
            Location h = ev.heart();
            for (int i = 0; i < t.count(); i++) {
                Location at = ev.spotNear(h, 7, 13);
                if (at == null) continue;
                BlockDisplay fire = ev.keep(Displays.block(at, Material.CAMPFIRE.createBlockData(), new Vector3f(-0.5f, 0, -0.5f),
                        new Vector3f(1f), ev.owner()));
                fire.setBrightness(new Display.Brightness(15, 15));
                braziers.add(at);
            }
        }

        private boolean warm(Player p) {
            if (sheltered(p)) return true;
            for (Location b : braziers) {
                if (b.getWorld() == p.getWorld() && b.distanceSquared(p.getLocation()) <= 3.5 * 3.5) return true;
            }
            return false;
        }

        @Override
        void tick(long now) {
            if (braziers.isEmpty() && beat == 0) open(now);
            beat++;
            for (Location b : braziers) {
                b.getWorld().spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, b.clone().add(0, 1, 0), 1, 0.1, 0.2, 0.1, 0.01);
                b.getWorld().spawnParticle(Particle.FLAME, b.clone().add(0, 0.6, 0), 2, 0.2, 0.1, 0.2, 0.01);
            }
            for (Player p : players()) {
                UUID id = p.getUniqueId();
                int c = cold.getOrDefault(id, 0);
                c = warm(p) ? Math.max(0, c - 3) : c + 1;
                cold.put(id, c);
                p.spawnParticle(Particle.SNOWFLAKE, p.getLocation().add(0, 1.5, 0), 6, 3, 1.5, 3, 0.01);
                if (c >= t.lasts()) {
                    p.setFreezeTicks(Math.min(p.getMaxFreezeTicks(), p.getFreezeTicks() + 40));
                    if (beat % 2 == 0) effect(p, "chill", 60);
                    p.sendActionBar(Messages.get(key("bite")));
                } else if (c >= t.lasts() - 4 && c > 0) {
                    p.sendActionBar(Messages.get(key("cold")));
                }
            }
        }

        @Override
        Component status() {
            return Messages.get(key("status"));
        }
    }

    // ================================================================== hazard

    /**
     * Every {@code every} seconds {@code count} circles open under the players near the heart (and a few between
     * them). Two seconds later each one lands and hits everything in it, the event's monsters too, for
     * {@code power} of max health. Pulling monsters into a circle is a fair trick.
     */
    static final class Hazard extends Twist {

        private static final double RADIUS = 2.2;
        private static final long FUSE_MS = 2000;
        private final List<Circle> circles = new ArrayList<>();
        private long nextAt;

        private record Circle(Location at, long landsAt, Entity falling) {
        }

        Hazard(ActiveEvent ev, EventTwist t) {
            super(ev, t);
        }

        @Override
        void open(long now) {
            nextAt = now + jitter(t.every() * 700L);
        }

        @Override
        void tick(long now) {
            if (nextAt == 0 || now < nextAt) return;
            nextAt = now + jitter(t.every() * 1000L);
            List<Player> ps = players();
            if (ps.isEmpty()) return;
            java.util.Collections.shuffle(ps);
            ThreadLocalRandom rng = ThreadLocalRandom.current();
            for (int i = 0; i < t.count(); i++) {
                Location base = i < ps.size() ? ps.get(i).getLocation() : ev.spotNear(ev.heart(), 3, 14);
                if (base == null) continue;
                Location at = ActiveEvent.ground(base.getWorld(), base.getX() + rng.nextDouble(-1, 1), base.getZ() + rng.nextDouble(-1, 1));
                if (at == null || Math.abs(at.getY() - base.getY()) > 4) at = base.getBlock().getLocation().add(0.5, 0, 0.5);
                circles.add(new Circle(at, now + FUSE_MS, falling(at)));
            }
            Location h = ev.heart();
            h.getWorld().playSound(Sound.sound(sound(true), Sound.Source.HOSTILE, 1.4f, 0.8f), h.getX(), h.getY(), h.getZ());
        }

        /** A falling piece that drops onto the circle during the fuse (gears, stalactites, bell bronze). */
        private Entity falling(Location at) {
            Material m = switch (t.kind()) {
                case "gear" -> Material.WEATHERED_CUT_COPPER_SLAB;
                case "stalactite" -> Material.POINTED_DRIPSTONE;
                case "bell" -> Material.WAXED_COPPER_BLOCK;
                default -> null;
            };
            if (m == null) return null;
            float s = t.kind().equals("bell") ? 0.6f : 0.9f;
            BlockDisplay d = ev.keep(Displays.block(at.clone().add(0, 9, 0), m.createBlockData(), new Vector3f(-s / 2, 0, -s / 2),
                    new Vector3f(s), ev.owner()));
            d.setTeleportDuration(0);
            Bukkit.getScheduler().runTaskLater(ev.adv.plugin, () -> {
                if (!d.isValid()) return;
                d.setInterpolationDelay(0);
                d.setInterpolationDuration((int) (FUSE_MS / 50) - 4);
                d.setTransformation(new Transformation(new Vector3f(-s / 2, -9f, -s / 2), new Quaternionf(), new Vector3f(s), new Quaternionf()));
            }, 2L);
            return d;
        }

        private org.bukkit.Sound sound(boolean warn) {
            return switch (t.kind()) {
                case "gear" -> warn ? org.bukkit.Sound.BLOCK_CHAIN_BREAK : org.bukkit.Sound.BLOCK_ANVIL_LAND;
                case "spore" -> warn ? org.bukkit.Sound.BLOCK_SCULK_SENSOR_CLICKING : org.bukkit.Sound.BLOCK_SPORE_BLOSSOM_BREAK;
                case "stalactite" -> warn ? org.bukkit.Sound.BLOCK_POINTED_DRIPSTONE_DRIP_WATER : org.bukkit.Sound.BLOCK_POINTED_DRIPSTONE_LAND;
                default -> warn ? org.bukkit.Sound.BLOCK_BELL_RESONATE : org.bukkit.Sound.BLOCK_BELL_USE;
            };
        }

        private Color colour() {
            return switch (t.kind()) {
                case "gear" -> Color.fromRGB(0xC26A3A);
                case "spore" -> Color.fromRGB(0x9BC46A);
                case "stalactite" -> Color.fromRGB(0xB8A58C);
                default -> Color.fromRGB(0xE8C15A);
            };
        }

        @Override
        void fastTick(long now) {
            if (circles.isEmpty()) return;
            Particle.DustOptions ring = new Particle.DustOptions(colour(), 1.2f);
            for (Iterator<Circle> it = circles.iterator(); it.hasNext(); ) {
                Circle c = it.next();
                if (now >= c.landsAt) {
                    it.remove();
                    land(c);
                    continue;
                }
                double f = 1 - (c.landsAt - now) / (double) FUSE_MS;
                int n = 16;
                for (int i = 0; i < n; i++) {
                    double a = Math.PI * 2 * i / n;
                    c.at.getWorld().spawnParticle(Particle.DUST, c.at.getX() + Math.cos(a) * RADIUS, c.at.getY() + 0.15,
                            c.at.getZ() + Math.sin(a) * RADIUS, 1, 0, 0, 0, 0, ring);
                }
                double r = RADIUS * f;
                c.at.getWorld().spawnParticle(Particle.DUST, c.at.clone().add(0, 0.15, 0), 4, r * 0.5, 0, r * 0.5, 0, ring);
            }
        }

        private void land(Circle c) {
            Location at = c.at;
            if (c.falling != null) Displays.remove(c.falling);
            at.getWorld().playSound(Sound.sound(sound(false), Sound.Source.HOSTILE, 1.2f, t.kind().equals("bell") ? 0.6f : 1f),
                    at.getX(), at.getY(), at.getZ());
            switch (t.kind()) {
                case "spore" -> {
                    at.getWorld().spawnParticle(Particle.SPORE_BLOSSOM_AIR, at.clone().add(0, 0.8, 0), 60, 1.4, 0.8, 1.4, 0);
                    at.getWorld().spawnParticle(Particle.DUST, at.clone().add(0, 0.5, 0), 40, 1.3, 0.5, 1.3, 0,
                            new Particle.DustOptions(colour(), 1.8f));
                }
                case "stalactite" -> at.getWorld().spawnParticle(Particle.BLOCK, at.clone().add(0, 0.4, 0), 40, 0.8, 0.3, 0.8, 0,
                        Material.DRIPSTONE_BLOCK.createBlockData());
                case "gear" -> at.getWorld().spawnParticle(Particle.BLOCK, at.clone().add(0, 0.4, 0), 40, 0.8, 0.3, 0.8, 0,
                        Material.WEATHERED_COPPER.createBlockData());
                default -> at.getWorld().spawnParticle(Particle.DUST, at.clone().add(0, 0.6, 0), 40, 1, 0.4, 1, 0,
                        new Particle.DustOptions(colour(), 1.6f));
            }
            Element el = t.kind().equals("spore") ? Element.VOID : Element.PHYSICAL;
            for (Player p : at.getWorld().getNearbyPlayers(at, RADIUS + 0.4, 2.5)) {
                if (ev.adv.session(p) != null && !p.isDead()) hurt(p, t.power(), el, "falling_block");
            }
            for (LivingEntity m : eventMobs()) {
                Location l = m.getLocation();
                if (l.getWorld() != at.getWorld() || Math.abs(l.getY() - at.getY()) > 2.5) continue;
                double dx = l.getX() - at.getX(), dz = l.getZ() - at.getZ();
                if (dx * dx + dz * dz <= (RADIUS + 0.4) * (RADIUS + 0.4)) hurt(m, t.power() * 0.6, el, "falling_block");
            }
        }

        @Override
        Component status() {
            return circles.isEmpty() ? null : Messages.get(key("status"));
        }
    }

    // ================================================================== boon

    /**
     * A blossom opens 5–12 blocks from the heart every {@code every} seconds and stays 20 s (two at most). The first
     * player to step on it is blessed (regeneration and haste) together with everyone fighting within 6 blocks of
     * them; the picker earns a little support credit.
     */
    static final class Boon extends Twist {

        private static final long LIFE_MS = 20_000;
        private final List<Blossom> open = new ArrayList<>();
        private long nextAt;

        private record Blossom(Location at, ItemDisplay display, long until) {
        }

        Boon(ActiveEvent ev, EventTwist t) {
            super(ev, t);
        }

        @Override
        void open(long now) {
            nextAt = now + jitter(t.every() * 500L);
        }

        @Override
        void tick(long now) {
            for (Iterator<Blossom> it = open.iterator(); it.hasNext(); ) {
                Blossom b = it.next();
                if (now >= b.until || !b.display.isValid()) {
                    Displays.remove(b.display);
                    it.remove();
                    continue;
                }
                b.at.getWorld().spawnParticle(Particle.CHERRY_LEAVES, b.at.clone().add(0, 0.9, 0), 2, 0.3, 0.3, 0.3, 0);
                Player picker = null;
                for (Player p : b.at.getWorld().getNearbyPlayers(b.at, 1.6, 2)) {
                    if (ev.adv.session(p) != null && !p.isDead()) {
                        picker = p;
                        break;
                    }
                }
                if (picker == null) continue;
                Displays.remove(b.display);
                it.remove();
                bless(picker, b.at, now);
            }
            if (nextAt != 0 && now >= nextAt) {
                nextAt = now + jitter(t.every() * 1000L);
                if (open.size() < 2) {
                    Location at = ev.spotNear(ev.heart(), 5, 12);
                    if (at != null) {
                        ItemDisplay d = ev.keep(Displays.item(at.clone().add(0, 0.55, 0),
                                Displays.model("adventure/boon_blossom", Material.TORCHFLOWER), 0.9f, ev.owner()));
                        d.setBillboard(Display.Billboard.VERTICAL);
                        d.setBrightness(new Display.Brightness(15, 15));
                        d.setGlowing(true);
                        d.setGlowColorOverride(Color.fromRGB(0xF2A7C3));
                        open.add(new Blossom(at, d, now + LIFE_MS));
                        toast(Toast.Kind.QUEST, "open");
                    }
                }
            }
        }

        private void bless(Player picker, Location at, long now) {
            at.getWorld().spawnParticle(Particle.CHERRY_LEAVES, at.clone().add(0, 1, 0), 40, 1.5, 0.8, 1.5, 0);
            at.getWorld().playSound(Sound.sound(org.bukkit.Sound.BLOCK_AMETHYST_BLOCK_CHIME, Sound.Source.PLAYER, 1.2f, 1.4f),
                    at.getX(), at.getY(), at.getZ());
            int n = 0;
            for (Player p : at.getWorld().getNearbyPlayers(picker.getLocation(), 6)) {
                if (ev.adv.session(p) == null || p.isDead()) continue;
                effect(p, "regen", 160);
                effect(p, "haste", 160);
                ev.adv.toast(p, Toast.Kind.LOOT, Messages.get(key("blessed")), "adv:tw:" + ev.instance);
                n++;
            }
            ev.contribution.addSupport(picker.getUniqueId(), RewardMath.buffScore(ev.avgMobHealth()) * Math.max(1, n), now);
        }

        @Override
        Component status() {
            return open.isEmpty() ? null : Messages.get(key("status"));
        }
    }
}
