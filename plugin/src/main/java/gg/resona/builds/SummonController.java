package gg.resona.builds;

import gg.resona.ResonaPlugin;
import gg.resona.builds.model.UniqueEffectDef;
import gg.resona.combat.CombatService;
import gg.resona.combat.Combatant;
import gg.resona.combat.Element;
import gg.resona.core.util.Keys;
import gg.resona.core.util.ItemBuilder;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Echo summons of unique effects (docs/modules/diversity_builds.md §3.3): an ItemDisplay ({@code fx/summon/<model>})
 * circling its owner that strikes the nearest enemy every {@code interval} ticks with the owner's damage. No hitbox,
 * not targetable, non-persistent and tagged transient. Caps: per effect ({@code max}), {@link #PER_PLAYER} per
 * player, {@code maxActive} server-wide. Ticked every 2 ticks; the attack scan is one nearby-entities query.
 */
public final class SummonController {

    static final int PER_PLAYER = 4;

    private static final class Summon {
        final UUID owner;
        final String effect;
        final ItemDisplay display;
        final Element element;
        final double coefficient;
        final double radius;
        final int interval;
        long expireTick;
        long nextAttack;
        final double phase;

        Summon(UUID owner, String effect, ItemDisplay display, Element element, double coefficient, double radius, int interval,
               long expireTick, long nextAttack, double phase) {
            this.owner = owner;
            this.effect = effect;
            this.display = display;
            this.element = element;
            this.coefficient = coefficient;
            this.radius = radius;
            this.interval = interval;
            this.expireTick = expireTick;
            this.nextAttack = nextAttack;
            this.phase = phase;
        }
    }

    private final ResonaPlugin plugin;
    private final CombatService combat;
    private final Map<UUID, List<Summon>> byOwner = new HashMap<>();
    private UniqueEngine engine;
    private int maxActive = 400;
    private int active;
    private long tick;

    public SummonController(ResonaPlugin plugin, CombatService combat) {
        this.plugin = plugin;
        this.combat = combat;
    }

    void bind(UniqueEngine engine) {
        this.engine = engine;
    }

    public void maxActive(int n) {
        this.maxActive = Math.max(0, n);
    }

    public int count() {
        return active;
    }

    public int count(UUID owner) {
        List<Summon> l = byOwner.get(owner);
        return l == null ? 0 : l.size();
    }

    void spawn(Player owner, String effect, UniqueEffectDef.Act act, double scale) {
        List<Summon> list = byOwner.computeIfAbsent(owner.getUniqueId(), k -> new ArrayList<>());
        long life = Math.max(20, Math.round(act.duration() * 20));
        int same = 0;
        Summon oldestSame = null;
        for (Summon s : list) {
            if (!s.effect.equals(effect)) continue;
            same++;
            if (oldestSame == null || s.expireTick < oldestSame.expireTick) oldestSame = s;
        }
        if (same >= act.max() && oldestSame != null) {
            oldestSame.expireTick = tick + life;
            return;
        }
        if (list.size() >= PER_PLAYER) remove(list.removeFirst());
        if (active >= maxActive) return;
        Location at = owner.getLocation().add(0, 1.8, 0);
        String model = "fx/summon/" + act.summon();
        ItemDisplay d = at.getWorld().spawn(at, ItemDisplay.class, e -> {
            e.setPersistent(false);
            e.getPersistentDataContainer().set(Keys.TRANSIENT, PersistentDataType.BYTE, (byte) 1);
            e.setItemStack(ItemBuilder.of(Material.AMETHYST_SHARD).model(model).hideTooltip().build());
            e.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            e.setBillboard(Display.Billboard.CENTER);
            e.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(), new Vector3f(0.7f), new AxisAngle4f()));
            e.setTeleportDuration(3);
            e.setViewRange(0.8f);
            e.setBrightness(new Display.Brightness(15, 15));
        });
        Element el = act.element() == null ? Element.PHYSICAL : act.element();
        list.add(new Summon(owner.getUniqueId(), effect, d, el, act.coefficient() * scale, act.radius() > 0 ? act.radius() : 6,
                act.interval(), tick + life, tick + act.interval() / 2, list.size() * (Math.PI * 2 / PER_PLAYER)));
        active++;
        UniqueEngine.Fx.burst(at, el, 0.8);
    }

    /** Called every 2 ticks. */
    public void tick() {
        tick += 2;
        if (byOwner.isEmpty()) return;
        for (Iterator<Map.Entry<UUID, List<Summon>>> it = byOwner.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, List<Summon>> en = it.next();
            Player p = plugin.getServer().getPlayer(en.getKey());
            List<Summon> list = en.getValue();
            if (p == null || !p.isOnline() || p.isDead()) {
                list.forEach(this::remove);
                it.remove();
                continue;
            }
            Combatant me = combat.player(p);
            for (Iterator<Summon> si = list.iterator(); si.hasNext(); ) {
                Summon s = si.next();
                if (tick >= s.expireTick || !s.display.isValid() || s.display.getWorld() != p.getWorld() || me == null) {
                    remove(s);
                    si.remove();
                    continue;
                }
                double ang = s.phase + tick * 0.05;
                Location to = p.getLocation().add(Math.cos(ang) * 1.4, 1.9 + Math.sin(tick * 0.12 + s.phase) * 0.15, Math.sin(ang) * 1.4);
                if (to.distanceSquared(s.display.getLocation()) > 64) s.display.teleport(to);
                else s.display.teleport(to);
                if (tick >= s.nextAttack) {
                    s.nextAttack = tick + s.interval;
                    LivingEntity t = engine.nearestEnemy(p, me, p.getLocation(), s.radius);
                    if (t != null) {
                        UniqueEngine.Fx.link(s.display.getLocation(), t.getLocation().add(0, 1, 0), s.element);
                        engine.damage(me, t, s.element, s.coefficient, UniqueEngine.SOURCE_PREFIX + s.effect, false);
                    }
                }
            }
            if (list.isEmpty()) it.remove();
        }
    }

    /** Removes summons whose effect is no longer equipped ({@code signature} holds "id@scale" entries). */
    void dropMissing(Player owner, Set<String> signature) {
        List<Summon> list = byOwner.get(owner.getUniqueId());
        if (list == null) return;
        Predicate<Summon> gone = s -> signature.stream().noneMatch(x -> x.startsWith(s.effect + "@"));
        for (Iterator<Summon> it = list.iterator(); it.hasNext(); ) {
            Summon s = it.next();
            if (gone.test(s)) {
                remove(s);
                it.remove();
            }
        }
    }

    public void clear(UUID owner) {
        List<Summon> list = byOwner.remove(owner);
        if (list != null) list.forEach(this::remove);
    }

    public void clearAll() {
        byOwner.values().forEach(l -> l.forEach(this::remove));
        byOwner.clear();
        active = 0;
    }

    private void remove(Summon s) {
        if (s.display.isValid()) s.display.remove();
        active = Math.max(0, active - 1);
    }
}
