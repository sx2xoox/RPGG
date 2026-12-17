package gg.resona.combat.display;

import gg.resona.ResonaPlugin;
import gg.resona.combat.CombatService;
import gg.resona.combat.Combatant;
import gg.resona.combat.DamageRequest;
import gg.resona.combat.DamageType;
import gg.resona.combat.engine.CombatConfig;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Palette;
import gg.resona.core.text.Text;
import gg.resona.core.util.Keys;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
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
 * involved players (attacker and victim), with a short pop → rise → fade animation driven by a single
 * ticker. Spam limits: a per-viewer cap on simultaneously visible numbers, a per-target cap and a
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
    private static final float SELF_SCALE = 0.75f;

    private enum Style {
        NORMAL(0.85f), CRIT(1.25f), DOT(0.6f), HEAL(0.8f), TEXT(0.75f), INCOMING(0.85f);
        final float scale;

        Style(float scale) {
            this.scale = scale;
        }
    }

    private static final class Live {
        final TextDisplay display;
        final UUID target;
        final List<UUID> viewers;
        final float scale;
        final boolean crit;
        int age;

        Live(TextDisplay display, UUID target, List<UUID> viewers, float scale, boolean crit) {
            this.display = display;
            this.target = target;
            this.viewers = viewers;
            this.scale = scale;
            this.crit = crit;
        }
    }

    private final ResonaPlugin plugin;
    private final CombatService service;
    private final ArrayDeque<Live> live = new ArrayDeque<>();
    private final Map<UUID, Integer> perViewer = new HashMap<>();
    private final Map<UUID, Integer> perTarget = new HashMap<>();
    private final Map<UUID, Integer> lastDot = new HashMap<>();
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
            text = IndicatorText.number("-" + IndicatorText.format(amount), Palette.HP);
            style = dot ? Style.DOT : crit ? Style.CRIT : Style.INCOMING;
        } else {
            TextColor color = Text.color(r.element().paletteName());
            Component num = IndicatorText.number(IndicatorText.format(amount), crit ? Palette.PRIMARY : color);
            if (crit) {
                Component burst = IndicatorText.glyphOrEmpty("icon.ui.crit");
                text = Component.empty().append(burst).append(num);
                style = Style.CRIT;
            } else if (r.element().isMagic() && !dot) {
                text = Component.empty().append(IndicatorText.glyphOrEmpty(r.element().icon())).append(num);
                style = Style.NORMAL;
            } else {
                text = num;
                style = dot ? Style.DOT : Style.NORMAL;
            }
        }
        spawn(target, viewers, text, style, crit);
    }

    public void heal(Combatant source, Combatant target, double amount, boolean crit) {
        CombatConfig cfg = service.config();
        if (!cfg.indicatorsEnabled() || amount < 1) return;
        List<Player> viewers = viewers(source, target);
        if (viewers.isEmpty()) return;
        spawn(target, viewers, IndicatorText.number("+" + IndicatorText.format(amount), Palette.SUCCESS),
                crit ? Style.CRIT : Style.HEAL, crit);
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
            Location loc = te.getLocation().add(random.nextDouble(-0.35, 0.35), te.getHeight() + 0.15 + random.nextDouble(0, 0.25),
                    random.nextDouble(-0.35, 0.35));
            spawnDisplay(loc, te.getUniqueId(), shown, text, style.scale, crit);
        }
        if (self != null) {
            // The victim's own numbers would sit inside their camera; show them in front of the view, low-left of
            // the crosshair (away from the held item), slightly smaller because they are closer than any target.
            spawnDisplay(selfAnchor(self), te.getUniqueId(), List.of(self), text, style.scale * SELF_SCALE, crit);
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

    private void spawnDisplay(Location loc, UUID target, List<Player> shown, Component text, float scale, boolean crit) {
        float start = scale * (crit ? 1.7f : 1.25f);
        TextDisplay d = loc.getWorld().spawn(loc, TextDisplay.class, td -> {
            td.setPersistent(false);
            td.setVisibleByDefault(false);
            td.text(text);
            td.setBillboard(Display.Billboard.CENTER);
            td.setBackgroundColor(CLEAR);
            td.setShadowed(true);
            td.setSeeThrough(false);
            td.setAlignment(TextDisplay.TextAlignment.CENTER);
            td.setBrightness(new Display.Brightness(15, 15));
            td.setViewRange(0.75f);
            td.setShadowRadius(0);
            td.setInterpolationDuration(0);
            td.setTeleportDuration(0);
            td.setTransformation(transform(0, start));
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
        live.add(new Live(d, target, ids, scale, crit));
    }

    private static Transformation transform(float rise, float scale) {
        return new Transformation(new Vector3f(0, rise, 0), IDENTITY, new Vector3f(scale, scale, scale), IDENTITY);
    }

    /** Advances animations; called every tick. */
    public void tick() {
        int now = Bukkit.getCurrentTick();
        if (now % 200 == 0 && !lastDot.isEmpty()) lastDot.entrySet().removeIf(e -> now - e.getValue() > 200);
        if (live.isEmpty()) return;
        int lifetime = service.config().indicatorLifetime();
        Iterator<Live> it = live.iterator();
        while (it.hasNext()) {
            Live l = it.next();
            l.age++;
            TextDisplay d = l.display;
            if (!d.isValid() || l.age >= lifetime) {
                if (d.isValid()) d.remove();
                release(l);
                it.remove();
                continue;
            }
            if (l.age == 1) {
                // Pop: shrink from the oversized spawn scale to the resting size.
                d.setInterpolationDelay(0);
                d.setInterpolationDuration(3);
                d.setTransformation(transform(0.15f, l.scale * (l.crit ? 1.1f : 1f)));
            } else if (l.age == 4) {
                // Rise and shrink for the rest of the lifetime.
                d.setInterpolationDelay(0);
                d.setInterpolationDuration(Math.max(1, lifetime - 5));
                d.setTransformation(transform(l.crit ? 1.0f : 0.8f, l.scale * 0.55f));
            } else if (l.age == lifetime - 4) {
                d.setTextOpacity((byte) 110);
            }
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
