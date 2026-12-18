package gg.resona.tutorial.logic;

import gg.resona.tutorial.data.Status;
import gg.resona.tutorial.data.TutorialData;
import gg.resona.tutorial.model.RewardKey;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/** Which rewards are due, and the claim ledger that makes granting them idempotent. */
public final class RewardSchedule {

    private RewardSchedule() {
    }

    /** Rewards due in the current state; {@code onSkip} = rewards a skipped tutorial grants. */
    public static Set<RewardKey> due(TutorialData d, Set<RewardKey> onSkip) {
        EnumSet<RewardKey> out = EnumSet.noneOf(RewardKey.class);
        switch (d.status()) {
            case NONE -> {
            }
            case ACTIVE -> {
                if (d.step == null) break;
                for (RewardKey k : RewardKey.values()) {
                    if (k.dueAt() != null && d.step.compareTo(k.dueAt()) >= 0) out.add(k);
                }
            }
            case COMPLETED -> out.addAll(EnumSet.allOf(RewardKey.class));
            case SKIPPED -> out.addAll(onSkip);
        }
        return out;
    }

    /** Due rewards not claimed yet, in declaration order. */
    public static List<RewardKey> pending(TutorialData d, Set<RewardKey> onSkip) {
        List<RewardKey> out = new ArrayList<>();
        for (RewardKey k : due(d, onSkip)) if (!d.rewards.contains(k.id())) out.add(k);
        return out;
    }

    /** Marks a reward claimed; false when it already was (the caller must not grant it again). */
    public static boolean claim(TutorialData d, RewardKey k) {
        return d.rewards.add(k.id());
    }

    /** Undoes a claim whose grant failed (a module missing), so a later load retries it. */
    public static void release(TutorialData d, RewardKey k) {
        d.rewards.remove(k.id());
    }

    public static boolean claimed(TutorialData d, RewardKey k) {
        return d.rewards.contains(k.id());
    }

    /**
     * Account-wide cap on characters that receive tutorial gold and items: true when {@code characterId} was paid
     * before or there is still room (and records it), false once {@code limit} other characters were paid.
     * {@code limit <= 0} means no cap.
     */
    public static boolean accountAllows(Set<Long> paid, long characterId, int limit) {
        if (limit <= 0 || paid.contains(characterId)) return true;
        if (paid.size() >= limit) return false;
        paid.add(characterId);
        return true;
    }
}
