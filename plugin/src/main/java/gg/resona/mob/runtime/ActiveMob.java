package gg.resona.mob.runtime;

import gg.resona.combat.Combatant;
import gg.resona.combat.Element;
import gg.resona.core.balance.Balance.MobRank;
import gg.resona.core.text.Text;
import gg.resona.mob.MobView;
import gg.resona.mob.SpawnOptions;
import gg.resona.mob.boss.BossState;
import gg.resona.mob.logic.CooldownTracker;
import gg.resona.mob.logic.LeashRules;
import gg.resona.mob.logic.MobStats;
import gg.resona.mob.model.AbilityDef;
import gg.resona.mob.model.MobAffixDef;
import gg.resona.mob.model.MobDef;
import gg.resona.stat.Stat;
import gg.resona.stat.StatSheet;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.TextDisplay;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Runtime state of one live custom mob and its {@link Combatant}. Main-thread only; owned by the mob module
 * (other modules see {@link MobView}). The health pool here is the truth; the vanilla health bar mirrors its fraction.
 */
public final class ActiveMob implements Combatant {

    /** Vanilla max health of every custom mob (display proxy only). */
    public static final double VANILLA_MAX = 20;

    public final MobDef def;
    public final Mob entity;
    public final UUID uuid;
    public final int level;
    public final MobRank rank;
    public final List<MobAffixDef> affixes;
    public final SpawnOptions options;
    public final String group;
    public final String zone;
    /** Leash anchor. Mutable: a returning mob that is hit re-anchors where it stands and fights on. */
    public Location home;
    /** Where the mob spawned; re-anchoring never moves {@link #home} further than one leash from here. */
    public final Location spawnHome;
    /** Soft leash range; {@code <= 0} = leashless (moving-event mobs never return home). */
    public final double leash;
    public final long spawnTick;

    private final StatSheet baseStats;
    private StatSheet stats;
    private double health;
    private double hpScale = 1;

    // ---------------------------------------------------------------- runtime modifiers
    /** Additive dealt-damage bonuses by source (affix, enrage ability, boss phase, boss hard enrage). */
    public final Map<String, Double> dealtBonus = new HashMap<>();
    /** Damage taken multiplier (iron skin). */
    public double takenMult = 1;
    /** Damage is ignored while > now (phase transitions, shield phase). */
    public long invulnerableUntil;
    /** Shield phase: invulnerable while any of these adds live. */
    public final Set<UUID> shieldAdds = new HashSet<>();
    public long shieldPhaseUntil;
    /** ENRAGE ability fired (nameplate marker). */
    public boolean enraged;
    /** Tick the ability enrage ends (0 = lasts until reset). */
    public long enrageUntil;

    // ---------------------------------------------------------------- AI
    public boolean awake;
    public long lastNearTick;
    public long engagedSince = -1;
    public long lastTargetTick;
    public boolean evading;
    /** The current return was caused by the unreachable check: a hit does not cancel it (no pillar pinning). */
    public boolean evadeUnreachable;
    public long evadeSince;
    public long nextAttackTick;
    public long nextAmbientTick;
    public long lastHurtSoundTick;
    public long lastReflectTick;
    /** Current target (the vanilla target too when {@link #vanillaAttack}). */
    public org.bukkit.entity.Player target;
    /** Vanilla goals perform the basic attack (melee monsters, bow skeletons); otherwise the brain drives it. */
    public boolean vanillaAttack;
    /** Last tick this mob damaged a player (unreachable-target detection). */
    public long lastDealtTick = Long.MIN_VALUE / 4;
    /** Last tick this mob took damage (combat memory for leash / target-loss grace). */
    public long lastHurtTick = Long.MIN_VALUE / 4;
    public long lastReachCheck;
    /** Tick the current target was lost (-1 = has a target); the return-home grace runs from here. */
    public long lostTargetSince = -1;
    /** Tick the mob continuously crossed its leash (-1 = inside); boss/hard-leash grace runs from here. */
    public long leashBreachSince = -1;
    /** First tick of the current run of failed path checks to the target (-1 = reachable). */
    public long unreachableSince = -1;
    /** Target position and mob-target distance when the current unreachable run began. */
    public double unreachableTargetX, unreachableTargetZ, unreachableDist;

    // ---------------------------------------------------------------- abilities
    public List<AbilityDef> abilities = List.of();
    public final CooldownTracker cooldowns = new CooldownTracker(0);
    public final Set<String> usedOnce = new HashSet<>();
    public Object cast;
    public boolean primed;
    public final Map<String, Set<UUID>> summons = new HashMap<>();
    public final long[] affixTimers;
    public double lastTrailX = Double.NaN, lastTrailZ = Double.NaN;

    // ---------------------------------------------------------------- display
    public TextDisplay plate;
    /** Health bar fill layer, a second display just in front of {@link #plate} (null without bar glyphs). */
    public TextDisplay plateFill;
    /** Extra plate height (blocks) when another mob rides this one, so the two plates stack instead of overlapping. */
    public float plateLift;
    public boolean plateDirty = true;
    public String plateSig = "";
    public double trailFraction;
    public long trailUntil;
    public double lastShownFraction = 1;

    // ---------------------------------------------------------------- bookkeeping
    public BossState boss;
    public long chunkKey = Long.MIN_VALUE;
    public UUID worldId;
    public boolean removed;
    public boolean rewarded;
    public boolean companion;

    public ActiveMob(MobDef def, Mob entity, int level, MobRank rank, List<MobAffixDef> affixes, SpawnOptions options,
                     String group, String zone, Location home, double leash, long spawnTick) {
        this.def = def;
        this.entity = entity;
        this.uuid = entity.getUniqueId();
        this.level = level;
        this.rank = rank;
        this.affixes = List.copyOf(affixes);
        this.options = options;
        this.group = group;
        this.zone = zone;
        this.home = home.clone();
        this.spawnHome = home.clone();
        this.leash = leash;
        this.spawnTick = spawnTick;
        this.baseStats = MobStats.build(level, rank, def.hpMult(), def.damageMult(), def.defenseMult(),
                options.hpScale(), options.damageScale());
        this.stats = baseStats;
        this.health = maxHealth();
        this.affixTimers = new long[this.affixes.size()];
        this.worldId = entity.getWorld().getUID();
    }

    // ---------------------------------------------------------------- Combatant

    @Override
    public LivingEntity entity() {
        return entity;
    }

    @Override
    public UUID uuid() {
        return uuid;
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
        return health;
    }

    @Override
    public double maxHealth() {
        return Math.max(1, stats.get(Stat.MAX_HEALTH));
    }

    @Override
    public void setHealth(double value) {
        double next = Math.clamp(Double.isFinite(value) ? value : 0, 0, maxHealth());
        if (next == health) return;
        double before = health;
        health = next;
        if (next < before) {
            double prevFrac = before / maxHealth();
            if (trailUntil == 0 || prevFrac > trailFraction) trailFraction = Math.max(trailFraction, prevFrac);
            trailUntil = org.bukkit.Bukkit.getCurrentTick() + 12L;
        }
        plateDirty = true;
        mirror();
    }

    private void mirror() {
        if (health <= 0 || !entity.isValid() || entity.isDead()) return;
        AttributeInstance a = entity.getAttribute(Attribute.MAX_HEALTH);
        double vMax = a == null ? VANILLA_MAX : a.getValue();
        double target = Math.clamp(health / maxHealth() * vMax, Math.min(0.5, vMax), vMax);
        if (Math.abs(entity.getHealth() - target) > 0.01) entity.setHealth(target);
    }

    @Override
    public boolean isPlayer() {
        return false;
    }

    @Override
    public MobRank rank() {
        return rank;
    }

    @Override
    public Element weakness() {
        return def.weakness();
    }

    @Override
    public double elementTaken(Element e) {
        return def.resist().getOrDefault(e, 1.0);
    }

    @Override
    public Component displayName() {
        return Text.mm("<c:" + nameColor() + ">" + Text.escape(def.name()) + "</c:" + nameColor() + ">");
    }

    @Override
    public String typeId() {
        return def.id();
    }

    @Override
    public boolean isAlive() {
        return health > 0 && !removed && entity.isValid() && !entity.isDead();
    }

    // ---------------------------------------------------------------- helpers

    /** Palette color of the name: the definition's color, else by rank. */
    public String nameColor() {
        if (def.color() != null) return def.color();
        return rankColor(rank);
    }

    public static String rankColor(MobRank rank) {
        return switch (rank) {
            case NORMAL -> "text";
            case ELITE -> "rare";
            case CHAMPION -> "epic";
            case BOSS -> "legendary";
            case WORLD_BOSS -> "mythic";
        };
    }

    public double hpFraction() {
        return Math.clamp(health / maxHealth(), 0, 1);
    }

    /** Sum of dealt-damage bonuses (multiplier = 1 + sum). */
    public double dealtMultiplier() {
        double sum = 0;
        for (double v : dealtBonus.values()) sum += v;
        return Math.max(0, 1 + sum);
    }

    public boolean isInvulnerable(long now) {
        // A normal mob walking home stays hittable (a hit turns it back to fight); only a resetting boss,
        // a phase transition or a shield phase ignores damage. Leashless event mobs (caravan ambushes)
        // never get evade invulnerability, even with a boss def.
        // A return forced by the unreachable check (target on a pillar) is invulnerable too, so it cannot be
        // farmed from a spot the mob cannot reach.
        return (evading && (evadeUnreachable || LeashRules.evadeInvulnerable(boss != null, leash <= 0)))
                || now < invulnerableUntil || !shieldAdds.isEmpty();
    }

    /** Rescales the health pool (world boss participants), keeping the current fraction. */
    public void healthScale(double scale) {
        if (scale <= 0 || Math.abs(scale - hpScale) < 1e-6) return;
        double frac = hpFraction();
        hpScale = scale;
        StatSheet s = baseStats.copy();
        s.set(Stat.MAX_HEALTH, baseStats.get(Stat.MAX_HEALTH) * scale);
        stats = s;
        health = Math.max(1, frac * maxHealth());
        plateDirty = true;
    }

    public double healthScale() {
        return hpScale;
    }

    /** Full heal without effects or indicators (leash reset, spawn). */
    public void restoreFull() {
        health = maxHealth();
        trailUntil = 0;
        trailFraction = 0;
        plateDirty = true;
        mirror();
    }

    public int summonCount(String abilityId) {
        Set<UUID> s = summons.get(abilityId);
        return s == null ? 0 : s.size();
    }

    public int totalSummons() {
        int n = 0;
        for (Set<UUID> s : summons.values()) n += s.size();
        return n;
    }

    public List<String> affixIds() {
        List<String> out = new ArrayList<>(affixes.size());
        for (MobAffixDef a : affixes) out.add(a.id());
        return out;
    }

    public MobView view(boolean engaged) {
        return new MobView(entity, def.id(), def.name(), level, rank, affixIds(), health, maxHealth(), group, zone,
                options.tag(), options.minion(), boss == null ? -1 : boss.phase(), engaged);
    }
}
