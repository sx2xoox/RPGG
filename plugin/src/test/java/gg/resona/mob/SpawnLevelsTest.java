package gg.resona.mob;

import gg.resona.mob.logic.SpawnLevels;
import gg.resona.mob.model.LevelRange;
import gg.resona.mob.model.MobDef;
import gg.resona.mob.model.SpawnGroupDef;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import java.util.SplittableRandom;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Natural spawns follow the zone's level gradient. */
class SpawnLevelsTest {

    @Test
    void withoutAGradientEverythingFitsAndRollsItsOwnRange() {
        LevelRange r = new LevelRange(6, 12);
        assertTrue(SpawnLevels.fits(r, 0));
        SplittableRandom rng = new SplittableRandom(1);
        for (int i = 0; i < 200; i++) assertTrue(r.contains(SpawnLevels.level(r, 0, rng)));
    }

    @Test
    void levelsStayNearTheLocalLevelInsideTheMonstersRange() {
        SplittableRandom rng = new SplittableRandom(7);
        LevelRange bandit = new LevelRange(3, 9);
        Set<Integer> seen = new TreeSet<>();
        for (int i = 0; i < 500; i++) seen.add(SpawnLevels.level(bandit, 3, rng));
        assertEquals(Set.of(3, 4), seen, "next to the harbour (local 3): never below the bandit minimum, never above 4");
        seen.clear();
        for (int i = 0; i < 500; i++) seen.add(SpawnLevels.level(bandit, 7, rng));
        assertEquals(Set.of(6, 7, 8), seen);
        for (int i = 0; i < 100; i++) assertEquals(9, SpawnLevels.level(bandit, 12, rng), "clamped to the monster's maximum");
    }

    @Test
    void monstersFarAboveOrBelowTheLocalLevelStayAway() {
        assertFalse(SpawnLevels.fits(new LevelRange(6, 12), 3), "boar (6-12) not next to the harbour");
        // AHEAD is 1: a hawk (5-11) at local 3 would clamp up to level 5 in front of a level-2 character.
        assertFalse(SpawnLevels.fits(new LevelRange(5, 11), 3), "hawk (5-11) waits until local 4");
        assertTrue(SpawnLevels.fits(new LevelRange(5, 11), 4), "hawk (5-11) may appear one level ahead");
        assertFalse(SpawnLevels.fits(new LevelRange(1, 5), 10), "rats thin out deep in the field");
        assertTrue(SpawnLevels.fits(new LevelRange(1, 5), 9));
    }

    @Test
    void fieldsNextToTheHarbourHoldOnlyLowLevelMonsters() {
        BundledMobContent c = BundledMobContent.get();
        // (0, 125): whispering_fields ring 80 → 400, levels 1 → 12 → round(1 + 11 × 45/320) = 3
        int local = 3;
        Set<String> wilds = fitting(c, c.groups.get("fields_wilds"), local);
        // No breeze_hawk: its minimum (5) is two above the local level and would clamp to a level-5 spawn.
        assertEquals(Set.of("echo_rat", "field_bandit", "field_bandit_archer"), wilds);
        assertTrue(fitting(c, c.groups.get("fields_elites"), local).isEmpty(), "no elite next to the harbour");
        assertEquals(Set.of("bandit_captain", "old_ram"), fitting(c, c.groups.get("fields_elites"), 11));
    }

    @Test
    void everyWildsGroupHasAMonsterAtEveryLevelOfItsZone() throws Exception {
        BundledMobContent c = BundledMobContent.get();
        YamlConfiguration regions = new YamlConfiguration();
        regions.loadFromString(Files.readString(Path.of("src/main/resources/content/zones/regions.yml"), StandardCharsets.UTF_8));
        int checked = 0;
        for (String key : regions.getKeys(false)) {
            ConfigurationSection z = regions.getConfigurationSection(key);
            List<Integer> level = z.getIntegerList("level");
            List<String> aliases = z.getStringList("aliases");
            if (level.size() != 2) continue;
            String mobZone = aliases.isEmpty() ? key : aliases.getFirst();
            SpawnGroupDef g = c.groups.get(mobZone + "_wilds");
            if (g == null) continue;
            checked++;
            for (int local = level.get(0); local <= level.get(1); local++) {
                assertFalse(fitting(c, g, local).isEmpty(), g.id() + " has no monster for local level " + local);
            }
        }
        assertTrue(checked >= 7, "all seven field zones checked, got " + checked);
    }

    private static Set<String> fitting(BundledMobContent c, SpawnGroupDef g, int local) {
        Set<String> out = new TreeSet<>();
        for (String id : g.mobs().keySet()) {
            MobDef d = c.mobs.get(id);
            if (d != null && SpawnLevels.fits(d.level(), local)) out.add(id);
        }
        return out;
    }
}
