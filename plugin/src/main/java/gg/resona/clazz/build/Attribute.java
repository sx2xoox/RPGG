package gg.resona.clazz.build;

import gg.resona.clazz.model.WeaponFamily;
import gg.resona.clazz.skill.Delivery;
import gg.resona.clazz.skill.Fx;
import gg.resona.clazz.skill.SkillAction;
import gg.resona.clazz.skill.SkillDef;
import gg.resona.clazz.talent.HitFilter;
import gg.resona.clazz.talent.TalentEffect;
import gg.resona.combat.Element;
import gg.resona.stat.Stat;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.ToIntFunction;
import java.util.function.UnaryOperator;

/**
 * Resonance attribute (공명 속성): the one element a character puts on everything it attacks with. Turns skills,
 * basic attacks and talents over to it and says how that element fights ({@link Effect}). {@code null} = nothing
 * chosen: every attack keeps the element it was written with. Pure; shared by the live engine and the simulator.
 */
public final class Attribute {

    /** In talents: the status effect of whatever element the character fights with. */
    public static final String STATUS = "attribute";

    /**
     * How an element fights, on top of its colour.
     *
     * @param status    status effect it leaves (its own in {@link #status(Element)})
     * @param cooldown  seconds between two applications by one character
     * @param seconds   how long each application lasts
     * @param perStack  extra damage of the element per stack on the target
     * @param whenFull  extra damage while the target is at full stacks (frost: frozen)
     * @param arcs      enemies near the target the hit jumps to
     * @param arc       weapon-damage coefficient of a jump; with nobody near, half of it strikes the target again
     * @param mana      share of maximum mana returned per application
     * @param shield    shield per application, share of maximum health
     */
    public record Effect(String status, double cooldown, double seconds, double perStack, double whenFull, int arcs,
                         double arc, double mana, double shield) {
    }

    /** Reach of a jump from the target, and of the burst talent. */
    public static final double ARC_RANGE = 6;
    public static final double BURST_RADIUS = 3.5;
    public static final double BURST_COOLDOWN = 4;

    private static final Map<Element, Effect> EFFECTS = Map.of(
            Element.PHYSICAL, new Effect("bleed", 3, 4, 0, 0, 0, 0, 0, 0),
            Element.FIRE, new Effect("burn", 1.5, 4, 0.01, 0, 0, 0, 0, 0),
            Element.FROST, new Effect("chill", 1.5, 4, 0.065, 0.30, 0, 0, 0, 0),
            Element.LIGHTNING, new Effect("shock", 3, 2.5, 0, 0, 2, 0.38, 0, 0),
            Element.VOID, new Effect("erosion", 1.5, 5, 0.03, 0, 0, 0, 0.012, 0),
            Element.HOLY, new Effect("brand", 1.5, 5, 0, 0, 0, 0, 0, 0.03));

    private Attribute() {
    }

    public static Effect effect(Element e) {
        return EFFECTS.get(e);
    }

    /** The status effect an element leaves on what it hits. */
    public static String status(Element e) {
        return EFFECTS.get(e).status();
    }

    /** The element a status effect belongs to, or null for effects any skill may use (stun, weaken, ...). */
    public static Element elementOf(String status) {
        for (Element e : Element.values()) if (EFFECTS.get(e).status().equals(status)) return e;
        return null;
    }

    /** Parses a stored choice: null for none, unknown or physical (which is what choosing nothing leaves). */
    public static Element parse(String id) {
        if (id == null) return null;
        for (Element e : Element.values()) if (e.isMagic() && e.id().equals(id)) return e;
        return null;
    }

    /** The element whose effect a hit carries: its own, unless another one was chosen (a skill engraved apart from it). */
    public static Element carried(Element attribute, Element hit) {
        return attribute == null || attribute == hit ? hit : null;
    }

    /** Stacks at which the target is full of an element's status (chill counts as full once frozen). */
    public static final int FULL = 3;

    /** Share of the attribute strength that damage over time gets. */
    public static final double DOT_SHARE = 0.5;

    /** Share of the stack bonus a character gets who chose no attribute and mixes elements. */
    public static final double UNCHOSEN = 0.5;

    public static boolean full(Element el, ToIntFunction<String> stacks) {
        return stacks.applyAsInt(status(el)) >= FULL;
    }

    /**
     * Extra damage of a hit of the attribute against its target. Damage over time takes the attribute's strength
     * instead of the stack bonus, so fire and physical gain as much from it as the rest.
     */
    public static double bonus(Element el, ToIntFunction<String> stacks, boolean dot, double power, boolean chosen) {
        if (dot) return power * DOT_SHARE;
        Effect fx = effect(el);
        if (fx.perStack() <= 0 && fx.whenFull() <= 0) return 0;
        int n = stacks.applyAsInt(fx.status());
        return (n * fx.perStack() + (n >= FULL ? fx.whenFull() : 0)) * (1 + power) * (chosen ? 1 : UNCHOSEN);
    }

    // ------------------------------------------------------------------ skills

    /**
     * The skill cast in {@code el}: every damage action, its drawings, and the status effects that belong to the
     * element the skill had. Effects that only accompany a skill (a mark's shock on a physical arrow, a slowing
     * field) stay what they are.
     */
    public static SkillDef convert(SkillDef def, Element el, List<String> lines) {
        if (def == null || el == null || !EngravingApplier.hasDamage(def)) return def;
        Set<Element> had = elements(def);
        Map<String, String> statuses = new HashMap<>();
        for (Element e : had) if (e != el) statuses.put(status(e), status(el));
        boolean blade = had.size() == 1 && had.contains(Element.PHYSICAL);
        if (had.size() == 1 && had.contains(el)) return def;
        return EngravingApplier.recolored(def, new EngravingChange.ElementSwap(el, statuses, blade, Paint.of(colors(def), el)), lines);
    }

    private static final java.util.regex.Pattern COLOR = java.util.regex.Pattern.compile("\\bcolor=([a-z_]+)");

    /** How often the skill's drawings and particles use each colour, wherever in its action tree they sit. */
    static Map<String, Integer> colors(SkillDef def) {
        Map<String, Integer> used = new HashMap<>();
        java.util.regex.Matcher m = COLOR.matcher(def.actions() + " " + def.onCast() + " " + def.delivery());
        while (m.find()) if (!m.group(1).equals("null")) used.merge(m.group(1), 1, Integer::sum);
        return used;
    }

    /** Elements of the skill's damage actions. */
    static Set<Element> elements(SkillDef def) {
        Set<Element> out = EnumSet.noneOf(Element.class);
        UnaryOperator<SkillAction> probe = a -> {
            if (a instanceof SkillAction.Damage d && d.element() != null) out.add(d.element());
            return a;
        };
        EngravingApplier.mapAll(def.actions(), probe);
        EngravingApplier.mapAll(def.onCast(), probe);
        EngravingApplier.mapDelivery(def.delivery(), probe);
        if (def.delivery() instanceof Delivery.Projectile p) EngravingApplier.mapAll(p.detonateActions(), probe);
        return out;
    }

    // ------------------------------------------------------------------ basic attacks

    public static List<SkillAction> actions(List<SkillAction> list, Element had, Element el) {
        if (el == null) return list;
        Map<String, String> st = had == null || had == el ? Map.of() : Map.of(status(had), status(el));
        return EngravingApplier.mapAll(list, EngravingApplier.elementLeaf(new EngravingChange.ElementSwap(el, st, true, Paint.ALL), true));
    }

    /** Petals stay petals, but the specialization's drawing takes its colour from the trail. */
    private static Fx.Particle trail(WeaponFamily.Bolt b, Element el) {
        Fx.Particle t = b.trail(), p = ElementFx.particle(t, el);
        if (p == null || p != t || b.flight() == null) return p;
        return new Fx.Particle(p.particle(), ElementFx.color(el), p.size(), p.shape(), p.at(), p.radius(), p.angle(), p.length(),
                p.height(), p.turns(), p.points(), p.count(), p.spread(), p.speed(), p.y(), p.offset());
    }

    public static WeaponFamily.Bolt bolt(WeaponFamily.Bolt b, Element el) {
        if (b == null || el == null || b.element() == el) return b;
        return new WeaponFamily.Bolt(b.coefficient(), el, b.cooldown(), b.speed(), b.range(), b.hitRadius(), trail(b, el),
                b.sounds(), ElementFx.hit(b.hit(), el), b.pierce(), b.returns(),
                b.element() == Element.PHYSICAL ? b.display() : ElementFx.display(b.display(), el), b.flight());
    }

    public static WeaponFamily.Swing swing(WeaponFamily.Swing sw, Element el) {
        if (sw == null || el == null) return sw;
        List<WeaponFamily.Swing.Strike> strikes = new ArrayList<>();
        for (WeaponFamily.Swing.Strike s : sw.strikes()) {
            List<Fx.Book> books = new ArrayList<>();
            for (Fx.Book b : s.books()) books.add(b.with(b.look().color(el.id())));
            strikes.add(new WeaponFamily.Swing.Strike(s.factor(), List.copyOf(books), s.sounds(), s.hitSounds(),
                    actions(s.actions(), Element.PHYSICAL, el)));
        }
        WeaponFamily.Swing.Combo c = sw.combo();
        if (c != null) {
            c = new WeaponFamily.Swing.Combo(c.every(), c.window(), c.coefficient(),
                    actions(c.actions(), Element.PHYSICAL, el), bolt(c.bolt(), el));
        }
        return new WeaponFamily.Swing(sw.shape(), sw.reach(), sw.width(), sw.angle(), sw.maxTargets(), sw.secondaryFactor(),
                sw.coefficient(), sw.cooldown(), sw.tip(), sw.close(), c, ElementFx.particle(sw.trail(), el), hit(sw.hit(), el),
                hit(sw.tipHit(), el), sw.sounds(), sw.tipSounds(), sw.comboSounds(), List.copyOf(strikes));
    }

    /** A basic hit takes the element's colour whatever colour the weapon or specialization gave it. */
    public static Fx.Hit hit(Fx.Hit h, Element el) {
        Fx.Hit out = ElementFx.hit(h, el);
        if (out == null || el == null || out.flash() == null) return out;
        return new Fx.Hit(out.particle(), out.color(), out.count(), out.flash().with(out.flash().look().color(el.id())));
    }

    // ------------------------------------------------------------------ talents

    /** A talent effect as it works for a character with {@code el}: what names an element or its status means the chosen one. */
    public static TalentEffect adapt(TalentEffect e, Element el) {
        if (el == null) return e;
        return switch (e) {
            case TalentEffect.StatBonus s -> elementDamage(s.stat()) ? new TalentEffect.StatBonus(el.damageStat(), s.perRank()) : s;
            case TalentEffect.Damage d -> new TalentEffect.Damage(filter(d.filter(), el), d.when(), d.perRank());
            case TalentEffect.CritDamage d -> new TalentEffect.CritDamage(filter(d.filter(), el), d.when(), d.perRank());
            case TalentEffect.Trigger t -> new TalentEffect.Trigger(t.on(), filter(t.filter(), el), t.when(), t.chance() * rare(t, el), t.chancePerRank() * rare(t, el),
                    t.cooldown(), switch (t.outcome()) {
                case TalentEffect.Apply a when !a.self() && elementOf(a.effect()) != null ->
                        new TalentEffect.Apply(status(el), a.seconds(), a.stacks(), false);
                case TalentEffect.Consume c when elementOf(c.effect()) != null -> new TalentEffect.Consume(status(el));
                default -> t.outcome();
            });
            default -> e;
        };
    }

    public static List<TalentEffect> adapt(List<TalentEffect> list, Element el) {
        if (el == null) return list;
        List<TalentEffect> out = new ArrayList<>(list.size());
        for (TalentEffect e : list) out.add(adapt(e, el));
        return out;
    }

    /** Shock is worth more per stack than the statuses it replaces, so a talent turned to it applies it half as often. */
    private static double rare(TalentEffect.Trigger t, Element el) {
        return el == Element.LIGHTNING && t.outcome() instanceof TalentEffect.Apply a && !a.self() && !a.effect().equals("shock")
                && elementOf(a.effect()) != null ? 0.5 : 1;
    }

    /** The status a talent text names for a character with {@code el}. */
    public static String shownStatus(String id, Element el) {
        return el != null && (STATUS.equals(id) || elementOf(id) != null) ? status(el) : id;
    }

    private static boolean elementDamage(Stat s) {
        for (Element e : Element.values()) if (e.isMagic() && e.damageStat() == s) return true;
        return false;
    }

    private static HitFilter filter(HitFilter f, Element el) {
        return f.elements().isEmpty() ? f : new HitFilter(f.skills(), f.tags(), f.kinds(), Set.of(el), f.area());
    }

    /**
     * Stacks a talent condition sees: a condition on the status of any element also holds for the status of the
     * character's own element, so no talent goes dead with the choice.
     */
    public static int stacks(String status, Element attribute, ToIntFunction<String> raw) {
        if (STATUS.equals(status)) {
            if (attribute != null) return raw.applyAsInt(status(attribute));
            int max = 0;
            for (Effect e : EFFECTS.values()) max = Math.max(max, raw.applyAsInt(e.status()));
            return max;
        }
        int n = raw.applyAsInt(status);
        if (attribute == null || elementOf(status) == null) return n;
        return Math.max(n, raw.applyAsInt(status(attribute)));
    }
}
