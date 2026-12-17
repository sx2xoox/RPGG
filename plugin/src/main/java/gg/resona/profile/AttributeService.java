package gg.resona.profile;

import gg.resona.core.balance.Balance;
import gg.resona.stat.Stat;
import gg.resona.stat.StatAccumulator;
import gg.resona.stat.StatProvider;
import gg.resona.stat.StatService;

/** Base stats from level plus player-allocated attribute points. */
public final class AttributeService implements StatProvider {

    private final StatService stats;

    public AttributeService(StatService stats) {
        this.stats = stats;
    }

    @Override
    public void contribute(PlayerSession s, StatAccumulator acc) {
        AttributePoints ap = s.character().peek(ProfileService.ATTRIBUTES);
        int lvl = s.level();
        // Every character gains 1 of each primary stat per level as baseline growth.
        acc.add(Stat.STRENGTH, 5 + lvl + ap.strength);
        acc.add(Stat.DEXTERITY, 5 + lvl + ap.dexterity);
        acc.add(Stat.INTELLIGENCE, 5 + lvl + ap.intelligence);
        acc.add(Stat.VITALITY, 5 + lvl + ap.vitality);
        acc.add(Stat.SPIRIT, 5 + lvl + ap.spirit);
    }

    /** Spends {@code amount} unspent points on a primary stat. Returns false if not possible. */
    public boolean allocate(PlayerSession s, Stat stat, int amount) {
        if (amount <= 0) return false;
        AttributePoints ap = s.character().get(ProfileService.ATTRIBUTES);
        if (ap.unspent < amount) return false;
        switch (stat) {
            case STRENGTH -> ap.strength += amount;
            case DEXTERITY -> ap.dexterity += amount;
            case INTELLIGENCE -> ap.intelligence += amount;
            case VITALITY -> ap.vitality += amount;
            case SPIRIT -> ap.spirit += amount;
            default -> {
                return false;
            }
        }
        ap.unspent -= amount;
        stats.markDirty(s);
        return true;
    }

    /** Refunds all allocated points. Gold cost is charged by the caller. */
    public void reset(PlayerSession s) {
        AttributePoints ap = s.character().get(ProfileService.ATTRIBUTES);
        ap.unspent = (s.level() - 1) * Balance.STAT_POINTS_PER_LEVEL;
        ap.strength = ap.dexterity = ap.intelligence = ap.vitality = ap.spirit = 0;
        ap.resets++;
        stats.markDirty(s);
    }

    /** Gold cost of the next reset: first is free. */
    public static long resetCost(AttributePoints ap, int level) {
        return ap.resets == 0 ? 0 : 500L * level * Math.min(10, ap.resets);
    }
}
