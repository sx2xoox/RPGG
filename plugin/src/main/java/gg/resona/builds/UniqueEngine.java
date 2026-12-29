package gg.resona.builds;

import gg.resona.ResonaPlugin;
import gg.resona.builds.model.UniqueEffectDef;
import gg.resona.builds.model.UniqueEffectDef.Act;
import gg.resona.builds.model.UniqueEffectDef.Cond;
import gg.resona.builds.model.UniqueEffectDef.Modifier;
import gg.resona.builds.model.UniqueEffectDef.Proc;
import gg.resona.builds.model.UniqueEffectDef.Trigger;
import gg.resona.clazz.SkillService;
import gg.resona.clazz.skill.SkillDef;
import gg.resona.combat.CombatService;
import gg.resona.combat.Combatant;
import gg.resona.combat.DamageRequest;
import gg.resona.combat.DamageResult;
import gg.resona.combat.DamageType;
import gg.resona.combat.Element;
import gg.resona.combat.event.CombatKillEvent;
import gg.resona.combat.event.RpgDamageEvent;
import gg.resona.combat.event.RpgPostDamageEvent;
import gg.resona.core.content.ContentRegistry;
import gg.resona.core.event.Activity;
import gg.resona.core.event.RpgActivityEvent;
import gg.resona.item.ItemService;
import gg.resona.item.RpgItemView;
import gg.resona.profile.PlayerSession;
import gg.resona.stat.StatAccumulator;
import gg.resona.stat.StatProvider;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Runs unique effects of equipped gear (docs/modules/diversity_builds.md §3). The active list of a character is
 * rebuilt when its stats are recomputed (gear changes already mark stats dirty), so damage events cost one
 * attachment lookup plus the wearer's few procs. Every proc has an internal cooldown; damage dealt by procs
 * carries the source {@code unique:<id>} and never re-triggers hit/crit procs.
 */
public final class UniqueEngine implements Listener, StatProvider {

    static final PlayerSession.Attachment<Active> KEY = new PlayerSession.Attachment<>("builds.active", Active.class);
    static final String SOURCE_PREFIX = "unique:";
    /** Triggers that run without a live target (a kill's victim is already dying: only its spot is used). */
    private static final Set<Trigger> NO_TARGET = Set.of(Trigger.CAST, Trigger.INTERVAL, Trigger.DAMAGED, Trigger.LOW_HEALTH, Trigger.KILL);

    /** A proc of one equipped effect; {@code slot} indexes the wearer's cooldown array. */
    record Bound(UniqueEffectDef def, Proc proc, int slot, double scale) {
    }

    record BoundMod(UniqueEffectDef def, Modifier mod, double scale) {
    }

    /** Equipped unique effects of a character (rebuilt on stat recompute). */
    static final class Active {
        final List<UniqueEffectDef> effects = new ArrayList<>();
        final Map<Trigger, List<Bound>> procs = new HashMap<>();
        final List<BoundMod> dealing = new ArrayList<>();
        final List<BoundMod> taking = new ArrayList<>();
        final List<String> patches = new ArrayList<>();
        long[] ready = new long[0];
        Set<String> signature = Set.of();

        List<Bound> of(Trigger t) {
            List<Bound> l = procs.get(t);
            return l == null ? List.of() : l;
        }
    }

    /** What a proc sees when it is checked and run. */
    record Ctx(PlayerSession session, Player player, Combatant me, LivingEntity target, Combatant targetC, Element element,
               String skill, Set<String> skillTags, boolean crit, DamageType type) {
    }

    private final ResonaPlugin plugin;
    private final ContentRegistry<UniqueEffectDef> registry;
    private final CombatService combat;
    private final ItemService items;
    private final SummonController summons;
    private Map<String, List<UniqueEffectDef>> byItem = Map.of();
    private Map<String, List<UniqueEffectDef>> bySet = Map.of();
    private final Set<UUID> intervalHolders = new HashSet<>();
    private int depth;

    public UniqueEngine(ResonaPlugin plugin, ContentRegistry<UniqueEffectDef> registry, CombatService combat, ItemService items,
                        SummonController summons) {
        this.plugin = plugin;
        this.registry = registry;
        this.combat = combat;
        this.items = items;
        this.summons = summons;
    }

    public void contentReloaded() {
        Map<String, List<UniqueEffectDef>> it = new HashMap<>();
        Map<String, List<UniqueEffectDef>> st = new HashMap<>();
        for (UniqueEffectDef d : registry.all()) {
            for (String i : d.items()) it.computeIfAbsent(i, k -> new ArrayList<>()).add(d);
            if (d.isSet()) st.computeIfAbsent(d.setId(), k -> new ArrayList<>()).add(d);
        }
        byItem = Map.copyOf(it);
        bySet = Map.copyOf(st);
    }

    /** Effect carried by an item definition (tooltips), or null. */
    public UniqueEffectDef ofItem(String defId) {
        List<UniqueEffectDef> l = byItem.get(defId);
        return l == null || l.isEmpty() ? null : l.getFirst();
    }

    public List<UniqueEffectDef> ofSet(String setId) {
        return bySet.getOrDefault(setId, List.of());
    }

    public List<UniqueEffectDef> active(PlayerSession s) {
        Active a = s.attachment(KEY);
        return a == null ? List.of() : List.copyOf(a.effects);
    }

    /** Hidden engravings forced by gear (EngravingService hook). */
    public Collection<String> patches(PlayerSession s) {
        Active a = s.attachment(KEY);
        return a == null ? List.of() : a.patches;
    }

    // ------------------------------------------------------------------ rebuild (stat recompute)

    @Override
    public void contribute(PlayerSession s, StatAccumulator acc) {
        if (!s.hasCharacter()) return;
        List<RpgItemView> gear = items.equipped(s.player());
        Map<UniqueEffectDef, Double> found = new java.util.LinkedHashMap<>();
        Map<String, Set<String>> setPieces = new HashMap<>();
        for (RpgItemView v : gear) {
            List<UniqueEffectDef> l = byItem.get(v.defId());
            if (l != null) for (UniqueEffectDef d : l) {
                double scale = d.qualityScaled() ? 0.8 + 0.05 * Math.clamp(v.quality(), 0, 4) : 1;
                found.merge(d, scale, Math::max);
            }
            if (v.def().setId() != null) setPieces.computeIfAbsent(v.def().setId(), k -> new HashSet<>()).add(v.defId());
        }
        for (Map.Entry<String, Set<String>> e : setPieces.entrySet()) {
            for (UniqueEffectDef d : bySet.getOrDefault(e.getKey(), List.of())) if (e.getValue().size() >= d.setPieces()) found.putIfAbsent(d, 1.0);
        }
        Active old = s.attachment(KEY);
        Set<String> sig = new HashSet<>();
        found.forEach((d, sc) -> sig.add(d.id() + "@" + sc));
        if (old != null && old.signature.equals(sig)) return;
        Active a = new Active();
        a.signature = Set.copyOf(sig);
        int slot = 0;
        for (Map.Entry<UniqueEffectDef, Double> e : found.entrySet()) {
            UniqueEffectDef d = e.getKey();
            a.effects.add(d);
            for (Proc p : d.procs()) a.procs.computeIfAbsent(p.trigger(), k -> new ArrayList<>()).add(new Bound(d, p, slot++, e.getValue()));
            for (Modifier m : d.modifiers()) {
                (m.kind() == UniqueEffectDef.ModKind.DEALING ? a.dealing : a.taking).add(new BoundMod(d, m, e.getValue()));
            }
            a.patches.addAll(d.skillPatches());
        }
        a.ready = new long[slot];
        if (old != null) {
            // keep running cooldowns of procs that stay equipped (no re-equip cooldown reset)
            for (Trigger t : Trigger.values()) for (Bound nb : a.of(t)) for (Bound ob : old.of(t))
                if (ob.def().id().equals(nb.def().id()) && ob.proc() == nb.proc() && ob.slot() < old.ready.length) a.ready[nb.slot()] = old.ready[ob.slot()];
        }
        s.attach(KEY, a);
        if (!a.of(Trigger.INTERVAL).isEmpty()) intervalHolders.add(s.uuid());
        else intervalHolders.remove(s.uuid());
        if (old != null) summons.dropMissing(s.player(), sig);
    }

    // ------------------------------------------------------------------ events

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(RpgDamageEvent e) {
        DamageRequest r = e.request();
        double mult = 1;
        Combatant atk = r.attacker();
        if (atk != null && atk.isPlayer() && atk.entity() instanceof Player p) {
            PlayerSession s = plugin.sessions().active(p);
            Active a = s == null ? null : s.attachment(KEY);
            if (a != null && !a.dealing.isEmpty()) {
                Ctx c = ctx(s, p, r, e.crit());
                for (BoundMod m : a.dealing) if (matches(m.mod().when(), c)) mult *= 1 + (m.mod().multiplier() - 1) * m.scale();
            }
        }
        Combatant tgt = r.target();
        if (tgt != null && tgt.isPlayer() && tgt.entity() instanceof Player p) {
            PlayerSession s = plugin.sessions().active(p);
            Active a = s == null ? null : s.attachment(KEY);
            if (a != null && !a.taking.isEmpty()) {
                Ctx c = new Ctx(s, p, tgt, atk == null ? null : atk.entity(), atk, r.element(), r.sourceSkill(), Set.of(), e.crit(), r.type());
                for (BoundMod m : a.taking) if (matches(m.mod().when(), c)) mult *= 1 + (m.mod().multiplier() - 1) * m.scale();
            }
        }
        if (mult != 1) e.amount(e.amount() * mult);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPost(RpgPostDamageEvent e) {
        DamageResult res = e.result();
        if (!res.applied()) return;
        DamageRequest r = res.request();
        String src = r.sourceSkill();
        boolean fromUnique = src != null && src.startsWith(SOURCE_PREFIX);
        Combatant atk = r.attacker();
        if (!fromUnique && atk != null && atk.isPlayer() && atk.entity() instanceof Player p && r.target() != null) {
            PlayerSession s = plugin.sessions().active(p);
            Active a = s == null ? null : s.attachment(KEY);
            if (a != null && !a.procs.isEmpty()) {
                Ctx c = ctx(s, p, r, res.crit());
                if (r.type() == DamageType.DOT) fire(a, Trigger.DOT_TICK, c);
                else if (r.type() != DamageType.THORNS && r.type() != DamageType.ENVIRONMENT) {
                    fire(a, Trigger.HIT, c);
                    if (res.crit()) fire(a, Trigger.CRIT, c);
                }
            }
        }
        Combatant tgt = r.target();
        if (tgt != null && tgt.isPlayer() && tgt.entity() instanceof Player p && atk != tgt) {
            PlayerSession s = plugin.sessions().active(p);
            Active a = s == null ? null : s.attachment(KEY);
            if (a != null && (!a.of(Trigger.DAMAGED).isEmpty() || !a.of(Trigger.LOW_HEALTH).isEmpty())) {
                Ctx c = new Ctx(s, p, tgt, atk == null ? null : atk.entity(), atk, r.element(), src, Set.of(), res.crit(), r.type());
                fire(a, Trigger.DAMAGED, c);
                double frac = s.maxHealth() <= 0 ? 1 : s.health() / s.maxHealth();
                for (Bound b : a.of(Trigger.LOW_HEALTH)) if (frac < b.proc().threshold()) fire(a, b, c);
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onKill(CombatKillEvent e) {
        Player p = e.killer();
        if (p == null || e.victim() == null) return;
        PlayerSession s = plugin.sessions().active(p);
        Active a = s == null ? null : s.attachment(KEY);
        if (a == null || a.of(Trigger.KILL).isEmpty()) return;
        LivingEntity v = e.victim().entity();
        Ctx c = new Ctx(s, p, combat.player(p), v, e.victim(), null, null, Set.of(), false, null);
        fire(a, Trigger.KILL, c);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onActivity(RpgActivityEvent e) {
        if (e.activity() != Activity.SKILL_CAST) return;
        PlayerSession s = plugin.sessions().active(e.player());
        Active a = s == null ? null : s.attachment(KEY);
        if (a == null || a.of(Trigger.CAST).isEmpty()) return;
        Ctx c = new Ctx(s, e.player(), combat.player(e.player()), null, null, null, e.key(), tags(e.key()), false, DamageType.SKILL);
        fire(a, Trigger.CAST, c);
    }

    /** Every 10 ticks: interval procs (auras, summons on a timer). */
    public void tick() {
        if (intervalHolders.isEmpty()) return;
        for (UUID id : List.copyOf(intervalHolders)) {
            Player p = plugin.getServer().getPlayer(id);
            PlayerSession s = p == null ? null : plugin.sessions().active(p);
            Active a = s == null ? null : s.attachment(KEY);
            if (a == null || a.of(Trigger.INTERVAL).isEmpty() || p.isDead()) {
                if (a == null || a.of(Trigger.INTERVAL).isEmpty()) intervalHolders.remove(id);
                continue;
            }
            if (!s.inCombat()) continue;
            Combatant me = combat.player(p);
            LivingEntity near = nearestEnemy(p, me, p.getLocation(), 8);
            Ctx c = new Ctx(s, p, me, near, near == null ? null : combat.resolve(near), null, null, Set.of(), false, null);
            fire(a, Trigger.INTERVAL, c);
        }
    }

    public void forget(UUID player) {
        intervalHolders.remove(player);
    }

    // ------------------------------------------------------------------ procs

    private Ctx ctx(PlayerSession s, Player p, DamageRequest r, boolean crit) {
        String skill = r.sourceSkill();
        return new Ctx(s, p, r.attacker(), r.target() == null ? null : r.target().entity(), r.target(), r.element(), skill,
                skill == null ? Set.of() : tags(skill), crit, r.type());
    }

    private Set<String> tags(String skill) {
        SkillService sk = plugin.services().find(SkillService.class).orElse(null);
        if (sk == null || skill == null) return Set.of();
        return sk.skill(skill).map(SkillDef::tags).orElse(Set.of());
    }

    private void fire(Active a, Trigger t, Ctx c) {
        List<Bound> list = a.of(t);
        for (int i = 0; i < list.size(); i++) fire(a, list.get(i), c);
    }

    private void fire(Active a, Bound b, Ctx c) {
        if (depth > 1 || b.slot() >= a.ready.length) return;
        long now = System.currentTimeMillis();
        if (now < a.ready[b.slot()]) return;
        Proc p = b.proc();
        if (!NO_TARGET.contains(p.trigger()) && (c.target() == null || !c.target().isValid())) return;
        if (!matches(p.when(), c)) return;
        if (p.chance() < 1 && ThreadLocalRandom.current().nextDouble() >= p.chance()) return;
        long period = Math.round(p.icd() * 1000);
        if (p.trigger() == Trigger.INTERVAL) period = Math.max(period, p.interval() * 50L);
        a.ready[b.slot()] = now + period;
        depth++;
        try {
            for (Act act : p.actions()) run(b, act, c);
        } catch (RuntimeException ex) {
            plugin.getLogger().log(java.util.logging.Level.WARNING, "Unique effect " + b.def().id() + " failed", ex);
        } finally {
            depth--;
        }
    }

    boolean matches(Cond w, Ctx c) {
        if (w == null || w == Cond.ANY) return true;
        if (w.targetStatus() != null) {
            if (c.target() == null || combat.effectStacks(c.target(), w.targetStatus()) < Math.max(1, w.minStacks())) return false;
        }
        if (w.selfStatus() != null && !combat.hasEffect(c.player(), w.selfStatus())) return false;
        if (w.element() != null && w.element() != c.element()) return false;
        if (w.source() == UniqueEffectDef.Source.SKILL && (c.skill() == null || c.skill().startsWith(SOURCE_PREFIX))) return false;
        if (w.source() == UniqueEffectDef.Source.BASIC && (c.skill() != null || c.type() == DamageType.DOT)) return false;
        if (w.skillTag() != null && !c.skillTags().contains(w.skillTag())) return false;
        if ((w.minDistance() > 0 || w.maxDistance() > 0) && c.target() != null) {
            Location a = c.player().getLocation();
            Location b = c.target().getLocation();
            if (a.getWorld() != b.getWorld()) return false;
            double d = a.distance(b);
            if (w.minDistance() > 0 && d < w.minDistance()) return false;
            if (w.maxDistance() > 0 && d > w.maxDistance()) return false;
        }
        if (w.belowHealth() > 0) {
            PlayerSession s = c.session();
            if (s.maxHealth() <= 0 || s.health() / s.maxHealth() >= w.belowHealth()) return false;
        }
        if (w.targetBelowHealth() > 0) {
            Combatant t = c.targetC();
            if (t == null || t.maxHealth() <= 0 || t.health() / t.maxHealth() >= w.targetBelowHealth()) return false;
        }
        return w.crit() == null || w.crit() == c.crit();
    }

    private void run(Bound b, Act act, Ctx c) {
        String source = SOURCE_PREFIX + b.def().id();
        double scale = b.scale();
        Player p = c.player();
        Combatant me = c.me() != null ? c.me() : combat.player(p);
        if (me == null) return;
        switch (act.type()) {
            case STATUS -> {
                int ticks = (int) Math.round(act.duration() * 20);
                for (LivingEntity e : recipients(act, c, me)) combat.applyEffect(e, act.effect(), me, ticks, act.stacks(), 0, source);
            }
            case REMOVE_STATUS -> {
                for (LivingEntity e : recipients(act, c, me)) combat.removeEffect(e, act.effect());
            }
            case BURST -> {
                Location at = act.at() == UniqueEffectDef.At.SELF || c.target() == null ? p.getLocation() : c.target().getLocation();
                Element el = act.element() != null ? act.element() : c.element() != null ? c.element() : Element.PHYSICAL;
                List<LivingEntity> hit = act.radius() <= 0 && c.target() != null ? List.of(c.target()) : enemiesAround(p, me, at, act.radius());
                for (LivingEntity e : hit) damage(me, e, el, act.coefficient() * scale, source, act.radius() > 0);
                Fx.burst(at, el, Math.max(1, act.radius()));
            }
            case CHAIN -> {
                if (c.target() == null) return;
                Element el = act.element() != null ? act.element() : Element.LIGHTNING;
                Set<LivingEntity> done = new HashSet<>();
                LivingEntity cur = c.target();
                double coef = act.coefficient() * scale;
                for (int i = 0; i < Math.max(1, act.jumps()) && cur != null; i++) {
                    done.add(cur);
                    LivingEntity next = null;
                    double best = act.range() * act.range();
                    for (LivingEntity e : enemiesAround(p, me, cur.getLocation(), act.range())) {
                        if (done.contains(e)) continue;
                        double d = e.getLocation().distanceSquared(cur.getLocation());
                        if (d < best) {
                            best = d;
                            next = e;
                        }
                    }
                    if (next == null) break;
                    Fx.link(cur.getLocation().add(0, 1, 0), next.getLocation().add(0, 1, 0), el);
                    damage(me, next, el, coef, source, true);
                    coef *= act.falloff();
                    cur = next;
                }
            }
            case HEAL -> {
                for (LivingEntity e : recipients(act, c, me)) {
                    Combatant t = combat.resolve(e);
                    if (t != null) combat.heal(me, t, me.maxHealth() * act.percent() * scale, false);
                    Fx.heal(e.getLocation());
                }
            }
            case SHIELD -> {
                int ticks = (int) Math.round(Math.max(1, act.duration()) * 20);
                for (LivingEntity e : recipients(act, c, me)) {
                    Combatant t = combat.resolve(e);
                    if (t != null) combat.applyEffect(e, "shield", me, ticks, 1, me.maxHealth() * act.percent() * scale, source);
                }
            }
            case MANA -> {
                for (LivingEntity e : recipients(act, c, me)) {
                    if (!(e instanceof Player ally)) continue;
                    PlayerSession s = plugin.sessions().active(ally);
                    if (s == null) continue;
                    s.setMana(Math.min(s.maxMana(), s.mana() + (act.amount() + s.maxMana() * act.percent()) * scale));
                }
            }
            case COOLDOWN -> {
                SkillService sk = plugin.services().find(SkillService.class).orElse(null);
                if (sk == null) return;
                long ms = Math.round(act.amount() * 1000 * scale);
                for (String id : sk.loadout(c.session())) if (!id.isEmpty()) sk.engine().reduceCooldown(c.session(), id, ms);
            }
            case SUMMON -> summons.spawn(p, b.def().id(), act, scale);
            case SPREAD -> {
                if (c.target() == null) return;
                for (String eff : act.effects()) {
                    int stacks = combat.effectStacks(c.target(), eff);
                    if (stacks <= 0) continue;
                    for (LivingEntity e : enemiesAround(p, me, c.target().getLocation(), Math.max(1, act.radius()))) {
                        if (e == c.target()) continue;
                        combat.applyEffect(e, eff, me, (int) Math.round(act.duration() * 20), stacks, 0, source);
                    }
                }
                Fx.burst(c.target().getLocation(), Element.FIRE, Math.max(1, act.radius()));
            }
        }
    }

    /** Entities an action affects according to {@code to}. */
    private List<LivingEntity> recipients(Act act, Ctx c, Combatant me) {
        Player p = c.player();
        return switch (act.to()) {
            case TARGET -> c.target() == null || !c.target().isValid() ? List.of() : List.of(c.target());
            case SELF -> List.of(p);
            case ALLIES -> {
                List<LivingEntity> out = new ArrayList<>();
                out.add(p);
                double r = Math.max(1, act.radius());
                for (Player o : p.getWorld().getPlayers()) {
                    if (o == p || o.isDead() || o.getLocation().distanceSquared(p.getLocation()) > r * r) continue;
                    Combatant oc = combat.player(o);
                    if (oc != null && !combat.harmAllowed(me, oc)) out.add(o);
                }
                yield out;
            }
            case ENEMIES -> enemiesAround(p, me, c.target() != null && act.at() == UniqueEffectDef.At.TARGET ? c.target().getLocation()
                    : p.getLocation(), Math.max(1, act.radius()));
        };
    }

    List<LivingEntity> enemiesAround(Player p, Combatant me, Location at, double radius) {
        World w = at.getWorld();
        if (w == null) return List.of();
        List<LivingEntity> out = new ArrayList<>();
        for (LivingEntity e : w.getNearbyLivingEntities(at, radius)) if (isEnemy(p, me, e)) out.add(e);
        return out;
    }

    LivingEntity nearestEnemy(Player p, Combatant me, Location at, double radius) {
        LivingEntity best = null;
        double bd = Double.MAX_VALUE;
        for (LivingEntity e : enemiesAround(p, me, at, radius)) {
            double d = e.getLocation().distanceSquared(at);
            if (d < bd) {
                bd = d;
                best = e;
            }
        }
        return best;
    }

    boolean isEnemy(Player p, Combatant me, LivingEntity e) {
        if (e == null || e == p || !e.isValid() || e.isDead() || e instanceof ArmorStand || combat.isDying(e)) return false;
        Combatant c = combat.resolve(e);
        return c != null && combat.harmAllowed(me, c);
    }

    void damage(Combatant me, LivingEntity e, Element el, double coefficient, String source, boolean aoe) {
        Combatant t = combat.resolve(e);
        if (t == null || coefficient <= 0) return;
        combat.deal(DamageRequest.builder(me, t).type(DamageType.SKILL).element(el).coefficient(coefficient).canCrit(true)
                .aoe(aoe).skill(source).build());
    }

    /** Small particle helpers (no display entities). */
    static final class Fx {
        private Fx() {
        }

        static Particle particle(Element e) {
            return switch (e == null ? Element.PHYSICAL : e) {
                case FIRE -> Particle.FLAME;
                case FROST -> Particle.SNOWFLAKE;
                case LIGHTNING -> Particle.ELECTRIC_SPARK;
                case VOID -> Particle.REVERSE_PORTAL;
                case HOLY -> Particle.END_ROD;
                case PHYSICAL -> Particle.CRIT;
            };
        }

        static Sound sound(Element e) {
            return switch (e == null ? Element.PHYSICAL : e) {
                case FIRE -> Sound.ENTITY_BLAZE_SHOOT;
                case FROST -> Sound.BLOCK_GLASS_BREAK;
                case LIGHTNING -> Sound.ENTITY_LIGHTNING_BOLT_IMPACT;
                case VOID -> Sound.ENTITY_ENDERMAN_TELEPORT;
                case HOLY -> Sound.BLOCK_BELL_RESONATE;
                case PHYSICAL -> Sound.ENTITY_PLAYER_ATTACK_SWEEP;
            };
        }

        static void burst(Location at, Element e, double radius) {
            World w = at.getWorld();
            if (w == null) return;
            Particle pt = particle(e);
            int n = (int) Math.clamp(radius * 10, 10, 48);
            for (int i = 0; i < n; i++) {
                double a = Math.PI * 2 * i / n;
                w.spawnParticle(pt, at.getX() + Math.cos(a) * radius, at.getY() + 0.3, at.getZ() + Math.sin(a) * radius, 1, 0.05, 0.1, 0.05, 0.01);
            }
            w.spawnParticle(pt, at.clone().add(0, 0.8, 0), 12, radius * 0.3, 0.4, radius * 0.3, 0.05);
            w.playSound(at, sound(e), 0.7f, 1.2f);
        }

        static void link(Location a, Location b, Element e) {
            World w = a.getWorld();
            if (w == null) return;
            Vector d = b.toVector().subtract(a.toVector());
            double len = d.length();
            if (len < 0.01) return;
            d.multiply(1 / len);
            Particle pt = particle(e);
            for (double t = 0; t <= len; t += 0.35) w.spawnParticle(pt, a.getX() + d.getX() * t, a.getY() + d.getY() * t, a.getZ() + d.getZ() * t, 1, 0, 0, 0, 0);
            w.playSound(b, sound(e), 0.5f, 1.5f);
        }

        static void heal(Location at) {
            World w = at.getWorld();
            if (w != null) w.spawnParticle(Particle.HAPPY_VILLAGER, at.clone().add(0, 1, 0), 6, 0.4, 0.5, 0.4, 0);
        }
    }
}
