package gg.resona.mob;

import gg.resona.core.balance.Balance.MobRank;
import org.bukkit.Location;

import java.util.List;
import java.util.UUID;

/**
 * Options for {@link MobService#spawn}. Use {@link #builder()}; every field is optional.
 *
 * @param rank        rank override (null = definition rank). Normal mobs promoted to elite/champion roll affixes.
 * @param affixes     fixed affix ids (null = definition affixes or a roll)
 * @param hpScale     health multiplier (rift tiers, events)
 * @param damageScale damage multiplier
 * @param noLoot      no loot, gold or item drops (XP and activity still count)
 * @param noRewards   no XP, loot or gold at all (activity still fires)
 * @param group       spawn group id owning the mob (slot accounting), or null
 * @param zone        zone id for activity context; null = looked up from the location
 * @param home        leash anchor (null = spawn location)
 * @param leash       leash range override (0 = definition)
 * @param summoner    mob that summoned this one (despawns with it), or null
 * @param minion      reduced XP, no loot (summons, splits, adds)
 * @param scaleMult   extra size multiplier
 * @param tag         free-form owner tag (e.g. a rift instance id) visible through {@link MobView#tag()}
 * @param noLeash     never return home / reset for distance (moving events such as caravan ambushes, whose
 *                    anchor travels; the owning system despawns them). Overrides {@code home}/{@code leash}.
 */
public record SpawnOptions(MobRank rank, List<String> affixes, double hpScale, double damageScale, boolean noLoot,
                           boolean noRewards, String group, String zone, Location home, double leash, UUID summoner,
                           boolean minion, double scaleMult, String tag, boolean noLeash) {

    public static final SpawnOptions DEFAULT = builder().build();

    public SpawnOptions {
        affixes = affixes == null ? null : List.copyOf(affixes);
        home = home == null ? null : home.clone();
    }

    public static Builder builder() {
        return new Builder();
    }

    public Builder toBuilder() {
        Builder b = new Builder();
        b.rank = rank;
        b.affixes = affixes;
        b.hpScale = hpScale;
        b.damageScale = damageScale;
        b.noLoot = noLoot;
        b.noRewards = noRewards;
        b.group = group;
        b.zone = zone;
        b.home = home;
        b.leash = leash;
        b.summoner = summoner;
        b.minion = minion;
        b.scaleMult = scaleMult;
        b.tag = tag;
        b.noLeash = noLeash;
        return b;
    }

    public static final class Builder {
        private MobRank rank;
        private List<String> affixes;
        private double hpScale = 1;
        private double damageScale = 1;
        private boolean noLoot;
        private boolean noRewards;
        private String group;
        private String zone;
        private Location home;
        private double leash;
        private UUID summoner;
        private boolean minion;
        private double scaleMult = 1;
        private String tag;
        private boolean noLeash;

        public Builder rank(MobRank v) {
            rank = v;
            return this;
        }

        public Builder affixes(List<String> v) {
            affixes = v;
            return this;
        }

        public Builder hpScale(double v) {
            hpScale = Math.max(0.01, v);
            return this;
        }

        public Builder damageScale(double v) {
            damageScale = Math.max(0, v);
            return this;
        }

        public Builder noLoot(boolean v) {
            noLoot = v;
            return this;
        }

        public Builder noRewards(boolean v) {
            noRewards = v;
            return this;
        }

        public Builder group(String v) {
            group = v;
            return this;
        }

        public Builder zone(String v) {
            zone = v;
            return this;
        }

        public Builder home(Location v) {
            home = v;
            return this;
        }

        public Builder leash(double v) {
            leash = Math.max(0, v);
            return this;
        }

        public Builder summoner(UUID v) {
            summoner = v;
            return this;
        }

        public Builder minion(boolean v) {
            minion = v;
            return this;
        }

        public Builder scaleMult(double v) {
            scaleMult = Math.clamp(v, 0.1, 10);
            return this;
        }

        public Builder tag(String v) {
            tag = v;
            return this;
        }

        public Builder noLeash(boolean v) {
            noLeash = v;
            return this;
        }

        public SpawnOptions build() {
            return new SpawnOptions(rank, affixes, hpScale, damageScale, noLoot, noRewards, group, zone, home, leash,
                    summoner, minion, scaleMult, tag, noLeash);
        }
    }
}
