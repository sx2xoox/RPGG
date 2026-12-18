package gg.resona.dungeon.logic;

import gg.resona.core.balance.Balance.MobRank;
import gg.resona.dungeon.layout.RoomType;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/**
 * Enemy waves of a room. Pure: the run plans every room up front from its seed, so the rift meter target is known
 * before the first fight.
 * <ul>
 *   <li>Arena: {@code waves} waves (one more from {@code extraWaveTier}); each wave {@code base + perMember·(n−1)}
 *       normals, the last wave adds an elite.</li>
 *   <li>Hall: one ambush wave of the same size, plus an elite.</li>
 *   <li>Elite room: two elites and a few normals; from {@code championTier} the leader is a champion.</li>
 *   <li>Guardian room: a single add wave per guardian phase is spawned by the run, not planned here.</li>
 * </ul>
 */
public final class WavePlanner {

    public record SpawnEntry(String mobId, MobRank rank) {
    }

    public record Wave(List<SpawnEntry> mobs) {
        public Wave {
            mobs = List.copyOf(mobs);
        }

        public int points() {
            int p = 0;
            for (SpawnEntry e : mobs) p += WavePlanner.points(e.rank());
            return p;
        }
    }

    /**
     * @param base          normals per wave for a solo player
     * @param perMember     extra normals per additional member
     * @param waves         arena waves
     * @param extraWaveTier tier from which arenas get one more wave
     * @param championTier  tier from which the elite room leader is a champion
     * @param maxPerWave    hard cap per wave (server load)
     */
    public record Tuning(int base, double perMember, int waves, int extraWaveTier, int championTier, int maxPerWave) {
        public static Tuning defaults() {
            return new Tuning(4, 1.5, 2, 8, 4, 14);
        }
    }

    private WavePlanner() {
    }

    public static int points(MobRank rank) {
        return switch (rank) {
            case NORMAL -> 1;
            case ELITE -> 5;
            case CHAMPION -> 12;
            case BOSS, WORLD_BOSS -> 0;
        };
    }

    public static List<Wave> plan(RoomType type, int partySize, int tier, List<String> normals, List<String> elites,
                                  SplittableRandom rng, Tuning t) {
        List<Wave> out = new ArrayList<>();
        if (!type.combat || type == RoomType.BOSS || normals.isEmpty()) return out;
        int n = Math.clamp(partySize, 1, 5);
        int size = Math.min(t.maxPerWave(), (int) Math.round(t.base() + t.perMember() * (n - 1)));
        switch (type) {
            case COMBAT -> {
                int waves = t.waves() + (tier >= t.extraWaveTier() ? 1 : 0);
                for (int w = 0; w < waves; w++) {
                    List<SpawnEntry> mobs = normals(normals, size, rng);
                    if (w == waves - 1 && !elites.isEmpty()) mobs.add(new SpawnEntry(pick(elites, rng), MobRank.ELITE));
                    out.add(new Wave(mobs));
                }
            }
            case CORRIDOR -> {
                List<SpawnEntry> mobs = normals(normals, Math.max(2, size - 1), rng);
                if (!elites.isEmpty()) mobs.add(new SpawnEntry(pick(elites, rng), MobRank.ELITE));
                out.add(new Wave(mobs));
            }
            case ELITE -> {
                List<SpawnEntry> mobs = new ArrayList<>();
                MobRank lead = tier >= t.championTier() ? MobRank.CHAMPION : MobRank.ELITE;
                List<String> pool = elites.isEmpty() ? normals : elites;
                mobs.add(new SpawnEntry(pick(pool, rng), lead));
                mobs.add(new SpawnEntry(pick(pool, rng), MobRank.ELITE));
                mobs.addAll(normals(normals, Math.max(2, size / 2), rng));
                out.add(new Wave(mobs));
            }
            default -> {
            }
        }
        return out;
    }

    private static List<SpawnEntry> normals(List<String> pool, int count, SplittableRandom rng) {
        List<SpawnEntry> out = new ArrayList<>();
        // a wave mixes two or three kinds so it reads as a group, not a random spray
        List<String> kinds = new ArrayList<>();
        int distinct = Math.min(pool.size(), 2 + rng.nextInt(2));
        List<String> bag = new ArrayList<>(pool);
        for (int i = 0; i < distinct; i++) kinds.add(bag.remove(rng.nextInt(bag.size())));
        for (int i = 0; i < count; i++) out.add(new SpawnEntry(kinds.get(i % kinds.size()), MobRank.NORMAL));
        return out;
    }

    private static String pick(List<String> pool, SplittableRandom rng) {
        return pool.get(rng.nextInt(pool.size()));
    }
}
