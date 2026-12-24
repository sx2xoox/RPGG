package gg.resona.clazz.engine;

import gg.resona.clazz.CastRule;
import gg.resona.clazz.SkillBarState;
import gg.resona.clazz.StanceKeys;
import gg.resona.clazz.data.ClassKeys;
import gg.resona.clazz.data.SkillData;
import gg.resona.clazz.model.BasicForm;
import gg.resona.clazz.model.BasicGrowth;
import gg.resona.clazz.model.ClassDef;
import gg.resona.clazz.model.SpecDef;
import gg.resona.clazz.model.WeaponFamily;
import gg.resona.clazz.skill.Delivery;
import gg.resona.clazz.skill.Fx;
import gg.resona.clazz.skill.Scaled;
import gg.resona.clazz.skill.Selector;
import gg.resona.clazz.skill.SkillAction;
import gg.resona.clazz.skill.SkillDef;
import gg.resona.combat.CombatService;
import gg.resona.combat.Combatant;
import gg.resona.core.event.Activity;
import gg.resona.core.event.RpgActivityEvent;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Keys;
import gg.resona.profile.PlayerSession;
import gg.resona.profile.SessionRegistry;
import gg.resona.stat.Stat;
import net.kyori.adventure.sound.Sound;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.block.Block;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;

/**
 * Server-authoritative skill casting: validation, cast times, channels, movement skills, cooldowns,
 * mana and the staff-family basic bolt. Main thread only.
 */
public final class SkillEngine {

    /** Tunables from {@code modules/clazz.yml} → {@code casting}. */
    public record Config(long gcdMillis, double cdrCap, double boltMinSeconds, double rangeTolerance,
                         int feedbackTicks) {
    }

    /** Why a cast did not start. Lang key {@code clazz.cast.<id>}. */
    public enum Fail {
        EMPTY_SLOT, NOT_LEARNED, LEVEL, BUSY, MOVING, SILENCED, COOLDOWN, NO_MANA, NO_TARGET, OUT_OF_RANGE, DENIED, DEAD;

        public String key() {
            return "clazz.cast." + name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    private static final NamespacedKey SLOW_KEY = Keys.of("clazz_cast_slow");

    private final CombatService combat;
    private final SessionRegistry sessions;
    private final SkillRuntime runtime;
    private final ActionExecutor exec;
    private final Function<String, SkillDef> skills;
    private final Function<String, ClassDef> classes;
    private final List<CastRule> castRules = new CopyOnWriteArrayList<>();
    private final Set<UUID> busy = new HashSet<>();
    /** Bolt per family, spec and growth step. */
    private final Map<String, SkillDef> boltDefs = new HashMap<>();
    private final SwingAttack swingAttack;
    private Config config;
    private Function<PlayerSession, SpecDef> specResolver = s -> null;
    /** A finisher is dealing its damage (its own hits do not count towards the next one). */
    private boolean finishing;
    private boolean hudShowsFeedback;
    private SkillModifiers modifiers = SkillModifiers.NONE;
    private SkillOverlay overlay = SkillOverlay.NONE;
    /** Weapon family whose {@code by_weapon} variant a character casts (held family, else chosen). */
    private Function<PlayerSession, gg.resona.item.model.WeaponType> familyResolver = s -> null;

    public SkillEngine(CombatService combat, SessionRegistry sessions, SkillRuntime runtime, ActionExecutor exec,
                       Function<String, SkillDef> skills, Function<String, ClassDef> classes, Config config) {
        this.combat = combat;
        this.sessions = sessions;
        this.runtime = runtime;
        this.exec = exec;
        this.skills = skills;
        this.classes = classes;
        this.config = config;
        this.swingAttack = new SwingAttack(combat, exec, runtime);
    }

    public void configure(Config config) {
        this.config = config;
    }

    public Config config() {
        return config;
    }

    /** Content reloaded: drop derived definitions. */
    public void contentReloaded() {
        boltDefs.clear();
        swingAttack.contentReloaded();
    }

    /** Installs the talent hook (null = none). Also shared with the action executor. */
    public void modifiers(SkillModifiers m) {
        this.modifiers = m == null ? SkillModifiers.NONE : m;
        exec.modifiers(withOverlay(this.modifiers));
    }

    /** Installs the build layer (engravings, crossing, gear patches); null = none. */
    public void overlay(SkillOverlay o) {
        this.overlay = o == null ? SkillOverlay.NONE : o;
        exec.modifiers(withOverlay(this.modifiers));
    }

    public SkillOverlay overlay() {
        return overlay;
    }

    /** Talent modifiers with the overlay's power factor folded in (what the action executor sees). */
    private SkillModifiers withOverlay(SkillModifiers m) {
        return new SkillModifiers() {
            @Override
            public double power(PlayerSession s, SkillDef skill) {
                return m.power(s, skill) * overlay.powerFactor(s, skill);
            }

            @Override
            public double cooldownFactor(PlayerSession s, SkillDef skill) {
                return m.cooldownFactor(s, skill);
            }

            @Override
            public double costFactor(PlayerSession s, SkillDef skill) {
                return m.costFactor(s, skill);
            }

            @Override
            public void skillHit(Player caster, SkillDef skill, LivingEntity target) {
                m.skillHit(caster, skill, target);
            }
        };
    }

    /** Rank a character casts a skill at: its learned rank, or the crossing rank for its borrowed skill. */
    public int rankOf(PlayerSession s, SkillData data, String id) {
        int r = data.rank(id);
        if (r > 0 || id == null || id.isEmpty()) return r;
        return id.equals(overlay.crossSkill(s)) ? overlay.crossRank(s) : 0;
    }

    public SkillModifiers modifiers() {
        return modifiers;
    }

    public void familyResolver(Function<PlayerSession, gg.resona.item.model.WeaponType> f) {
        this.familyResolver = f == null ? s -> null : f;
    }

    /** The definition a character casts right now: the {@code by_weapon} variant of its weapon family. */
    public SkillDef resolve(PlayerSession s, SkillDef skill) {
        if (skill == null) return null;
        if (!skill.hasVariants()) return overlay.apply(s, skill);
        return overlay.apply(s, skill.forFamily(family(s)));
    }

    /** The weapon variant a character would cast, before the build overlay (engraving previews). */
    public SkillDef variant(PlayerSession s, SkillDef skill) {
        return skill == null || !skill.hasVariants() ? skill : skill.forFamily(family(s));
    }

    /** Weapon family the character's skills follow right now (held, else last chosen), or null. */
    public gg.resona.item.model.WeaponType family(PlayerSession s) {
        try {
            return familyResolver.apply(s);
        } catch (RuntimeException ex) {
            return null;
        }
    }

    public void hudShowsFeedback(boolean v) {
        this.hudShowsFeedback = v;
    }

    public void addCastRule(CastRule rule) {
        castRules.add(rule);
    }

    public void removeCastRule(CastRule rule) {
        castRules.remove(rule);
    }

    public CasterState state(PlayerSession s) {
        return s.attachment(CasterState.KEY, CasterState::new);
    }

    public static SkillData data(PlayerSession s) {
        return s.character().get(ClassKeys.SKILLS).normalize();
    }

    // ------------------------------------------------------------------ cooldown math

    public long cooldownMillis(PlayerSession s, SkillDef skill, int rank) {
        double base = skill.cooldown().at(rank) * Math.clamp(modifiers.cooldownFactor(s, skill), 0, 1)
                * Math.clamp(overlay.cooldownScale(s, skill), 0.1, 4);
        return Cooldowns.effectiveMillis(base, s.stat(Stat.COOLDOWN_REDUCTION), config.cdrCap());
    }

    /** Content mana cost at a rank (no character modifiers). */
    public static double manaCost(SkillDef skill, int rank) {
        return Math.max(0, skill.cost().at(rank));
    }

    /** Mana a character pays for the skill at a rank (talent cost reductions applied). */
    public double manaCost(PlayerSession s, SkillDef skill, int rank) {
        return manaCost(skill, rank) * Math.clamp(modifiers.costFactor(s, skill), 0, 1);
    }

    /**
     * Shortens the remaining cooldown of a skill (talent refunds). The global cooldown is not affected.
     * Returns true when the skill was cooling down.
     */
    public boolean reduceCooldown(PlayerSession s, String skill, long millis) {
        CasterState st = state(s);
        long now = System.currentTimeMillis();
        long ready = st.readyAt(skill);
        if (ready <= now || millis <= 0) return false;
        st.readyAt.put(skill, Math.max(now, ready - millis));
        return true;
    }

    // ------------------------------------------------------------------ casting

    /**
     * Casts the skill in loadout slot {@code slot} (0-based).
     *
     * @return null on success (cast started or fired), else the reason
     */
    public Fail cast(PlayerSession s, int slot) {
        Player p = s.player();
        CasterState st = state(s);
        if (!s.hasCharacter() || s.isLoading() || p.isDead() || combat.isDying(p) || s.isDead()) return Fail.DEAD;
        SkillData data = data(s);
        List<String> bar = data.loadout;
        String id = slot >= 0 && slot < bar.size() ? bar.get(slot) : "";
        if (id == null || id.isEmpty()) return fail(s, st, Fail.EMPTY_SLOT);
        SkillDef skill = resolve(s, skills.apply(id));
        int rank = rankOf(s, data, id);
        if (skill == null || rank < 1 || !(skill.classId().equals(s.classId()) || id.equals(overlay.crossSkill(s))))
            return fail(s, st, Fail.NOT_LEARNED);

        CasterState.Cast current = st.cast;
        if (current != null) {
            if (current.channel && current.skill.id().equals(id)) {
                endCast(s, st, false);
                return null;
            }
            return fail(s, st, Fail.BUSY);
        }
        if (st.motion != null) return fail(s, st, Fail.MOVING);
        if (s.level() < skill.level()) return fail(s, st, Fail.LEVEL);
        if (!combat.canCast(p)) return fail(s, st, Fail.SILENCED);
        for (CastRule r : castRules) {
            String deny;
            try {
                deny = r.deny(s, skill);
            } catch (Exception ex) {
                p.getServer().getLogger().log(java.util.logging.Level.SEVERE, "Cast rule failed: " + r.getClass().getName(), ex);
                deny = Fail.DENIED.key();
            }
            if (deny != null) return fail(s, st, Fail.DENIED, deny);
        }
        long now = System.currentTimeMillis();
        if (now >= st.gcdUntil && st.recalls(id, runtime.tick()) && recall(s, st, skill, rank)) return null;
        if (now < st.gcdUntil || now < st.readyAt(id)) return fail(s, st, Fail.COOLDOWN);
        double cost = manaCost(s, skill, rank);
        if (s.mana() + 1e-6 < cost) return fail(s, st, Fail.NO_MANA);

        Aim aim = aim(s, skill);
        // a flanking step with nobody in sight is a leap back instead
        if (aim == null && skill.delivery() instanceof Delivery.Flank) aim = new Aim(null, p.getLocation(), p.getEyeLocation().getDirection());
        if (aim == null) return fail(s, st, Fail.NO_TARGET);

        int castTicks = (int) Math.round(skill.castTime().at(rank) * 20);
        if (castTicks > 0 && !(skill.delivery() instanceof Delivery.Channel)) {
            CasterState.Cast c = st.beginCast(skill, rank, slot, runtime.tick(), runtime.tick() + castTicks, false);
            c.primary = aim.primary;
            c.point = aim.point;
            c.direction = aim.direction;
            slow(p, skill.castSlow());
            busy.add(s.uuid());
            exec.fx().sound(CAST_START, p.getLocation());
            return null;
        }
        execute(s, st, skill, rank, slot, aim);
        return null;
    }

    /** Played when a skill with a cast time starts casting. */
    private static final Fx.Sound CAST_START =
            new Fx.Sound("minecraft:block.amethyst_block.resonate", 0.6f, 1.4f, Fx.At.CASTER);

    /** Resolved aim of a cast. */
    private record Aim(LivingEntity primary, Location point, Vector direction) {
    }

    private Aim aim(PlayerSession s, SkillDef skill) {
        Player p = s.player();
        Vector eyeDir = p.getEyeLocation().getDirection();
        return switch (skill.aim()) {
            case ENEMY -> {
                LivingEntity t = exec.targets().raycast(p, skill.range(), Selector.Who.ENEMIES);
                if (t == null) yield null;
                Vector dir = TargetFinder.center(t).toVector().subtract(p.getEyeLocation().toVector());
                yield new Aim(t, TargetFinder.center(t), dir.lengthSquared() < 1e-6 ? eyeDir : dir.normalize());
            }
            case ALLY -> {
                LivingEntity t = exec.targets().raycast(p, skill.range(), Selector.Who.ALLIES);
                if (t == null) t = p;
                yield new Aim(t, t.getLocation(), eyeDir);
            }
            case GROUND -> new Aim(null, exec.targets().groundPoint(p, skill.range()), eyeDir);
            case DIRECTION, SELF -> new Aim(null, p.getLocation(), eyeDir);
        };
    }

    /** Re-validates a finished cast time and fires it. */
    private void completeCast(PlayerSession s, CasterState st) {
        CasterState.Cast c = st.cast;
        st.cast = null;
        unslow(s.player());
        Player p = s.player();
        if (!combat.canCast(p)) {
            fail(s, st, Fail.SILENCED);
            return;
        }
        double cost = manaCost(s, c.skill, c.rank);
        if (s.mana() + 1e-6 < cost) {
            fail(s, st, Fail.NO_MANA);
            return;
        }
        Aim aim;
        switch (c.skill.aim()) {
            case ENEMY -> {
                LivingEntity t = c.primary;
                if (t == null || !t.isValid() || !exec.targets().isEnemy(p, t)) {
                    fail(s, st, Fail.NO_TARGET);
                    return;
                }
                Location tc = TargetFinder.center(t);
                double range = c.skill.range() + config.rangeTolerance();
                if (!tc.getWorld().equals(p.getWorld()) || tc.distanceSquared(p.getEyeLocation()) > range * range) {
                    fail(s, st, Fail.OUT_OF_RANGE);
                    return;
                }
                if (!TargetFinder.clearPath(p.getWorld(), p.getEyeLocation().toVector(), tc.toVector())) {
                    fail(s, st, Fail.NO_TARGET);
                    return;
                }
                aim = new Aim(t, tc, tc.toVector().subtract(p.getEyeLocation().toVector()).normalize());
            }
            case ALLY -> {
                LivingEntity t = c.primary;
                if (t == null || !t.isValid() || !exec.targets().isAlly(p, t)
                        || t.getLocation().distanceSquared(p.getLocation()) > Math.pow(c.skill.range() + config.rangeTolerance(), 2)) {
                    t = p;
                }
                aim = new Aim(t, t.getLocation(), p.getEyeLocation().getDirection());
            }
            case GROUND -> aim = new Aim(null, c.point, p.getEyeLocation().getDirection());
            default -> aim = new Aim(null, p.getLocation(), p.getEyeLocation().getDirection());
        }
        execute(s, st, c.skill, c.rank, c.slot, aim);
    }

    /** Pays, starts cooldowns and runs the delivery. */
    private void execute(PlayerSession s, CasterState st, SkillDef skill, int rank, int slot, Aim aim) {
        Player p = s.player();
        Combatant me = combat.player(p);
        if (me == null) return;
        s.setMana(s.mana() - manaCost(s, skill, rank));
        long now = System.currentTimeMillis();
        st.startCooldown(skill.id(), now, cooldownMillis(s, skill, rank));
        st.gcdUntil = now + config.gcdMillis();
        st.gcdTotal = config.gcdMillis();
        st.lastStanceActivity = now;
        st.recordSkill(skill.id());
        new gg.resona.clazz.event.SkillCastEvent(p, skill.id()).callEvent();

        Location origin = switch (skill.aim()) {
            case ENEMY -> aim.point.clone();
            case ALLY -> aim.primary.getLocation();
            case GROUND -> aim.point.clone();
            case DIRECTION, SELF -> p.getLocation();
        };
        SkillContext ctx = new SkillContext(p, me, skill, rank, origin, aim.direction.clone(), aim.primary, 1.0);
        SkillContext atCaster = ctx.withOrigin(p.getLocation());
        exec.run(skill.onCast(), atCaster);

        switch (skill.delivery()) {
            case Delivery.Instant i -> exec.run(skill.actions(), ctx);
            case Delivery.Projectile pr -> runtime.fire(pr, ctx, skill.actions());
            case Delivery.Channel ch -> {
                long ticks = Math.max(1, Math.round(ch.duration().at(rank) * 20));
                CasterState.Cast c = st.beginCast(skill, rank, slot, runtime.tick(), runtime.tick() + ticks, true);
                c.primary = aim.primary;
                c.point = aim.point;
                c.direction = aim.direction;
                c.nextPulseTick = runtime.tick();
                slow(p, 1 - ch.moveFactor());
                busy.add(s.uuid());
                tickChannel(s, st, c);
            }
            case Delivery.Dash d -> startDash(s, st, skill, rank, d, aim.primary);
            case Delivery.Leap l -> startLeap(s, st, skill, rank, l, aim.point);
            case Delivery.Blink b -> blink(p, ctx, skill, b);
            case Delivery.Flank f -> {
                if (aim.primary != null && Footing.flank(p, aim.primary)) {
                    Vector to = aim.primary.getLocation().toVector().subtract(p.getLocation().toVector());
                    exec.run(skill.actions(), ctx.withDirection(Geometry.flatten(to)));
                } else {
                    exec.run(f.retreatActions(), atCaster);
                    startDash(s, st, skill.delivered(f.retreat(), List.of()), rank, f.retreat(), null);
                }
            }
        }

        boolean hostile = aim.primary != null && aim.primary != p && exec.targets().isEnemy(p, aim.primary);
        if (hostile) s.tagCombat(combat.config().combatTagMillis());
        RpgActivityEvent.fire(p, Activity.SKILL_CAST, skill.id(), 1,
                Map.of("class", skill.classId(), "rank", Integer.toString(rank), "slot", Integer.toString(slot + 1)));
    }

    // ------------------------------------------------------------------ channel & motion

    private void tickChannel(PlayerSession s, CasterState st, CasterState.Cast c) {
        Player p = s.player();
        long now = runtime.tick();
        if (now >= c.endTick) {
            endCast(s, st, false);
            return;
        }
        if (now < c.nextPulseTick) return;
        Delivery.Channel ch = (Delivery.Channel) c.skill.delivery();
        c.nextPulseTick = now + ch.interval();
        Combatant me = combat.player(p);
        if (me == null) {
            endCast(s, st, false);
            return;
        }
        LivingEntity primary = c.primary;
        if (c.skill.aim() == SkillDef.Aim.ENEMY) {
            if (primary == null || !primary.isValid() || !exec.targets().isEnemy(p, primary)
                    || primary.getLocation().distanceSquared(p.getLocation()) > Math.pow(c.skill.range() + config.rangeTolerance(), 2)) {
                endCast(s, st, false);
                return;
            }
        }
        Location origin = switch (c.skill.aim()) {
            case ENEMY -> TargetFinder.center(primary);
            case GROUND -> c.point;
            case ALLY -> primary != null && primary.isValid() ? primary.getLocation() : p.getLocation();
            default -> p.getLocation();
        };
        Vector dir = p.getEyeLocation().getDirection();
        SkillContext ctx = new SkillContext(p, me, c.skill, c.rank, origin, dir, primary, 1.0);
        exec.run(c.skill.actions(), ctx);
    }

    private void startDash(PlayerSession s, CasterState st, SkillDef skill, int rank, Delivery.Dash d, LivingEntity target) {
        Player p = s.player();
        Vector dir = Geometry.flatten(p.getEyeLocation().getDirection());
        double want = d.distance();
        double climb = 0;
        if (d.toTarget() && target != null && target.isValid()) {
            Vector to = target.getLocation().toVector().subtract(p.getLocation().toVector());
            climb = climbFor(to.getY());
            to.setY(0);
            if (to.lengthSquared() > 1e-6) dir = to.clone().normalize();
            want = dashToTargetDistance(to.length(), d.distance(), d.stopShort());
        } else if (d.backward()) {
            dir.multiply(-1);
        }
        Vector start = p.getLocation().toVector();
        if (climb > 0) {
            // target on a ledge above: the chain reels the caster up and over the lip to the target's height along
            // an arc. Any block on the way (ceiling, overhang, wall) ends the motion there, and the arrival reach
            // check then refuses the hit, so a climbing dash never hits through a ceiling.
            Vector end = start.clone().add(dir.clone().multiply(want)).add(new Vector(0, climb, 0));
            double arc = climbArc(climb);
            st.motion = new CasterState.Motion(skill, rank, runtime.tick(), d.ticks(), start, end, dir, false, arc);
            st.motion.climb = true;
            st.motion.stopAt = climbStopTick(p.getWorld(), start, end, arc, d.ticks());
            st.motion.target = target;
            busy.add(s.uuid());
            p.setFallDistance(0);
            steer(p, st.motion, 1);
            return;
        }
        double dist = clearDistance(p, dir, want);
        Vector end = start.clone().add(dir.clone().multiply(dist));
        st.motion = new CasterState.Motion(skill, rank, runtime.tick(), d.ticks(), start, end, dir, false, d.lift());
        if (d.toTarget()) st.motion.target = target;
        busy.add(s.uuid());
        Vector v = dir.clone().multiply(dist / d.ticks());
        v.setY(d.lift());
        p.setVelocity(v);
        p.setFallDistance(0);
    }

    /** Highest ledge a target dash climbs to (blocks above the caster's feet). */
    static final double MAX_CLIMB = 5.0;

    /**
     * Height a target dash climbs for a target {@code rise} blocks above the caster's feet: none for steps and
     * slopes the dash walks over (up to 1.2 blocks), otherwise the rise up to {@link #MAX_CLIMB}.
     */
    static double climbFor(double rise) {
        if (rise <= 1.2) return 0;
        return Math.min(rise, MAX_CLIMB);
    }

    /** Extra height at the middle of a climbing dash so the feet clear the lip of the ledge. */
    static double climbArc(double climb) {
        return Math.min(1.75, 1.0 + 0.15 * climb);
    }

    /** Position of a climbing dash at fraction {@code t}: straight line from start to end plus the arc. */
    static Vector climbPoint(Vector start, Vector end, double arc, double t) {
        Vector v = start.clone().add(end.clone().subtract(start).multiply(t));
        return v.setY(v.getY() + arc * 4 * t * (1 - t));
    }

    /**
     * Step at which a climbing dash stops: the last step whose path from the previous one is free of blocks at the
     * feet, waist and top of the head ({@code ticks} when the whole arc is clear).
     */
    private static int climbStopTick(World w, Vector start, Vector end, double arc, int ticks) {
        Vector prev = start;
        for (int k = 1; k <= ticks; k++) {
            Vector next = climbPoint(start, end, arc, (double) k / ticks);
            Vector step = next.clone().subtract(prev);
            double len = step.length();
            if (len > 1e-6) {
                Vector dir = step.clone().multiply(1.0 / len);
                for (double h : new double[]{0.2, 1.0, 1.85}) {
                    Location from = prev.clone().add(new Vector(0, h, 0)).toLocation(w);
                    if (w.rayTraceBlocks(from, dir, len + 0.3, FluidCollisionMode.NEVER, true) != null) return k - 1;
                }
            }
            prev = next;
        }
        return ticks;
    }

    private void startLeap(PlayerSession s, CasterState st, SkillDef skill, int rank, Delivery.Leap l, Location target) {
        Player p = s.player();
        Vector start = p.getLocation().toVector();
        Vector end = target.toVector();
        Vector flat = end.clone().subtract(start);
        flat.setY(0);
        double arc = Math.min(4.0, 1.2 + flat.length() * 0.22);
        st.motion = new CasterState.Motion(skill, rank, runtime.tick(), l.ticks(), start, end, Geometry.flatten(flat), true, arc);
        busy.add(s.uuid());
        p.setFallDistance(0);
        steer(p, st.motion, 1);
    }

    /** Sets the velocity that brings the player to the motion's position at step {@code k}. */
    private static void steer(Player p, CasterState.Motion m, int k) {
        double t = Math.min(1.0, (double) k / m.ticks);
        Vector desired = m.start.clone().add(m.end.clone().subtract(m.start).multiply(t));
        if (m.leap) desired.setY(desired.getY() + m.arcHeight * 4 * t * (1 - t));
        if (m.climb) desired = climbPoint(m.start, m.end, m.arcHeight, t);
        Vector v = desired.subtract(p.getLocation().toVector());
        if (!m.leap && !m.climb) v.setY(p.getVelocity().getY());
        double max = 3.5;
        if (v.lengthSquared() > max * max) v.normalize().multiply(max);
        p.setVelocity(v);
    }

    private void tickMotion(PlayerSession s, CasterState st) {
        CasterState.Motion m = st.motion;
        Player p = s.player();
        long k = runtime.tick() - m.startTick + 1;
        p.setFallDistance(0);
        Combatant me = combat.player(p);
        if (me == null || !combat.canAct(p)) {
            st.motion = null;
            return;
        }
        if (!m.leap) {
            Delivery.Dash d = (Delivery.Dash) m.skill.delivery();
            if (d.trail() != null) exec.fx().trail(d.trail(), p.getLocation());
            if (!d.pathActions().isEmpty()) {
                BoundingBox box = p.getBoundingBox().expand(d.hitRadius());
                for (LivingEntity e : p.getWorld().getNearbyLivingEntities(p.getLocation(), d.hitRadius() + 2)) {
                    if (m.passed.contains(e.getUniqueId()) || !box.overlaps(e.getBoundingBox()) || !exec.targets().isEnemy(p, e)) continue;
                    m.passed.add(e.getUniqueId());
                    SkillContext hit = new SkillContext(p, me, m.skill, m.rank, TargetFinder.center(e), m.dir, e, 1.0);
                    exec.run(d.pathActions(), hit);
                }
            }
        } else {
            Delivery.Leap l = (Delivery.Leap) m.skill.delivery();
            if (l.trail() != null) exec.fx().trail(l.trail(), p.getLocation());
        }
        boolean landedEarly = m.leap && k > m.ticks / 2 && p.getVelocity().getY() <= 0
                && !p.getLocation().subtract(0, 0.1, 0).getBlock().isPassable();
        // dash to a target: stop as soon as the caster is stop_short away (client lag makes the steer overshoot)
        boolean reached = !m.leap && m.target != null && m.target.isValid()
                && flatDistance(p.getLocation(), m.target.getLocation()) <= ((Delivery.Dash) m.skill.delivery()).stopShort()
                && (!m.climb || p.getY() >= m.end.getY() - 0.5);
        if (k >= m.ticks || (m.climb && k >= m.stopAt) || landedEarly || reached) {
            st.motion = null;
            p.setVelocity(m.target != null ? new Vector(0, Math.min(0, p.getVelocity().getY()), 0)
                    : m.dir.clone().multiply(m.leap ? 0.05 : 0.15));
            p.setFallDistance(0);
            LivingEntity arrivalTarget = m.target != null && m.target.isValid() && !m.target.isDead() ? m.target : null;
            // the dash was cut short (wall, ledge) or the target ran behind cover: no hit from afar or through walls
            if (arrivalTarget != null && !arrivalInReach(p, arrivalTarget, ((Delivery.Dash) m.skill.delivery()).stopShort())) {
                arrivalTarget = null;
            }
            // after a backward dash the caster still faces the enemy: arrival actions follow the look direction
            Vector arriveDir = !m.leap && ((Delivery.Dash) m.skill.delivery()).backward()
                    ? p.getEyeLocation().getDirection() : m.dir;
            SkillContext ctx = new SkillContext(p, me, m.skill, m.rank,
                    arrivalTarget != null ? TargetFinder.center(arrivalTarget) : p.getLocation(), arriveDir, arrivalTarget, 1.0);
            exec.run(m.skill.actions(), ctx);
            return;
        }
        steer(p, m, (int) k + 1);
    }

    /** Arrival reach of a target dash: {@code stop_short} plus melee slack, same world, clear line from the eyes. */
    static final double ARRIVAL_SLACK = 2.0;

    private static boolean arrivalInReach(Player p, LivingEntity target, double stopShort) {
        if (!target.getWorld().equals(p.getWorld())) return false;
        if (!arrivalWithin(flatDistance(p.getLocation(), target.getLocation()), Math.abs(target.getY() - p.getY()), stopShort)) return false;
        return TargetFinder.clearPath(p.getWorld(), p.getEyeLocation().toVector(), target.getBoundingBox().getCenter());
    }

    /** Pure reach rule of {@link #arrivalInReach}: horizontal ≤ stop_short + slack, vertical ≤ 3 blocks. */
    static boolean arrivalWithin(double flat, double dy, double stopShort) {
        return flat <= stopShort + ARRIVAL_SLACK && dy <= 3.0;
    }

    private static double flatDistance(Location a, Location b) {
        double dx = a.getX() - b.getX(), dz = a.getZ() - b.getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }

    /** Dash length toward a target: up to {@code max}, stopping {@code stopShort} blocks before it. */
    static double dashToTargetDistance(double toTarget, double max, double stopShort) {
        return Math.clamp(toTarget - stopShort, 0, max);
    }

    /** Distance the player can travel along {@code dir} before hitting a wall (feet and head rays). */
    private static double clearDistance(Player p, Vector dir, double max) {
        World w = p.getWorld();
        Location base = p.getLocation();
        double best = max;
        for (double h : new double[]{0.4, 1.5}) {
            RayTraceResult r = w.rayTraceBlocks(base.clone().add(0, h, 0), dir, max + 0.5, FluidCollisionMode.NEVER, true);
            if (r != null) best = Math.min(best, r.getHitPosition().distance(base.clone().add(0, h, 0).toVector()) - 0.6);
        }
        return Math.max(0, best);
    }

    /** Farther than this from the spot a recall is off: something else (a gate, a portal) moved the player meanwhile. */
    private static final double RECALL_RANGE = 32;

    /** Second press of a recalling blink: back to where it left from. False when that spot is no longer there to stand on. */
    private boolean recall(PlayerSession s, CasterState st, SkillDef skill, int rank) {
        Location at = st.recall.at();
        st.recall = null;
        Player p = s.player();
        Combatant me = combat.player(p);
        if (me == null || !(skill.delivery() instanceof Delivery.Blink b) || !p.getWorld().equals(at.getWorld())
                || p.getLocation().distanceSquared(at) > RECALL_RANGE * RECALL_RANGE) return false;
        Location dest = Footing.standable(at);
        if (dest == null) return false;
        dest = dest.clone();
        dest.setYaw(p.getLocation().getYaw());
        dest.setPitch(p.getLocation().getPitch());
        SkillContext ctx = new SkillContext(p, me, skill, rank, p.getLocation(), p.getEyeLocation().getDirection(), null, 1.0);
        exec.run(b.departActions(), ctx);
        p.teleport(dest);
        p.setFallDistance(0);
        st.gcdUntil = System.currentTimeMillis() + config.gcdMillis();
        st.gcdTotal = config.gcdMillis();
        exec.run(skill.actions(), ctx.withOrigin(dest));
        return true;
    }

    private void blink(Player p, SkillContext ctx, SkillDef skill, Delivery.Blink b) {
        PlayerSession session = sessions.active(p);
        if (b.recall() > 0 && session != null) {
            state(session).recall = new CasterState.Recall(skill.id(), p.getLocation(), runtime.tick() + Math.round(b.recall() * 20));
        }
        exec.run(b.departActions(), ctx.withOrigin(p.getLocation()));
        Vector dir = p.getEyeLocation().getDirection();
        dir.setY(Math.clamp(dir.getY(), -0.35, 0.35));
        dir.normalize();
        World w = p.getWorld();
        Location from = p.getLocation().add(0, 0.6, 0);
        RayTraceResult r = w.rayTraceBlocks(from, dir, b.distance(), FluidCollisionMode.NEVER, true);
        double dist = r == null ? b.distance() : Math.max(0, r.getHitPosition().distance(from.toVector()) - 0.7);
        Location dest = null;
        for (double d = dist; d >= 0; d -= 0.5) {
            Location c = from.clone().add(dir.clone().multiply(d)).subtract(0, 0.6, 0);
            Location safe = Footing.standable(c);
            if (safe != null) {
                dest = safe;
                break;
            }
        }
        if (dest == null) dest = p.getLocation();
        dest.setYaw(p.getLocation().getYaw());
        dest.setPitch(p.getLocation().getPitch());
        p.teleport(dest);
        p.setFallDistance(0);
        exec.run(skill.actions(), ctx.withOrigin(dest));
    }

    // ------------------------------------------------------------------ cancel & tick

    /** Ends a cast or channel. {@code interrupted} shows feedback. Cast times are not charged. */
    public void endCast(PlayerSession s, CasterState st, boolean interrupted) {
        if (st.cast == null) return;
        st.cast = null;
        unslow(s.player());
        if (interrupted) {
            feedback(s, st, "clazz.cast.interrupted");
            s.player().playSound(Sound.sound(org.bukkit.Sound.BLOCK_AMETHYST_BLOCK_BREAK, Sound.Source.PLAYER, 0.8f, 0.7f));
        }
    }

    public void tick() {
        runtime.tickAll();
        if (busy.isEmpty()) return;
        for (var it = busy.iterator(); it.hasNext(); ) {
            UUID id = it.next();
            PlayerSession s = sessions.get(id);
            if (s == null || !s.hasCharacter()) {
                it.remove();
                continue;
            }
            CasterState st = s.attachment(CasterState.KEY);
            if (st == null || (st.cast == null && st.motion == null)) {
                it.remove();
                continue;
            }
            Player p = s.player();
            if (p.isDead() || !p.isOnline() || s.isDead() || combat.isDying(p)) {
                st.cast = null;
                st.motion = null;
                unslow(p);
                it.remove();
                continue;
            }
            if (st.motion != null) tickMotion(s, st);
            CasterState.Cast c = st.cast;
            if (c == null) continue;
            if (!combat.canCast(p)) {
                endCast(s, st, true);
                continue;
            }
            if (c.channel) {
                tickChannel(s, st, c);
            } else if (runtime.tick() >= c.endTick) {
                completeCast(s, st);
            } else if (c.skill.aim() == SkillDef.Aim.ENEMY && (c.primary == null || !c.primary.isValid() || c.primary.isDead())) {
                endCast(s, st, true);
            }
        }
    }

    /** Clears casting state for an unloading character and removes everything it left running. */
    public void unload(PlayerSession s) {
        CasterState st = s.attachment(CasterState.KEY);
        if (st != null) {
            st.cast = null;
            st.motion = null;
        }
        unslow(s.player());
        busy.remove(s.uuid());
        runtime.removeOwner(s.uuid());
    }

    // ------------------------------------------------------------------ cooldown persistence

    public void saveCooldowns(PlayerSession s) {
        CasterState st = s.attachment(CasterState.KEY);
        SkillData d = data(s);
        d.cooldowns.clear();
        long now = System.currentTimeMillis();
        if (st != null) {
            for (Map.Entry<String, Long> e : st.readyAt.entrySet()) {
                long left = e.getValue() - now;
                if (left > 1000) d.cooldowns.put(e.getKey(), left);
            }
        }
        d.savedAt = now;
        s.character().data().markDirty();
    }

    public void restoreCooldowns(PlayerSession s) {
        SkillData d = data(s);
        if (d.cooldowns.isEmpty()) return;
        CasterState st = state(s);
        long now = System.currentTimeMillis();
        long elapsed = d.savedAt > 0 ? Math.max(0, now - d.savedAt) : 0;
        for (Map.Entry<String, Long> e : d.cooldowns.entrySet()) {
            SkillDef def = skills.apply(e.getKey());
            if (def == null) continue;
            long left = Math.min(e.getValue(), Math.round(def.cooldown().at(1) * 1000)) - elapsed;
            if (left > 0) st.startCooldown(e.getKey(), now, left);
        }
        d.cooldowns.clear();
    }

    public void resetCooldowns(PlayerSession s) {
        state(s).clearCooldowns();
    }

    // ------------------------------------------------------------------ basic bolt

    /** Fires the staff-family bolt. Returns false when on cooldown or unable to act. */
    public boolean bolt(PlayerSession s, ClassDef cls, WeaponFamily fam) {
        if (fam.bolt() == null) return false;
        Player p = s.player();
        CasterState st = state(s);
        long now = System.currentTimeMillis();
        if (now < st.boltReadyAt) return false;
        if (p.isDead() || s.isDead() || combat.isDying(p) || !combat.canAct(p)) return false;
        if ((st.cast != null && !st.cast.channel) || st.motion != null) return false;
        Combatant me = combat.player(p);
        if (me == null) return false;
        WeaponFamily.Bolt b = fam.bolt();
        gg.resona.combat.Element el = attribute(s);
        st.boltReadyAt = now + Cooldowns.attackIntervalMillis(b.cooldown(), s.stat(Stat.ATTACK_SPEED_PERCENT), config.boltMinSeconds());
        SpecDef spec = spec(s);
        BasicGrowth.Tier tier = BasicGrowth.of(spec, s.level());
        SkillDef def = boltDefs.computeIfAbsent(fam.type().id() + "/" + cls.id() + "/" + (tier.step() == 0 ? "" : spec.id()) + "/" + tier.step() + "/" + el, k -> boltDef(cls, fam, tier, spec, el));
        st.basicSeq++;
        Delivery.Projectile pr = (Delivery.Projectile) def.delivery();
        SkillContext ctx = new SkillContext(p, me, def, 1, p.getEyeLocation(), p.getEyeLocation().getDirection(), null, 1.0);
        for (var snd : b.sounds()) exec.fx().sound(snd, p.getLocation());
        runtime.fire(pr, ctx, def.actions());
        return true;
    }

    /** The effect renderer (basic-attack visuals drawn outside the skill pipeline). */
    public FxPlayer fx() {
        return exec.fx();
    }

    /** Swing basic attack of {@code basic: swing} families. Returns false when not ready or unable to act. */
    public boolean swing(PlayerSession s, ClassDef cls, WeaponFamily fam) {
        return swingAttack.swing(s, state(s), cls, fam, spec(s), attribute(s), config.boltMinSeconds());
    }

    // ------------------------------------------------------------------ basic attack growth (BasicGrowth)

    /** Installs the lookup of a character's specialization. */
    public void specs(Function<PlayerSession, SpecDef> resolver) {
        this.specResolver = resolver == null ? s -> null : resolver;
    }

    private SpecDef spec(PlayerSession s) {
        return s.hasCharacter() ? specResolver.apply(s) : null;
    }

    /** Resonance attribute of the character, or null. */
    public gg.resona.combat.Element attribute(PlayerSession s) {
        return overlay.attribute(s);
    }

    public int attributeLevel() {
        return overlay.attributeLevel();
    }

    /** Growth step of the character's basic attack. */
    public BasicGrowth.Tier basicTier(PlayerSession s) {
        return BasicGrowth.of(spec(s), s.level());
    }

    /** Colour of the character's basic attack, {@code fallback} before the specialization. */
    public String basicColor(PlayerSession s, String fallback) {
        gg.resona.combat.Element el = attribute(s);
        if (el != null) return el.id();
        return basicTier(s).step() == 0 ? fallback : spec(s).basic().color();
    }

    /** Drawing of the character's arrows, null before the specialization. */
    public String basicFlight(PlayerSession s) {
        return basicTier(s).step() == 0 ? null : spec(s).basic().art().flight();
    }

    /** A fully drawn arrow left the bow: it counts as a basic attack. */
    public void arrowShot(PlayerSession s) {
        state(s).basicSeq++;
    }

    /**
     * A basic hit landed. One attack counts once however many enemies it hits (or however often a thrown fan passes);
     * every {@link BasicGrowth#FINISHER_EVERY}-th sets off the specialization's finisher on the enemy hit.
     */
    /** A hit of the caster landed (feeds {@code rewind}). */
    public void dealt(PlayerSession s, LivingEntity target, double amount) {
        exec.dealt(s, target, amount);
    }

    public void basicLanded(PlayerSession s, LivingEntity target) {
        if (finishing || target == null) return;
        BasicGrowth.Tier tier = basicTier(s);
        if (tier.step() == 0) return;
        CasterState st = state(s);
        if (st.basicCounted == st.basicSeq) return;
        st.basicCounted = st.basicSeq;
        long now = System.currentTimeMillis();
        st.basicLanded = now - st.lastBasicHitAt > FINISHER_WINDOW_MS ? 1 : st.basicLanded + 1;
        st.lastBasicHitAt = now;
        if (st.basicLanded < BasicGrowth.FINISHER_EVERY) return;
        st.basicLanded = 0;
        Player p = s.player();
        SpecDef spec = spec(s);
        // the enemy may fall to this very hit: the finisher still goes off where it stood
        org.bukkit.Location at = target.getLocation();
        exec.fx().later(3, () -> {
            if (p.isOnline() && !p.isDead() && p.getWorld().equals(at.getWorld()) && sessions.active(p) == s) finish(p, spec, tier, target, at, attribute(s));
        });
    }

    private void finish(Player p, SpecDef spec, BasicGrowth.Tier tier, LivingEntity target, org.bukkit.Location was,
                        gg.resona.combat.Element attribute) {
        Combatant me = combat.player(p);
        if (me == null) return;
        BasicForm f = spec.basic();
        boolean alive = target.isValid() && !target.isDead();
        org.bukkit.Location at = alive ? target.getLocation() : was;
        org.bukkit.util.Vector dir = Geometry.flatten(at.toVector().subtract(p.getLocation().toVector()));
        if (dir.lengthSquared() < 1e-6) dir = Geometry.horizontal(p.getLocation().getYaw());
        SkillDef def = new SkillDef("basic_" + spec.id(), "", null, null, List.of(), "", "stick", 1, 0, Scaled.ZERO, Scaled.ZERO,
                Scaled.ZERO, 0, SkillDef.Aim.DIRECTION, 3, new Delivery.Instant(), List.of(), List.of(), Set.of("basic"));
        SkillContext ctx = new SkillContext(p, me, def, 1, at, dir, alive ? target : null, 1.0);
        Selector sel = f.radius() <= 0 ? Selector.primary(Selector.Who.ENEMIES)
                : new Selector(Selector.Target.AREA, Selector.Who.ENEMIES, Selector.Shape.CIRCLE, f.radius(), 0, 0, 0,
                Selector.Anchor.ORIGIN, Selector.DEFAULT_MAX, false, true);
        finishing = true;
        try {
            exec.run(gg.resona.clazz.build.Attribute.actions(f.actions(), f.element(), attribute), ctx);
            if (alive || f.radius() > 0) {
                exec.run(List.of(new SkillAction.Damage(sel, Scaled.constant(f.coefficient() * tier.finisherPower()),
                        attribute == null ? f.element() : attribute, false, true, false, true,
                        attribute == null ? f.hit() : gg.resona.clazz.build.Attribute.hit(f.hit(), attribute))), ctx);
            }
        } finally {
            finishing = false;
        }
    }

    /** A pause this long between hits starts the count to the finisher over. */
    private static final long FINISHER_WINDOW_MS = 6000;

    private static SkillDef boltDef(ClassDef cls, WeaponFamily f, BasicGrowth.Tier tier, SpecDef spec, gg.resona.combat.Element el) {
        WeaponFamily.Bolt b = gg.resona.clazz.build.Attribute.bolt(tier.step() == 0 ? f.bolt() : BasicGrowth.grow(f.bolt(), tier, spec.basic()), el);
        Delivery.Projectile pr = new Delivery.Projectile(b.speed(), 0, b.pierce(), b.hitRadius(), b.range(), 1, 0, 1, 1, false,
                b.trail(), b.display(), b.returns(), List.of(), b.flight());
        SkillAction dmg = new SkillAction.Damage(Selector.primary(Selector.Who.ENEMIES), Scaled.constant(b.coefficient()), b.element(),
                false, true, false, true, b.hit());
        return new SkillDef("basic_" + f.type().id(), cls.id(), null, f.type().id(), List.of(), "", "stick", 1, 0, Scaled.ZERO,
                Scaled.ZERO, Scaled.ZERO, 0, SkillDef.Aim.DIRECTION, b.range(), pr, List.of(), List.of(dmg), Set.of("basic"));
    }

    // ------------------------------------------------------------------ feedback & HUD state

    private Fail fail(PlayerSession s, CasterState st, Fail f) {
        return fail(s, st, f, f.key());
    }

    private Fail fail(PlayerSession s, CasterState st, Fail f, String key) {
        feedback(s, st, key);
        return f;
    }

    private void feedback(PlayerSession s, CasterState st, String key) {
        long t = runtime.tick();
        boolean repeat = key.equals(st.lastFeedbackKey) && t - st.lastFeedbackTick < config.feedbackTicks();
        st.lastFeedbackKey = key;
        st.lastFeedbackAt = System.currentTimeMillis();
        if (repeat) return;
        st.lastFeedbackTick = t;
        Player p = s.player();
        p.playSound(Sound.sound(org.bukkit.Sound.BLOCK_NOTE_BLOCK_BASS, Sound.Source.PLAYER, 0.6f, 0.6f));
        if (!hudShowsFeedback) p.sendActionBar(Messages.get(key));
    }

    public SkillBarState barState(PlayerSession s) {
        CasterState st = state(s);
        SkillData data = data(s);
        long now = System.currentTimeMillis();
        long gcdLeft = Math.max(0, st.gcdUntil - now);
        List<SkillBarState.Slot> slots = new ArrayList<>(Loadout.SLOTS);
        List<String> bar = Loadout.sanitize(data.loadout, id -> rankOf(s, data, id) > 0 && skills.apply(id) != null);
        for (int i = 0; i < Loadout.SLOTS; i++) {
            String id = bar.get(i);
            SkillDef def = id.isEmpty() ? null : resolve(s, skills.apply(id));
            int key = StanceKeys.keyForSkill(st.stance ? st.stanceSlot : -1, st.stance ? st.parkSlot : -1, i);
            if (def == null) {
                slots.add(new SkillBarState.Slot(i, null, null, null, 0, 0, 0, 0, true, false, false, key));
                continue;
            }
            int rank = rankOf(s, data, id);
            long left = Cooldowns.remaining(st.readyAt(id), now);
            long total = st.cooldownTotal(id);
            if (gcdLeft > left) {
                left = gcdLeft;
                total = st.gcdTotal;
            }
            double cost = manaCost(s, def, rank);
            boolean back = st.recalls(id, runtime.tick());
            if (back) {                                     // the second press is free and ready
                left = gcdLeft;
                total = st.gcdTotal;
                cost = 0;
            }
            boolean active = back || st.cast != null && st.cast.skill.id().equals(id);
            slots.add(new SkillBarState.Slot(i, id, def.icon(), Text.plain(Text.mm(def.name())),
                    rank, left, left > 0 ? total : 0, cost, s.mana() + 1e-6 >= cost, s.level() < def.level(), active, key));
        }
        SkillBarState.CastBar bar0 = null;
        if (st.cast != null) {
            double prog = st.cast.progress(runtime.tick());
            bar0 = new SkillBarState.CastBar(st.cast.skill.id(), Text.plain(Text.mm(st.cast.skill.name())),
                    st.cast.channel ? 1 - prog : prog, st.cast.channel);
        }
        long fbUntil = st.lastFeedbackKey == null ? 0 : st.lastFeedbackAt + config.feedbackTicks() * 50L + 1000;
        return new SkillBarState(st.stance, combat.canCast(s.player()), List.copyOf(slots), bar0, gcdLeft, st.gcdTotal,
                fbUntil > now ? st.lastFeedbackKey : null, fbUntil);
    }

    // ------------------------------------------------------------------ movement slow

    private static void slow(Player p, double fraction) {
        AttributeInstance inst = p.getAttribute(Attribute.MOVEMENT_SPEED);
        if (inst == null) return;
        inst.removeModifier(SLOW_KEY);
        double v = -Math.clamp(fraction, 0, 0.9);
        if (v != 0) {
            inst.addTransientModifier(new AttributeModifier(SLOW_KEY, v, AttributeModifier.Operation.MULTIPLY_SCALAR_1, EquipmentSlotGroup.ANY));
        }
    }

    public static void unslow(Player p) {
        AttributeInstance inst = p.getAttribute(Attribute.MOVEMENT_SPEED);
        if (inst != null && inst.getModifier(SLOW_KEY) != null) inst.removeModifier(SLOW_KEY);
    }

    public SkillRuntime runtime() {
        return runtime;
    }

    public ActionExecutor executor() {
        return exec;
    }
}
