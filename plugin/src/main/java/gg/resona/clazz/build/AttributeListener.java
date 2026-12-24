package gg.resona.clazz.build;

import gg.resona.ResonaPlugin;
import gg.resona.clazz.engine.SkillEngine;
import gg.resona.clazz.talent.TalentModifiers;
import gg.resona.clazz.talent.TalentService;
import gg.resona.combat.CombatService;
import gg.resona.combat.Combatant;
import gg.resona.combat.DamageRequest;
import gg.resona.combat.DamageType;
import gg.resona.combat.Element;
import gg.resona.combat.event.RpgDamageEvent;
import gg.resona.combat.event.RpgPostDamageEvent;
import gg.resona.profile.PlayerSession;
import org.bukkit.Location;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * How each element fights in the live game ({@link Attribute.Effect}): the status it leaves, the extra damage on
 * enemies that carry it, lightning's jumps, void's mana, holy's ward, and the burst talent. Hits of the chosen
 * element carry it; with nothing chosen, every hit carries its own. Costs one session lookup per hit. Main thread only.
 */
public final class AttributeListener implements Listener {

    private static final PlayerSession.Attachment<Timers> TIMERS = new PlayerSession.Attachment<>("clazz.attribute_timers", Timers.class);

    /** Wall clock (ms) at which the character's effect and burst are ready again. */
    public static final class Timers {
        long effect, burst;
    }

    private final ResonaPlugin plugin;
    private final CombatService combat;
    private final TalentService talents;
    private final SkillEngine engine;

    public AttributeListener(ResonaPlugin plugin, CombatService combat, TalentService talents, SkillEngine engine) {
        this.plugin = plugin;
        this.combat = combat;
        this.talents = talents;
        this.engine = engine;
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onDamage(RpgDamageEvent e) {
        DamageRequest req = e.request();
        boolean dot = req.type() == DamageType.DOT;
        if (!dot && !attack(req)) return;
        PlayerSession s = session(req);
        if (s == null) return;
        Element el = Attribute.carried(engine.attribute(s), req.element());
        LivingEntity target = req.target().entity();
        if (el == null || target == null) return;
        double bonus = Attribute.bonus(el, id -> combat.effectStacks(target, id), dot, talents.modifiers(s).attributePower(),
                engine.attribute(s) != null);
        if (bonus > 0) e.amount(e.amount() * (1 + bonus));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPostDamage(RpgPostDamageEvent e) {
        if (!e.result().applied()) return;
        DamageRequest req = e.result().request();
        if (!attack(req)) return;
        PlayerSession s = session(req);
        if (s == null) return;
        Element el = Attribute.carried(engine.attribute(s), req.element());
        LivingEntity target = req.target().entity();
        if (el == null || target == null) return;
        Player p = s.player();
        Combatant me = combat.player(p);
        if (me == null) return;
        Attribute.Effect fx = Attribute.effect(el);
        TalentModifiers mods = talents.modifiers(s);
        Timers t = s.attachment(TIMERS, Timers::new);
        long now = System.currentTimeMillis();
        if (mods.attributeBurst() > 0 && now >= t.burst && Attribute.full(el, id -> combat.effectStacks(target, id))) {
            t.burst = now + Math.round(Attribute.BURST_COOLDOWN * 1000);
            burst(p, me, el, target, mods.attributeBurst());
        }
        if (now < t.effect) return;
        t.effect = now + Math.round(fx.cooldown() * 1000);
        double strength = 1 + mods.attributePower();
        if (alive(target)) combat.applyEffect(target, fx.status(), me, (int) Math.round(fx.seconds() * 20), 1, 0, null);
        if (fx.arc() > 0) arcs(p, me, el, target, fx, strength);
        if (fx.mana() > 0 && s.mana() < s.maxMana()) s.setMana(Math.min(s.maxMana(), s.mana() + s.maxMana() * fx.mana() * strength));
        if (fx.shield() > 0) combat.applyEffect(p, "ward", me, 120, 1, me.maxHealth() * fx.shield() * strength, null);
    }

    /** Jumps to the enemies nearest to the target; alone, the target takes half a jump itself. */
    private void arcs(Player p, Combatant me, Element el, LivingEntity target, Attribute.Effect fx, double strength) {
        List<LivingEntity> near = near(p, target, Attribute.ARC_RANGE);
        Location from = center(target);
        int n = 0;
        for (LivingEntity o : near) {
            if (n++ >= fx.arcs()) break;
            engine.fx().link(ElementFx.link(el), from, center(o));
            engine.fx().impact(center(o), el.id(), 0.7);
            strike(me, el, o, fx.arc() * strength, true);
        }
        if (n == 0 && alive(target)) strike(me, el, target, fx.arc() * 0.5 * strength, false);
    }

    private void burst(Player p, Combatant me, Element el, LivingEntity target, double coefficient) {
        Location at = center(target);
        engine.fx().impact(at, el.id(), 2.2);
        List<LivingEntity> hit = near(p, target, Attribute.BURST_RADIUS);
        if (alive(target)) hit.addFirst(target);
        Attribute.Effect fx = Attribute.effect(el);
        for (LivingEntity o : hit) {
            strike(me, el, o, coefficient, true);
            if (o != target && alive(o)) combat.applyEffect(o, fx.status(), me, (int) Math.round(fx.seconds() * 20), 1, 0, null);
        }
    }

    /** Unattributed skill damage: talents and this listener leave it alone, so nothing here can feed itself. */
    private void strike(Combatant me, Element el, LivingEntity target, double coefficient, boolean area) {
        Combatant t = combat.resolve(target);
        if (t == null) return;
        combat.deal(DamageRequest.builder(me, t).type(DamageType.SKILL).element(el).coefficient(coefficient).canCrit(true).aoe(area).build());
    }

    private List<LivingEntity> near(Player p, LivingEntity target, double range) {
        Location at = target.getLocation();
        List<LivingEntity> out = new ArrayList<>();
        for (LivingEntity o : at.getWorld().getNearbyLivingEntities(at, range)) {
            if (o != target && o != p && alive(o) && engine.executor().targets().isEnemy(p, o)) out.add(o);
        }
        out.sort(Comparator.comparingDouble(o -> o.getLocation().distanceSquared(at)));
        return out.size() > 8 ? new ArrayList<>(out.subList(0, 8)) : out;
    }

    private static Location center(LivingEntity e) {
        return e.getBoundingBox().getCenter().toLocation(e.getWorld());
    }

    private boolean alive(LivingEntity e) {
        return e.isValid() && !e.isDead() && !combat.isDying(e);
    }

    private static boolean attack(DamageRequest r) {
        return switch (r.type()) {
            case MELEE, PROJECTILE -> true;
            case SKILL -> r.sourceSkill() != null;
            default -> false;
        };
    }

    private PlayerSession session(DamageRequest r) {
        Combatant a = r.attacker();
        if (a == null || !a.isPlayer() || r.target().isPlayer() && a.uuid().equals(r.target().uuid())) return null;
        PlayerSession s = plugin.sessions().get(a.uuid());
        return s != null && s.hasCharacter() && !s.isLoading() && s.level() >= engine.attributeLevel() ? s : null;
    }
}
