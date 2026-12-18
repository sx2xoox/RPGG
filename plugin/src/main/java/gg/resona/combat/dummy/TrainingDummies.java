package gg.resona.combat.dummy;

import gg.resona.ResonaPlugin;
import gg.resona.combat.CombatService;
import gg.resona.combat.CombatStats;
import gg.resona.combat.Combatant;
import gg.resona.combat.CombatantResolver;
import gg.resona.combat.DamageResult;
import gg.resona.combat.event.RpgPostDamageEvent;
import gg.resona.core.balance.Balance.MobRank;
import gg.resona.core.text.Glyphs;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.core.util.Keys;
import gg.resona.npc.model.SkinSpec;
import gg.resona.npc.runtime.PackTextures;
import gg.resona.stat.Stat;
import gg.resona.stat.StatSheet;
import gg.resona.ui.screen.text.FontMetrics;
import gg.resona.ui.screen.text.Span;
import gg.resona.ui.world.PlateBands;
import gg.resona.ui.world.PlateLayout;
import gg.resona.ui.world.PlateStyle;
import gg.resona.ui.world.WorldPlate;
import io.papermc.paper.datacomponent.item.ResolvableProfile;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.profile.PlayerTextures;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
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
        /** Head plates per band (A, B two rows, C name only); empty until attached. */
        WorldPlate[] plates = new WorldPlate[0];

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

    // ------------------------------------------------------------------ head plate (docs/modules/npc_presentation.md §5)

    /**
     * Same bands and scales as NPC name plates A and B (two rows: name + live DPS row). No plate past 8 blocks: the
     * C-band plate (1.47x, about 4.7 blocks wide for "훈련용 허수아비 Lv.30") is wider than the 3-4 block spacing of
     * yard dummies, so a row of dummies merged into one bar and covered the trainer behind it
     * (screens/npc/plates/critic1/g2c/32, g2b/03). The B plate is about 2.4 blocks wide.
     */
    private static final double[] PLATE_EDGES = {0, 4, 8};
    private static final float[] PLATE_SCALES = {0.37f, 0.74f};
    private static final float PLATE_HEIGHT = 0.22f;
    private static final String SKIN = "resona:entity/npc/training_dummy";
    /** Widest live row the plate is sized for, so the plate never resizes while the numbers change. */
    private static final String WIDEST_DPS = "999,999";

    private boolean scanned;
    private Boolean packSkin;

    private static ResonaPlugin plugin() {
        return JavaPlugin.getPlugin(ResonaPlugin.class);
    }

    private static String bandKey(Mannequin m) {
        return "dummy:" + m.getUniqueId();
    }

    /** The dummy skin when the bundled pack has it (else the mannequin keeps its default look). */
    private void applySkin(Mannequin m) {
        if (packSkin == null) {
            PackTextures t = new PackTextures();
            try (InputStream in = plugin().getResource("pack/resona-pack.zip")) {
                t.load(in, plugin().getLogger());
            } catch (java.io.IOException ignored) {
                // no pack: default look
            }
            packSkin = t.has(SkinSpec.packPath(SKIN));
        }
        if (!packSkin) return;
        m.setProfile(ResolvableProfile.resolvableProfile()
                .skinPatch(pp -> pp.body(Key.key(SKIN)).model(PlayerTextures.SkinModel.CLASSIC)).build());
    }

    private static List<Span> nameSpans(int level) {
        List<Span> out = new ArrayList<>(Span.of(Messages.get("combat.dummy.plate.name"), PlateStyle.UI_TEXT));
        out.add(Span.of(" ", PlateStyle.UI_TEXT));
        out.addAll(Span.of(Messages.get("combat.dummy.plate.level", Text.ph("level", level)), PlateStyle.GOLD_5));
        return out;
    }

    private static PlateLayout.Spec spec(int level, List<Span> live, boolean twoRows, FontMetrics fm) {
        PlateLayout.Row name = PlateLayout.Row.name(fm, nameSpans(level), null);
        if (!twoRows) return new PlateLayout.Spec(PlateStyle.Size.SHORT, name, null, PlateStyle.GEM_DUMMY, 0,
                pointer(PlateStyle.Size.SHORT));
        int widest = Math.max(fm.body().width(Span.plain(Span.of(Messages.get("combat.dummy.plate.idle"), PlateStyle.UI_MUTED))),
                fm.body().width(Span.plain(Span.of(Messages.get("combat.dummy.plate.dps", Text.ph("dps", WIDEST_DPS)), PlateStyle.UI_TEXT))));
        return new PlateLayout.Spec(PlateStyle.Size.TALL, name, PlateLayout.Row.second(fm, live, null), PlateStyle.GEM_DUMMY, widest,
                pointer(PlateStyle.Size.TALL));
    }

    private static String pointer(PlateStyle.Size size) {
        String g = PlateStyle.pointer(PlateStyle.POINTER_DUMMY, size);
        return Glyphs.has(g) ? g : null;
    }

    private static List<Span> idleSpans() {
        return Span.of(Messages.get("combat.dummy.plate.idle"), PlateStyle.UI_MUTED);
    }

    /** Hides the vanilla name tag and description line and mounts the glyph plates (once per loaded mannequin). */
    private void attach(Dummy d) {
        Mannequin m = d.entity;
        if (!m.isValid() || (d.plates.length > 0 && allValid(d.plates))) return;
        detach(d);
        m.setCustomNameVisible(false);
        m.customName(null);
        m.setDescription(null);
        if (!WorldPlate.available()) return;
        FontMetrics fm = FontMetrics.bundled();
        WorldPlate[] plates = new WorldPlate[PLATE_SCALES.length];
        for (int i = 0; i < plates.length; i++) {
            PlateLayout.Result r = PlateLayout.layout(spec(d.level, idleSpans(), i < 2, fm), n -> Glyphs.get(n).width());
            plates[i] = WorldPlate.spawn(m.getLocation(), m, bandKey(m), r,
                    WorldPlate.Placement.billboard(PLATE_SCALES[i], PLATE_HEIGHT, 0, (float) PLATE_EDGES[i + 1] + 2, false), null);
            if (plates[i] == null) {
                for (WorldPlate p : plates) if (p != null) p.remove();
                return;
            }
        }
        d.plates = plates;
        PlateBands.shared(plugin()).register(new PlateBands.Entry(bandKey(m), m.getLocation(), PLATE_EDGES, 0.5, plates, null));
    }

    private void detach(Dummy d) {
        if (d.plates.length == 0) return;
        PlateBands.shared(plugin()).unregister(bandKey(d.entity));
        for (WorldPlate p : d.plates) if (p != null) p.remove();
        d.plates = new WorldPlate[0];
    }

    private static boolean allValid(WorldPlate[] plates) {
        for (WorldPlate p : plates) if (p == null || !p.valid()) return false;
        return true;
    }

    /** Rewrites the live row of the two-row plates (front layer only; the plate keeps its width). */
    private void live(Dummy d, List<Span> row) {
        if (d.plates.length < 2) return;
        FontMetrics fm = FontMetrics.bundled();
        for (int i = 0; i < 2; i++) {
            WorldPlate p = d.plates[i];
            if (p == null || !p.valid()) continue;
            p.front(PlateLayout.layout(spec(d.level, row, true, fm), p.layout().width(), n -> Glyphs.get(n).width()));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onEntitiesLoad(EntitiesLoadEvent e) {
        List<Mannequin> found = new ArrayList<>();
        for (Entity en : e.getEntities()) {
            if (en instanceof Mannequin m && m.getPersistentDataContainer().has(DUMMY)) found.add(m);
        }
        if (found.isEmpty()) return;
        // plate leftovers of the same chunk are removed on this event too; attach on the next tick
        Bukkit.getScheduler().runTask(plugin(), () -> {
            for (Mannequin m : found) {
                if (!m.isValid() || !(resolve(m) instanceof Dummy d)) continue;
                attach(d);
            }
        });
    }

    /** Dummies already loaded when the plugin starts. */
    private void scanLoaded() {
        scanned = true;
        for (World w : Bukkit.getWorlds()) {
            for (Mannequin m : w.getEntitiesByClass(Mannequin.class)) {
                if (m.getPersistentDataContainer().has(DUMMY) && resolve(m) instanceof Dummy d) attach(d);
            }
        }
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
        Dummy d = dummies.remove(entity.getUniqueId());
        if (d != null) detach(d);
    }

    /** Spawns a persistent dummy of the given level at {@code loc}. */
    public Mannequin spawn(Location loc, int level) {
        int lvl = Math.clamp(level, 1, 200);
        Mannequin m = loc.getWorld().spawn(loc, Mannequin.class, e -> {
            e.getPersistentDataContainer().set(DUMMY, PersistentDataType.INTEGER, lvl);
            e.setImmovable(true);
            e.setPersistent(true);
            e.setSilent(false);
            e.setCustomNameVisible(false);
            e.setDescription(null);
            applySkin(e);
        });
        if (resolve(m) instanceof Dummy d) attach(d);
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
        Dummy d = dummies.remove(best.getUniqueId());
        if (d != null) detach(d);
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
        String line = Formats.integer(s.windowDps());
        if (line.equals(d.lastLine)) return;
        d.lastLine = line;
        live(d, Span.of(Messages.get("combat.dummy.plate.dps", Text.ph("dps", line)), PlateStyle.UI_TEXT));
    }

    /** Refreshes nameplates and posts summaries; called every 10 ticks. */
    public void tick() {
        if (!scanned) scanLoaded();
        if (dummies.isEmpty()) return;
        long now = System.currentTimeMillis();
        dummies.values().removeIf(d -> {
            if (d.entity.isValid()) return false;
            detach(d);
            return true;
        });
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
                live(d, idleSpans());
            }
        }
    }

    public void clear() {
        for (Dummy d : dummies.values()) detach(d);
        dummies.clear();
    }
}
