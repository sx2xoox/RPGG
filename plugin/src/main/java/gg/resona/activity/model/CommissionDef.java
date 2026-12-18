package gg.resona.activity.model;

import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * A commission on the board ({@code content/commissions/*.yml}).
 *
 * @param kind       what counts: crafts, gathered nodes or landed fish
 * @param profession profession id the commission needs (its level picks who sees it)
 * @param keys       recipe ids (craft), node ids (gather) or fish item ids (fish); empty = anything of the profession
 * @param minQuality craft: lowest quality that counts (0 coarse … 4 masterwork)
 * @param minLength  fish: shortest catch that counts (cm)
 * @param levelMin   profession level range in which the board offers it
 * @param requester  who posted it (shown on the card)
 * @param text       what they wrote (shown on the card)
 */
public record CommissionDef(String id, String name, Kind kind, Cadence cadence, String profession, Set<String> keys,
                            int minQuality, double minLength, int count, int levelMin, int levelMax, int weight,
                            String faction, ActReward rewards, String requester, List<String> text) {

    public enum Kind {
        CRAFT, GATHER, FISH;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public enum Cadence {
        DAILY, WEEKLY;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public CommissionDef {
        keys = Set.copyOf(keys);
        text = List.copyOf(text);
    }

    public boolean offeredAt(int professionLevel) {
        return professionLevel >= levelMin && professionLevel <= levelMax;
    }
}
