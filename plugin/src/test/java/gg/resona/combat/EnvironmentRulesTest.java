package gg.resona.combat;

import gg.resona.combat.engine.EnvironmentRules;
import gg.resona.core.balance.Balance.MobRank;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EnvironmentRulesTest {

    private final EnvironmentRules rules = new EnvironmentRules();

    @Test
    void fallScalesWithMaxHealth() {
        // 10 vanilla damage = half a vanilla bar, × 0.8 factor = 40% of max HP
        assertEquals(400, rules.convert(DamageCause.FALL, 10, 1000, true, MobRank.NORMAL).amount(), 1e-9);
        assertEquals(4000, rules.convert(DamageCause.FALL, 10, 10_000, true, MobRank.NORMAL).amount(), 1e-9);
    }

    @Test
    void percentIsCappedAtFullHealth() {
        assertEquals(1000, rules.convert(DamageCause.FALL, 500, 1000, true, MobRank.NORMAL).amount(), 1e-9);
    }

    @Test
    void voidKills() {
        var r = rules.convert(DamageCause.VOID, 4, 1234, true, MobRank.NORMAL);
        assertTrue(r.kill());
    }

    @Test
    void poisonIsNonLethal() {
        var r = rules.convert(DamageCause.POISON, 1, 1000, true, MobRank.NORMAL);
        assertTrue(r.nonLethal());
        assertEquals(30, r.amount(), 1e-9);
    }

    @Test
    void starvationAndThornsIgnored() {
        assertEquals(0, rules.convert(DamageCause.STARVATION, 5, 1000, true, MobRank.NORMAL).amount());
        assertEquals(0, rules.convert(DamageCause.THORNS, 5, 1000, true, MobRank.NORMAL).amount());
    }

    @Test
    void bossesIgnoreEnvironmentPlayersDoNot() {
        assertEquals(0, rules.convert(DamageCause.LAVA, 4, 1e6, false, MobRank.BOSS).amount());
        assertEquals(50_000, rules.convert(DamageCause.LAVA, 4, 1e6, false, MobRank.ELITE).amount(), 1e-6);
        assertEquals(100_000, rules.convert(DamageCause.LAVA, 4, 1e6, true, MobRank.BOSS).amount(), 1e-6);
    }

    @Test
    void zeroOrInvalidDamageIsNothing() {
        assertEquals(0, rules.convert(DamageCause.FIRE, 0, 1000, true, MobRank.NORMAL).amount());
        assertEquals(0, rules.convert(DamageCause.FIRE, Double.NaN, 1000, true, MobRank.NORMAL).amount());
    }

    @Test
    void configOverridesAndReportsBadEntries() {
        YamlConfiguration y = new YamlConfiguration();
        y.set("causes.fall.mode", "ignore");
        y.set("causes.lava.factor", 2.0);
        y.set("causes.not_a_cause.factor", 1.0);
        y.set("rank-factor.boss", 0.5);
        List<String> warnings = new ArrayList<>();
        rules.load(y, warnings::add);
        assertEquals(0, rules.convert(DamageCause.FALL, 10, 1000, true, MobRank.NORMAL).amount());
        assertEquals(400, rules.convert(DamageCause.LAVA, 4, 1000, true, MobRank.NORMAL).amount(), 1e-9);
        assertEquals(200, rules.convert(DamageCause.LAVA, 4, 1000, false, MobRank.BOSS).amount(), 1e-9);
        assertEquals(1, warnings.size());
        assertFalse(warnings.getFirst().isBlank());
    }
}
