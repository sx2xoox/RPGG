package gg.resona.quest.model;

/**
 * Board data of a bounty: the levels it is offered at, its roll weight and its group (two offers of one roll never
 * share a group).
 */
public record BountyInfo(int levelMin, int levelMax, int weight, String group) {

    public boolean offers(int level) {
        return level >= levelMin && (levelMax <= 0 || level <= levelMax);
    }
}
