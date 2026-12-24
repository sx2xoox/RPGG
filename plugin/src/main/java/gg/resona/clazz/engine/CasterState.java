package gg.resona.clazz.engine;

import gg.resona.clazz.skill.SkillDef;
import gg.resona.profile.PlayerSession;
import org.bukkit.Location;
import org.bukkit.entity.LivingEntity;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;

/**
 * Runtime casting state of one character (session attachment, cleared on character switch).
 * Main thread only.
 */
public final class CasterState {

    public static final PlayerSession.Attachment<CasterState> KEY = new PlayerSession.Attachment<>("clazz.caster", CasterState.class);

    /** A cast in progress (cast time) or an active channel. */
    public static final class Cast {
        public final SkillDef skill;
        public final int rank;
        public final int slot;
        public final long startedTick;
        public final long endTick;
        public final boolean channel;
        public LivingEntity primary;
        public Location point;
        public Vector direction;
        public long nextPulseTick;

        Cast(SkillDef skill, int rank, int slot, long startedTick, long endTick, boolean channel) {
            this.skill = skill;
            this.rank = rank;
            this.slot = slot;
            this.startedTick = startedTick;
            this.endTick = endTick;
            this.channel = channel;
        }

        public double progress(long now) {
            long total = Math.max(1, endTick - startedTick);
            return Math.clamp((double) (now - startedTick) / total, 0, 1);
        }
    }

    /** Skill id → wall-clock time the skill is ready again (ms). */
    final Map<String, Long> readyAt = new HashMap<>();
    /** Skill id → full length of its current cooldown (ms), for sweep fractions. */
    final Map<String, Long> totalMs = new HashMap<>();

    boolean stance;
    /** Hotbar index the weapon occupied when the stance was entered (the weapon never moves); -1 outside. */
    int stanceSlot = -1;
    /** Hotbar index the selection is parked on for this stance, or -1 when it stays on the weapon. */
    int parkSlot = -1;
    long stanceSince;
    long lastStanceActivity;
    long gcdUntil;
    long gcdTotal;
    long boltReadyAt;
    long lastDropTick = -100;
    long lastQuickCastTick = -100;
    long lastFeedbackTick = -100;
    String lastFeedbackKey;
    long lastFeedbackAt;
    Cast cast;
    /** Dash or leap in progress; casting is blocked meanwhile. */
    Motion motion;
    /** Last skill that completed its cast, and the one before it (for {@code when: previous_skill}). */
    String lastSkill;
    String previousSkill;
    /** Last melee basic-attack effect draw (ms), throttled to the family's swing period. */
    /** Swing basic attack combo: swings landed in a row and the time of the last one (ms). */
    int comboCount;
    /** Next step of a drawn combo and when the last one was swung. */
    int strikeStep;
    long lastStrikeAt;
    /** A click just before the basic attack was ready is waiting to be swung. */
    boolean strikeQueued;
    int strikeSlot;
    long lastSwingAt;
    /** Basic attacks made, the last one that counted towards the finisher, and how many have landed since the last finisher. */
    long basicSeq;
    long basicCounted;
    int basicLanded;
    long lastBasicHitAt;
    /** Where a recalling blink left from, until {@code untilTick}. */
    record Recall(String skill, Location at, long untilTick) {
    }

    Recall recall;

    boolean recalls(String skill, long tick) {
        return recall != null && recall.skill().equals(skill) && tick <= recall.untilTick();
    }

    /** Damage being remembered by {@code rewind} actions. */
    static final class Tally {
        final java.util.UUID target;
        double sum;

        Tally(java.util.UUID target) {
            this.target = target;
        }
    }

    final java.util.List<Tally> tallies = new java.util.ArrayList<>();

    /** Active guard stance, or null. */
    GuardState guard;

    /** Records a completed cast: the former last skill becomes the previous one. */
    void recordSkill(String id) {
        previousSkill = lastSkill;
        lastSkill = id;
    }

    public String lastSkill() {
        return lastSkill;
    }

    public String previousSkill() {
        return previousSkill;
    }

    /** Guard stance started by a {@code guard} action. */
    static final class GuardState {
        final gg.resona.clazz.skill.SkillAction.Guard spec;
        final SkillContext ctx;
        final long untilTick;
        int counters;

        GuardState(gg.resona.clazz.skill.SkillAction.Guard spec, SkillContext ctx, long untilTick) {
            this.spec = spec;
            this.ctx = ctx;
            this.untilTick = untilTick;
        }
    }

    public boolean inStance() {
        return stance;
    }

    public void stance(boolean on) {
        stance = on;
        if (on) {
            stanceSince = System.currentTimeMillis();
            lastStanceActivity = stanceSince;
        } else {
            stanceSlot = -1;
            parkSlot = -1;
        }
    }

    /** Records the weapon's hotbar index for this stance (see {@link gg.resona.clazz.StanceKeys}). */
    public void stanceSlot(int slot) {
        stanceSlot = slot;
    }

    public int stanceSlot() {
        return stanceSlot;
    }

    /** Records the parked selection index for this stance (-1 = selection stays on the weapon). */
    public void parkSlot(int slot) {
        parkSlot = slot;
    }

    public int parkSlot() {
        return parkSlot;
    }

    public void markActivity() {
        lastStanceActivity = System.currentTimeMillis();
    }

    public long lastActivity() {
        return lastStanceActivity;
    }

    public void markDrop(long serverTick) {
        lastDropTick = serverTick;
    }

    public long lastDrop() {
        return lastDropTick;
    }

    public void markQuickCast(long serverTick) {
        lastQuickCastTick = serverTick;
    }

    public long lastQuickCast() {
        return lastQuickCastTick;
    }

    public Cast cast() {
        return cast;
    }

    public boolean moving() {
        return motion != null;
    }

    public long readyAt(String skill) {
        return readyAt.getOrDefault(skill, 0L);
    }

    public long cooldownTotal(String skill) {
        return totalMs.getOrDefault(skill, 0L);
    }

    void startCooldown(String skill, long now, long millis) {
        if (millis <= 0) {
            readyAt.remove(skill);
            totalMs.remove(skill);
            return;
        }
        readyAt.put(skill, now + millis);
        totalMs.put(skill, millis);
    }

    void clearCooldowns() {
        readyAt.clear();
        totalMs.clear();
        gcdUntil = 0;
        boltReadyAt = 0;
    }

    Cast beginCast(SkillDef skill, int rank, int slot, long now, long end, boolean channel) {
        cast = new Cast(skill, rank, slot, now, end, channel);
        return cast;
    }

    /** Movement skill in flight. */
    /** Enemies a {@code dart} struck, longest ago first. */
    final java.util.List<java.util.UUID> struck = new java.util.ArrayList<>();

    static final class Motion {
        final SkillDef skill;
        final int rank;
        final long startTick;
        final int ticks;
        final Vector start;
        final Vector end;
        final Vector dir;
        final boolean leap;
        final double arcHeight;
        final java.util.Set<java.util.UUID> passed = new java.util.HashSet<>();
        /** Dash {@code to_target}: the locked target (primary of the arrival actions), or null. */
        LivingEntity target;
        /** Dash {@code to_target} climbing to a target on a ledge: the steer also sets the vertical speed. */
        boolean climb;
        /** Climbing dash: step at which a block on the path stops the motion ({@code ticks} when clear). */
        int stopAt = Integer.MAX_VALUE;

        Motion(SkillDef skill, int rank, long startTick, int ticks, Vector start, Vector end, Vector dir, boolean leap,
               double arcHeight) {
            this.skill = skill;
            this.rank = rank;
            this.startTick = startTick;
            this.ticks = ticks;
            this.start = start;
            this.end = end;
            this.dir = dir;
            this.leap = leap;
            this.arcHeight = arcHeight;
        }
    }
}
