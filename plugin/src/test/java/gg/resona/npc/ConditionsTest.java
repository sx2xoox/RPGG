package gg.resona.npc;

import gg.resona.core.economy.Currency;
import gg.resona.npc.hook.QuestState;
import gg.resona.npc.logic.Conditions;
import gg.resona.npc.model.Condition;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConditionsTest {

    private final TestFacts f = new TestFacts();

    private boolean test(Condition c) {
        return Conditions.test(c, f);
    }

    @Test
    void emptyAllIsTrue() {
        assertTrue(test(Condition.TRUE));
        assertTrue(Condition.isTrue(Condition.TRUE));
    }

    @Test
    void levelRangeIsInclusive() {
        Condition c = new Condition.Level(10, 20);
        f.level = 9;
        assertFalse(test(c));
        f.level = 10;
        assertTrue(test(c));
        f.level = 20;
        assertTrue(test(c));
        f.level = 21;
        assertFalse(test(c));
    }

    @Test
    void classAndSpec() {
        assertFalse(test(new Condition.ClassIs(Set.of("vanguard"))), "no class chosen yet");
        f.classId = "vanguard";
        assertTrue(test(new Condition.ClassIs(Set.of("vanguard", "seeker"))));
        assertFalse(test(new Condition.ClassIs(Set.of("dancer"))));
        assertTrue(test(new Condition.SpecIs(Set.of("none"))), "spec none matches before the specialization");
        f.spec = "breaker";
        assertFalse(test(new Condition.SpecIs(Set.of("none"))));
        assertTrue(test(new Condition.SpecIs(Set.of("breaker"))));
    }

    @Test
    void flagsCompareMinMaxAndUnsetIsZero() {
        Condition set = new Condition.Flag("door", 1, Integer.MAX_VALUE);
        Condition unset = new Condition.Flag("door", 0, 0);
        assertFalse(test(set));
        assertTrue(test(unset));
        f.flags.put("door", 3);
        assertTrue(test(set));
        assertFalse(test(unset));
        assertTrue(test(new Condition.Flag("door", 3, 3)));
        assertFalse(test(new Condition.Flag("door", 4, 9)));
    }

    @Test
    void itemsCurrencyDiscoveredMet() {
        f.items.put("wind_feather", 4);
        assertTrue(test(new Condition.Item("wind_feather", 4)));
        assertFalse(test(new Condition.Item("wind_feather", 5)));
        f.wallet.put(Currency.GOLD, 100L);
        assertTrue(test(new Condition.Currency(Currency.GOLD, 100)));
        assertFalse(test(new Condition.Currency(Currency.SHARD, 1)));
        assertFalse(test(new Condition.Discovered("rustwood")));
        f.discovered.add("rustwood");
        assertTrue(test(new Condition.Discovered("rustwood")));
        f.met.add("mira");
        assertTrue(test(new Condition.Met("mira")));
        assertTrue(test(new Condition.Not(new Condition.Met("garon"))));
    }

    @Test
    void questWithoutHookNeverHolds() {
        Condition c = new Condition.Quest("q1", Set.of(QuestState.AVAILABLE, QuestState.LOCKED));
        assertFalse(test(c));
        f.questHook = true;
        assertTrue(test(c), "unknown quest reads as locked");
        f.quests.put("q1", QuestState.ACTIVE);
        assertFalse(test(c));
    }

    @Test
    void customWithoutProviderIsFalse() {
        Condition c = new Condition.Custom("reputation", Map.of("faction", "consortium"));
        assertFalse(test(c));
        f.custom.put("reputation", true);
        assertTrue(test(c));
    }

    @Test
    void anyAllNot() {
        f.level = 5;
        Condition low = new Condition.Level(1, 9);
        Condition high = new Condition.Level(30, 100);
        assertTrue(test(new Condition.Any(List.of(high, low))));
        assertFalse(test(new Condition.All(List.of(high, low))));
        assertTrue(test(new Condition.Not(high)));
    }

    @Test
    void unmetListsFailingLeavesOfAll() {
        f.level = 5;
        Condition lvl = new Condition.Level(30, Integer.MAX_VALUE);
        Condition cls = new Condition.ClassIs(Set.of("cantor"));
        Condition ok = new Condition.Level(1, 10);
        assertEquals(List.of(lvl, cls), Conditions.unmet(new Condition.All(List.of(lvl, ok, cls)), f));
        Condition any = new Condition.Any(List.of(lvl, cls));
        assertEquals(List.of(any), Conditions.unmet(any, f), "an any is reported as a whole");
        assertEquals(List.of(), Conditions.unmet(ok, f));
    }
}
