package gg.resona.quest.logic;

import gg.resona.quest.model.Rewards;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntToLongFunction;

/**
 * The order a turn-in is applied in. Items the quest takes come first (a turn-in that cannot take them pays
 * nothing); the completion is recorded before anything is paid so a handler reacting to a payout (a level-up
 * opening a screen, a quest that auto-accepts) never sees the quest still active; currencies and items before
 * experience, because a level-up can change what the player can carry or wear; flags last so conditions that read
 * them see the finished state; the activity event closes the turn-in.
 */
public final class RewardPlan {

    public enum Step {
        CONSUME, COMMIT, GOLD, TOKENS, ITEMS, CHOICE, XP, REPUTATION, TITLES, FLAGS, EVENT
    }

    /** Amounts of the scalable rewards for one turn-in. */
    public record Payout(long xp, long gold, long tokens) {
    }

    private RewardPlan() {
    }

    /**
     * Steps for a turn-in.
     *
     * @param consumes the quest takes items back
     */
    public static List<Step> steps(Rewards r, boolean consumes) {
        List<Step> out = new ArrayList<>();
        if (consumes) out.add(Step.CONSUME);
        out.add(Step.COMMIT);
        if (r.gold() > 0 || r.goldPerLevel() > 0) out.add(Step.GOLD);
        if (r.tokens() > 0) out.add(Step.TOKENS);
        if (!r.items().isEmpty()) out.add(Step.ITEMS);
        if (!r.choice().isEmpty()) out.add(Step.CHOICE);
        if (r.xp() > 0 || r.xpShare() > 0) out.add(Step.XP);
        if (!r.reputation().isEmpty()) out.add(Step.REPUTATION);
        if (!r.titles().isEmpty()) out.add(Step.TITLES);
        if (!r.flags().isEmpty()) out.add(Step.FLAGS);
        out.add(Step.EVENT);
        return out;
    }

    /**
     * Scalable amounts at a level: flat XP plus {@code xpShare} of the XP the level needs, gold plus gold per
     * level, tokens.
     */
    public static Payout payout(Rewards r, int level, IntToLongFunction xpToNext) {
        int lv = Math.max(1, level);
        long xp = r.xp() + (r.xpShare() > 0 ? Math.round(r.xpShare() * xpToNext.applyAsLong(lv)) : 0);
        return new Payout(Math.max(0, xp), r.gold(lv), Math.max(0, r.tokens()));
    }
}
