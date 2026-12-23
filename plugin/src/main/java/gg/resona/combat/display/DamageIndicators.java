package gg.resona.combat.display;

import gg.resona.ResonaPlugin;
import gg.resona.combat.CombatService;
import gg.resona.combat.Combatant;
import gg.resona.combat.DamageRequest;
import gg.resona.combat.DamageType;
import gg.resona.combat.engine.CombatConfig;
import gg.resona.core.text.Messages;
import gg.resona.core.util.Keys;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.UUID;

/**
 * Floating combat text. Each number is a client-interpolated {@link TextDisplay} visible only to the
 * involved players (attacker and victim). Each kind moves its own way ({@link IndicatorMotion}): hits jump out to
 * alternating sides, criticals slam down onto their plate, own wounds sink, heals float up. A single ticker drives them. Spam limits: a per-viewer cap on simultaneously visible numbers, a per-target cap and a
 * minimum interval between damage-over-time numbers on the same target. Displays are non-persistent
 * and tagged {@link Keys#TRANSIENT}; leftovers are removed on chunk load and startup.
 */
public final class DamageIndicators {

    public static final NamespacedKey INDICATOR = Keys.of("combat_indicator");
    private static final Quaternionf IDENTITY = new Quaternionf();
    private static final Color CLEAR = Color.fromARGB(0, 0, 0, 0);
    private static final Vector UP = new Vector(0, 1, 0);
    /** Distance in front of the victim's eyes for their own incoming numbers. */
    private static final double SELF_DISTANCE = 2.2;
    private static final float SELF_SCALE = 0.6f;

    private enum Style {
        NORMAL(0.8f, IndicatorMotion.HIT), CRIT(1.05f, IndicatorMotion.SLAM), DOT(0.5f, IndicatorMotion.TICK),
        HEAL(0.75f, IndicatorMotion.FLOAT), HEAL_CRIT(1.0f, IndicatorMotion.FLOAT), TEXT(0.75f, IndicatorMotion.TICK),
        INCOMING(0.8f, IndicatorMotion.SINK), INCOMING_CRIT(1.05f, IndicatorMotion.SINK);
        final float scale;
        final IndicatorMotion motion;

        Style(float scale, IndicatorMotion motion) {
            this.scale = scale;
            this.motion = motion;
        }
    }

    private static final class Live {
        final TextDisplay display;
        final UUID target;
        final List<UUID> viewers;
        final float scale;
        final IndicatorMotion motion;
        final float side;
        final float lift;
        final Quaternionf roll;
        int age;

        Live(TextDisplay display, UUID target, List<UUID> viewers, float scale, IndicatorMotion motion, float side, float lift,
             Quaternionf roll) {
            this.display = display;
            this.target = target;
            this.viewers = viewers;
            this.scale = scale;
            this.motion = motion;
            this.side = side;
            this.lift = lift;
            this.roll = roll;
        }
    }

    private final ResonaPlugin plugin;
    private final CombatService service;
    private final ArrayDeque<Live> live = new ArrayDeque<>();
    private final Map<UUID, Integer> perViewer = new HashMap<>();
    private final Map<UUID, Integer> perTarget = new HashMap<>();
    private final Map<UUID, Integer> lastDot = new HashMap<>();
    /** Half see-through. Opacity is a signed byte: staying below zero keeps the client's blend from passing through 0. */
    private static final byte FADED = (byte) 130;
    private boolean flip;
    private final SplittableRandom random = new SplittableRandom();

    public DamageIndicators(ResonaPlugin plugin, CombatService service) {
        this.plugin = plugin;
        this.service = service;
    }

    // ------------------------------------------------------------------ public triggers

    public void damage(Combatant attacker, Combatant target, DamageRequest r, double amount, boolean crit,
                       double absorbed, double applied) {
        CombatConfig cfg = service.config();
        if (!cfg.indicatorsEnabled()) return;
        boolean dot = r.type() == DamageType.DOT;
        if (dot && !dotAllowed(target.uuid(), cfg)) return;
        List<Player> viewers = viewers(attacker, target);
        if (viewers.isEmpty()) return;
        Component text;
        Style style;
        if (amount <= 0 && absorbed <= 0) return;
        if (applied <= 0 && absorbed > 0) {
            text = Messages.get("combat.indicator.absorbed");
            style = Style.TEXT;
        } else if (target.isPlayer()) {
            text = IndicatorText.number("-" + IndicatorText.format(amount), IndicatorText.Look.HURT);
            style = dot ? Style.DOT : crit ? Style.INCOMING_CRIT : Style.INCOMING;
        } else if (crit) {
            text = IndicatorText.crit(IndicatorText.format(amount));
            style = Style.CRIT;
        } else {
            text = IndicatorText.number(IndicatorText.format(amount), IndicatorText.Look.of(r.element()));
            style = dot ? Style.DOT : Style.NORMAL;
        }
        spawn(target, viewers, text, style, crit);
    }

    public void heal(Combatant source, Combatant target, double amount, boolean crit) {
        CombatConfig cfg = service.config();
        if (!cfg.indicatorsEnabled() || amount < 1) return;
        List<Player> viewers = viewers(source, target);
        if (viewers.isEmpty()) return;
        spawn(target, viewers, IndicatorText.number("+" + IndicatorText.format(amount), IndicatorText.Look.HEAL),
                crit ? Style.HEAL_CRIT : Style.HEAL, crit);
    }

    public void dodge(Combatant attacker, Combatant target) {
        if (!service.config().indicatorsEnabled()) return;
        List<Player> viewers = viewers(attacker, target);
        if (!viewers.isEmpty()) spawn(target, viewers, Messages.get("combat.indicator.dodge"), Style.TEXT, false);
    }

    /** Free-form short text (e.g. "면역") shown to {@code viewer} above {@code target}. */
    public void text(Player viewer, LivingEntity target, String langKey) {
        if (!service.config().indicatorsEnabled() || viewer == null || !wants(viewer)) return;
        Combatant c = service.resolve(target);
        if (c == null) return;
        spawn(c, List.of(viewer), Messages.get(langKey), Style.TEXT, false);
    }

    // ------------------------------------------------------------------ internals

    private boolean dotAllowed(UUID target, CombatConfig cfg) {
        int tick = Bukkit.getCurrentTick();
        Integer last = lastDot.get(target);
        if (last != null && tick - last < cfg.indicatorDotIntervalTicks()) return false;
        lastDot.put(target, tick);
        return true;
    }

    private List<Player> viewers(Combatant a, Combatant b) {
        List<Player> out = new ArrayList<>(2);
        addViewer(out, a);
        if (b != null && (a == null || !b.uuid().equals(a.uuid()))) addViewer(out, b);
        return out;
    }

    private void addViewer(List<Player> out, Combatant c) {
        if (c == null || !c.isPlayer()) return;
        Player p = Bukkit.getPlayer(c.uuid());
        if (p != null && p.isOnline() && wants(p)) out.add(p);
    }

    private boolean wants(Player p) {
        return service.settings(p).damageNumbers;
    }

    private void spawn(Combatant target, List<Player> viewers, Component text, Style style, boolean crit) {
        LivingEntity te = target.entity();
        if (te == null || !te.isValid()) return;
        CombatConfig cfg = service.config();
        int onTarget = perTarget.getOrDefault(te.getUniqueId(), 0);
        if (onTarget >= cfg.indicatorPerTargetCap() && !crit) return;
        List<Player> shown = new ArrayList<>(viewers.size());
        Player self = null;
        for (Player v : viewers) {
            if (!v.getWorld().equals(te.getWorld())) continue;
            if (v.getLocation().distanceSquared(te.getLocation()) > 48 * 48) continue;
            if (perViewer.getOrDefault(v.getUniqueId(), 0) >= cfg.indicatorPerViewerCap()) continue;
            if (v.getUniqueId().equals(te.getUniqueId())) self = v;
            else shown.add(v);
        }
        if (!shown.isEmpty()) {
            Location loc = te.getLocation().add(random.nextDouble(-0.12, 0.12), te.getHeight() + 0.2, random.nextDouble(-0.12, 0.12));
            spawnDisplay(loc, te.getUniqueId(), shown, text, style, style.scale, onTarget);
        }
        if (self != null) {
            // The victim's own numbers would sit inside their camera; show them in front of the view, low-left of
            // the crosshair (away from the held item), slightly smaller because they are closer than any target.
            spawnDisplay(selfAnchor(self), te.getUniqueId(), List.of(self), text, style, style.scale * SELF_SCALE, onTarget);
        }
    }

    private Location selfAnchor(Player p) {
        Location eye = p.getEyeLocation();
        Vector dir = eye.getDirection();
        Vector right = dir.clone().crossProduct(UP);
        if (right.lengthSquared() < 1e-6) right = new Vector(1, 0, 0);
        right.normalize();
        Vector up = right.clone().crossProduct(dir).normalize();
        Vector offset = dir.clone().multiply(SELF_DISTANCE)
                .add(right.multiply(-0.55 + random.nextDouble(-0.15, 0.15)))
                .add(up.multiply(-0.45 + random.nextDouble(-0.08, 0.12)));
        return eye.add(offset);
    }

    private void spawnDisplay(Location loc, UUID target, List<Player> shown, Component text, Style style, float scale, int row) {
        IndicatorMotion motion = style.motion;
        // several numbers on one target fan out: every other one to the other side, each a little higher
        float side = ((flip = !flip) ? 1 : -1) * (float) (row == 0 ? random.nextDouble(0.75, 1.25) : random.nextDouble(1.5, 2.1)) * scale;
        float lift = Math.min(row, 4) * 0.3f * scale;
        Quaternionf roll = new Quaternionf().rotateZ((float) Math.toRadians(motion.tilt() * random.nextDouble(-1, 1)));
        IndicatorMotion.Key first = motion.keys().getFirst();
        TextDisplay d = loc.getWorld().spawn(loc, TextDisplay.class, td -> {
            td.setPersistent(false);
            td.setVisibleByDefault(false);
            td.text(text);
            td.setBillboard(Display.Billboard.CENTER);
            td.setBackgroundColor(CLEAR);
            td.setShadowed(false);
            td.setSeeThrough(false);
            td.setAlignment(TextDisplay.TextAlignment.CENTER);
            td.setBrightness(new Display.Brightness(15, 15));
            td.setViewRange(0.75f);
            td.setShadowRadius(0);
            td.setInterpolationDuration(0);
            td.setTeleportDuration(0);
            td.setTransformation(transform(first, scale, side, lift, roll));
            td.getPersistentDataContainer().set(Keys.TRANSIENT, PersistentDataType.BYTE, (byte) 1);
            td.getPersistentDataContainer().set(INDICATOR, PersistentDataType.BYTE, (byte) 1);
        });
        List<UUID> ids = new ArrayList<>(shown.size());
        for (Player v : shown) {
            v.showEntity(plugin, d);
            ids.add(v.getUniqueId());
            perViewer.merge(v.getUniqueId(), 1, Integer::sum);
        }
        perTarget.merge(target, 1, Integer::sum);
        live.add(new Live(d, target, ids, scale, motion, side, lift, roll));
    }

    /** The transformation of a billboard text is applied in screen space: x is to the viewer's right. */
    private static Transformation transform(IndicatorMotion.Key k, float scale, float side, float lift, Quaternionf roll) {
        float z = scale * k.size();
        return new Transformation(new Vector3f(side * k.x(), lift + k.y(), 0), roll, new Vector3f(z, z, z), IDENTITY);
    }

    /** Advances animations; called every tick. */
    public void tick() {
        int now = Bukkit.getCurrentTick();
        if (now % 200 == 0 && !lastDot.isEmpty()) lastDot.entrySet().removeIf(e -> now - e.getValue() > 200);
        if (live.isEmpty()) return;
        int base = service.config().indicatorLifetime();
        Iterator<Live> it = live.iterator();
        while (it.hasNext()) {
            Live l = it.next();
            l.age++;
            TextDisplay d = l.display;
            int lifetime = l.motion.lifetime(base);
            if (!d.isValid() || l.age >= lifetime) {
                if (d.isValid()) d.remove();
                release(l);
                it.remove();
                continue;
            }
            IndicatorMotion.Key next = l.motion.at(l.age, lifetime);
            if (next == null) continue;
            d.setInterpolationDelay(0);
            d.setInterpolationDuration(l.motion.duration(l.age, lifetime));
            d.setTransformation(transform(next, l.scale, l.side, l.lift, l.roll));
            if (next == l.motion.keys().getLast()) d.setTextOpacity(FADED);
        }
    }

    private void release(Live l) {
        for (UUID v : l.viewers) perViewer.computeIfPresent(v, (k, n) -> n <= 1 ? null : n - 1);
        perTarget.computeIfPresent(l.target, (k, n) -> n <= 1 ? null : n - 1);
    }

    /** Removes all live indicators (disable/reload). */
    public void removeAll() {
        for (Live l : live) if (l.display.isValid()) l.display.remove();
        live.clear();
        perViewer.clear();
        perTarget.clear();
        lastDot.clear();
    }

    /** True for indicator entities left behind (crash) so loaders can delete them. */
    public static boolean isIndicator(Entity e) {
        return e instanceof TextDisplay && e.getPersistentDataContainer().has(INDICATOR);
    }

    public int liveCount() {
        return live.size();
    }
}
