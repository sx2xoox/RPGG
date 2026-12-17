package gg.resona.quest.runtime;

import gg.resona.core.economy.Currency;
import gg.resona.core.economy.WalletService;
import gg.resona.npc.hook.QuestState;
import gg.resona.profile.PlayerSession;
import gg.resona.quest.QuestConfig;
import gg.resona.quest.data.ActiveQuest;
import gg.resona.quest.data.BountyBoard;
import gg.resona.quest.data.QuestData;
import gg.resona.quest.logic.BountyRoller;
import gg.resona.quest.logic.Progression;
import gg.resona.quest.model.QuestDef;
import gg.resona.quest.model.QuestType;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Daily and weekly bounty boards (의뢰 게시판). Each character gets its own offers per reset period, rolled from the
 * pools whose level range covers the character's level. Unfinished bounties of a past period expire at the reset;
 * finished ones can still be handed in.
 */
public final class Boards {

    public enum RerollResult { OK, NO_CHARACTER, WEEKLY, USED, NOTHING, NOT_ENOUGH_GOLD }

    /** Where an offer stands for the character. */
    public enum Offer { OPEN, ACTIVE, READY, DONE }

    private final QuestEngine engine;

    Boards(QuestEngine engine) {
        this.engine = engine;
    }

    public long period(QuestType kind, long now) {
        QuestConfig c = engine.config();
        return kind == QuestType.WEEKLY_BOUNTY ? c.schedule().weeklyPeriod(now) : c.schedule().dailyPeriod(now);
    }

    /** Epoch millis of the kind's next reset. */
    public long nextReset(QuestType kind, long now) {
        QuestConfig c = engine.config();
        return kind == QuestType.WEEKLY_BOUNTY ? c.schedule().nextWeekly(now) : c.schedule().nextDaily(now);
    }

    public BountyBoard board(QuestData data, QuestType kind) {
        return kind == QuestType.WEEKLY_BOUNTY ? data.weekly : data.daily;
    }

    private int count(QuestType kind) {
        return kind == QuestType.WEEKLY_BOUNTY ? engine.config().weeklyCount() : engine.config().dailyCount();
    }

    /**
     * Rolls boards whose period ended and expires unfinished bounties of older periods. Returns true when the
     * character's data changed.
     */
    public boolean refresh(PlayerSession s, long now) {
        boolean changed = false;
        for (QuestType kind : QuestEngine.BOUNTY_KINDS) {
            long period = period(kind, now);
            QuestData data = engine.peek(s);
            for (ActiveQuest a : List.copyOf(data.active.values())) {
                QuestDef d = engine.def(a.quest).orElse(null);
                if (d == null || d.type() != kind || a.period >= period) continue;
                if (Progression.ready(d, a)) continue;
                engine.expireBounty(s, d);
                changed = true;
            }
            BountyBoard b = board(engine.peek(s), kind);
            if (b.period == period && !b.offers.isEmpty()) {
                // content reload may have removed offered bounties: drop the stale ones, keep the rest
                if (b.offers.removeIf(id -> engine.def(id).isEmpty())) {
                    engine.edit(s);
                    changed = true;
                }
                continue;
            }
            BountyBoard fresh = new BountyBoard();
            fresh.period = period;
            fresh.level = s.level();
            Set<String> running = new HashSet<>();
            for (ActiveQuest a : engine.peek(s).active.values()) running.add(a.quest);
            fresh.offers = roll(s, kind, period, s.level(), 0, List.of(), running);
            // a bounty still running from the old period (finished, waiting for the hand-in) stays where it is
            if (kind == QuestType.WEEKLY_BOUNTY) engine.edit(s).weekly = fresh;
            else engine.edit(s).daily = fresh;
            changed = true;
        }
        return changed;
    }

    private List<String> roll(PlayerSession s, QuestType kind, long period, int level, int rerolls, List<String> keep,
                              Set<String> exclude) {
        List<BountyRoller.Candidate> pool = pool(kind, level, count(kind) + exclude.size());
        long seed = BountyRoller.seed(s.character().id(), period, kind.ordinal(), rerolls);
        return BountyRoller.roll(pool, count(kind), seed, keep, exclude);
    }

    /**
     * Candidates for a level: bounties whose range covers it; when that leaves fewer than {@code want}, the nearest
     * ranges below the level fill up (a level-100 character still gets a full board).
     */
    List<BountyRoller.Candidate> pool(QuestType kind, int level, int want) {
        List<QuestDef> of = new ArrayList<>();
        for (QuestDef d : engine.bounties()) if (d.type() == kind && d.bounty() != null) of.add(d);
        List<BountyRoller.Candidate> out = new ArrayList<>();
        for (QuestDef d : of) if (d.bounty().offers(level)) out.add(candidate(d));
        if (out.size() >= want) return out;
        of.sort(Comparator.comparingInt((QuestDef d) -> distance(d, level)).thenComparing(QuestDef::id));
        for (QuestDef d : of) {
            if (out.size() >= want) break;
            if (d.bounty().offers(level) || d.bounty().levelMin() > level) continue;
            out.add(candidate(d));
        }
        return out;
    }

    private static BountyRoller.Candidate candidate(QuestDef d) {
        return new BountyRoller.Candidate(d.id(), d.bounty().weight(), d.bounty().group());
    }

    private static int distance(QuestDef d, int level) {
        if (d.bounty().offers(level)) return 0;
        return level < d.bounty().levelMin() ? d.bounty().levelMin() - level : level - d.bounty().levelMax();
    }

    public Offer offer(PlayerSession s, QuestDef d) {
        QuestData data = engine.peek(s);
        ActiveQuest a = data.active.get(d.id());
        if (a != null) return Progression.ready(d, a) ? Offer.READY : Offer.ACTIVE;
        BountyBoard b = board(data, d.type());
        return b.done.contains(d.id()) ? Offer.DONE : Offer.OPEN;
    }

    QuestState state(PlayerSession s, QuestDef d, long now) {
        QuestData data = engine.peek(s);
        ActiveQuest a = data.active.get(d.id());
        if (a != null) return Progression.ready(d, a) ? QuestState.READY : QuestState.ACTIVE;
        BountyBoard b = board(data, d.type());
        if (b.period != period(d.type(), now)) return QuestState.LOCKED;
        if (b.done.contains(d.id())) return QuestState.COMPLETED;
        return b.offers.contains(d.id()) ? QuestState.AVAILABLE : QuestState.LOCKED;
    }

    /** Current offers of a kind, rolled on demand. */
    public List<QuestDef> offers(PlayerSession s, QuestType kind) {
        engine.refreshBoards(s);
        List<QuestDef> out = new ArrayList<>();
        for (String id : board(engine.peek(s), kind).offers) engine.def(id).ifPresent(out::add);
        return out;
    }

    /** Bounties of a past period that are finished and still wait for the hand-in. */
    public List<QuestDef> carried(PlayerSession s) {
        List<QuestDef> out = new ArrayList<>();
        long now = System.currentTimeMillis();
        for (ActiveQuest a : engine.peek(s).active.values()) {
            QuestDef d = engine.def(a.quest).orElse(null);
            if (d == null || !d.type().bounty() || a.period >= period(d.type(), now)) continue;
            out.add(d);
        }
        return out;
    }

    public boolean canReroll(PlayerSession s) {
        BountyBoard b = engine.peek(s).daily;
        return b.rerolls < engine.config().rerollsPerDay();
    }

    /** Replaces the daily offers that were not taken, once per day (config), for gold. */
    public RerollResult reroll(PlayerSession s, QuestType kind) {
        if (s == null || !s.hasCharacter()) return RerollResult.NO_CHARACTER;
        if (kind != QuestType.DAILY_BOUNTY) return RerollResult.WEEKLY;
        engine.refreshBoards(s);
        BountyBoard b = engine.peek(s).daily;
        if (b.rerolls >= engine.config().rerollsPerDay()) return RerollResult.USED;
        List<String> keep = new ArrayList<>();
        Set<String> replace = new HashSet<>();
        for (String id : b.offers) {
            if (b.taken.contains(id) || b.done.contains(id) || engine.peek(s).active.containsKey(id)) keep.add(id);
            else replace.add(id);
        }
        if (replace.isEmpty()) return RerollResult.NOTHING;
        long cost = engine.config().rerollCost(s.level());
        WalletService w = engine.deps().wallet();
        if (cost > 0) {
            if (w == null || !w.withdraw(s, Currency.GOLD, cost, "quest:bounty_reroll")) return RerollResult.NOT_ENOUGH_GOLD;
        }
        BountyBoard edit = engine.edit(s).daily;
        edit.rerolls++;
        List<String> next = roll(s, kind, edit.period, s.level(), edit.rerolls, keep, replace);
        if (next.size() < edit.offers.size()) {
            // the pool is too small to replace everything: offers that could not be swapped stay
            for (String id : edit.offers) if (!next.contains(id) && next.size() < edit.offers.size()) next.add(id);
        }
        edit.offers = next;
        engine.changed(s);
        return RerollResult.OK;
    }

    /** Admin: forgets both boards so they roll again. */
    public void reset(PlayerSession s) {
        QuestData data = engine.edit(s);
        data.daily = new BountyBoard();
        data.weekly = new BountyBoard();
        engine.refreshBoards(s);
    }
}
