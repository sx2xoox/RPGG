package gg.resona.combat.dummy;

import gg.resona.combat.CombatService;
import gg.resona.combat.CombatStats;
import gg.resona.combat.Combatant;
import gg.resona.combat.CombatantResolver;
import gg.resona.combat.DamageResult;
import gg.resona.combat.event.RpgPostDamageEvent;
import gg.resona.core.balance.Balance.MobRank;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.core.util.Keys;
import gg.resona.stat.Stat;
import gg.resona.stat.StatSheet;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.persistence.PersistentDataType;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Training dummies: persistent immovable mannequins with a bottomless health pool. Each dummy shows the
 * latest attacker's live window DPS under its name; when an attacker stops hitting, they get a chat
 * summary (window DPS, total, hits, best hit). Used by the tutorial and for balance checks.
 */
public final class TrainingDummies implements CombatantResolver, Listener {

    public static final NamespacedKey DUMMY = Keys.of("combat_dummy");
    private static final double POOL = 1e12;

    private final CombatService service;
    private final Map<UUID, Dummy> dummies = new HashMap<>();

    private final class Dummy implements Combatant {
        final Mannequin entity;
        final int level;
        final StatSheet stats;
        final DpsMeter meter;
        UUID lastAttacker;
        long lastUpdate;
        String lastLine = "";

        Dummy(Mannequin entity, int level) {
            this.entity = entity;
            this.level = level;
            this.stats = CombatStats.mobSheet(level, MobRank.NORMAL, 1, 1, 1);
            this.stats.set(Stat.MAX_HEALTH, POOL);
            var cfg = service.config();
            this.meter = new DpsMeter(cfg.dummyWindowSeconds() * 1000L, cfg.dummyIdleSeconds() * 1000L);
        }

        @Override
        public LivingEntity entity() {
            return entity;
        }

        @Override
        public UUID uuid() {
            return entity.getUniqueId();
        }

        @Override
        public int level() {
            return level;
        }

        @Override
        public StatSheet stats() {
            return stats;
        }

        @Override
        public double health() {
            return POOL;
        }

        @Override
        public double maxHealth() {
            return POOL;
        }

        @Override
        public void setHealth(double value) {
        }

        @Override
        public boolean isPlayer() {
            return false;
        }

        @Override
        public MobRank rank() {
            return MobRank.NORMAL;
        }

        @Override
        public double controlResistance() {
            return 0;
        }

        @Override
        public Component displayName() {
            return Messages.get("combat.dummy.name", Text.ph("level", level));
        }

        @Override
        public String typeId() {
            return "dummy";
        }

        @Override
        public boolean isDummy() {
            return true;
        }
    }

    public TrainingDummies(CombatService service) {
        this.service = service;
    }

    @Override
    public int priority() {
        return 1000;
    }

    @Override
    public Combatant resolve(LivingEntity entity) {
        if (!(entity instanceof Mannequin m)) return null;
        Dummy d = dummies.get(m.getUniqueId());
        if (d != null && d.entity == m) return d;
        Integer level = m.getPersistentDataContainer().get(DUMMY, PersistentDataType.INTEGER);
        if (level == null) return null;
        d = new Dummy(m, Math.clamp(level, 1, 200));
        dummies.put(m.getUniqueId(), d);
        return d;
    }

    @Override
    public void onRemove(LivingEntity entity) {
        dummies.remove(entity.getUniqueId());
    }

    /** Spawns a persistent dummy of the given level at {@code loc}. */
    public Mannequin spawn(Location loc, int level) {
        int lvl = Math.clamp(level, 1, 200);
        Mannequin m = loc.getWorld().spawn(loc, Mannequin.class, e -> {
            e.getPersistentDataContainer().set(DUMMY, PersistentDataType.INTEGER, lvl);
            e.setImmovable(true);
            e.setPersistent(true);
            e.setSilent(false);
            e.customName(Messages.get("combat.dummy.name", Text.ph("level", lvl)));
            e.setCustomNameVisible(true);
            e.setDescription(Messages.get("combat.dummy.idle"));
        });
        resolve(m);
        return m;
    }

    /** Removes the nearest dummy within {@code radius}; returns false if none. */
    public boolean removeNearest(Location loc, double radius) {
        Mannequin best = null;
        double bestD = radius * radius;
        for (Entity e : loc.getWorld().getNearbyEntities(loc, radius, radius, radius, en -> en instanceof Mannequin)) {
            if (!e.getPersistentDataContainer().has(DUMMY)) continue;
            double d = e.getLocation().distanceSquared(loc);
            if (d <= bestD) {
                bestD = d;
                best = (Mannequin) e;
            }
        }
        if (best == null) return false;
        dummies.remove(best.getUniqueId());
        best.remove();
        return true;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDamage(RpgPostDamageEvent event) {
        DamageResult r = event.result();
        if (!(r.request().target() instanceof Dummy d) || r.request().attacker() == null) return;
        Combatant a = r.request().attacker();
        if (!a.isPlayer()) return;
        long now = System.currentTimeMillis();
        d.meter.record(a.uuid(), r.raw(), now);
        d.lastAttacker = a.uuid();
        if (now - d.lastUpdate >= 250) updateLine(d, now);
    }

    private void updateLine(Dummy d, long now) {
        d.lastUpdate = now;
        if (d.lastAttacker == null) return;
        DpsMeter.Summary s = d.meter.current(d.lastAttacker, now);
        if (s == null) return;
        Player p = Bukkit.getPlayer(d.lastAttacker);
        String line = Formats.integer(s.windowDps());
        if (line.equals(d.lastLine)) return;
        d.lastLine = line;
        d.entity.setDescription(Messages.get("combat.dummy.live",
                Text.ph("player", p == null ? "?" : p.getName()), Text.ph("dps", line), Text.ph("total", Formats.compact(s.total()))));
    }

    /** Refreshes nameplates and posts summaries; called every 10 ticks. */
    public void tick() {
        if (dummies.isEmpty()) return;
        long now = System.currentTimeMillis();
        dummies.values().removeIf(d -> !d.entity.isValid());
        for (Dummy d : dummies.values()) {
            if (d.meter.isEmpty()) continue;
            updateLine(d, now);
            for (DpsMeter.Summary s : d.meter.pollFinished(now)) {
                Player p = Bukkit.getPlayer(s.attacker());
                if (p != null && p.isOnline()) {
                    Messages.send(p, "combat.dummy.summary",
                            Text.ph("dps", Formats.integer(s.windowDps())),
                            Text.ph("total", Formats.integer(s.total())),
                            Text.ph("hits", s.hits()),
                            Text.ph("max", Formats.integer(s.maxHit())),
                            Text.ph("seconds", Formats.decimal(s.durationMillis() / 1000.0)));
                }
                if (s.attacker().equals(d.lastAttacker)) d.lastAttacker = null;
            }
            if (d.meter.isEmpty()) {
                d.lastLine = "";
                d.entity.setDescription(Messages.get("combat.dummy.idle"));
            }
        }
    }

    public void clear() {
        dummies.clear();
    }
}
