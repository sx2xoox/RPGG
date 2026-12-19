package gg.resona.adventure.content;

import gg.resona.adventure.model.EventParams;
import gg.resona.adventure.model.EventTwist;
import gg.resona.adventure.model.EventType;
import gg.resona.adventure.model.RewardSpec;
import gg.resona.adventure.model.WorldEventDef;
import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentIssues;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Twist blocks of world events and puzzle riddles parse and validate (diversity_world.md §2.5, §4.4). */
class TwistAndRiddleParserTest {

    private static YamlConfiguration yaml(String s) throws Exception {
        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString(s);
        return y;
    }

    @Test
    void parsesTwistWithDefaultsAndClamps() throws Exception {
        ContentIssues issues = new ContentIssues();
        EventTwist t = WorldEventParser.twist(yaml("twist: {type: hazard, kind: gear, count: 40}"), new ContentContext(issues));
        assertNotNull(t);
        assertEquals(EventTwist.Type.HAZARD, t.type());
        assertEquals(30, t.every());
        assertEquals(0.12, t.power(), 1e-9, "hazards default to a light hit");
        assertTrue(t.count() <= 12);
        assertNull(WorldEventParser.twist(yaml("other: 1"), new ContentContext(issues)));
    }

    @Test
    void rejectsUnknownTypeAndKind() throws Exception {
        ContentIssues issues = new ContentIssues();
        assertNull(WorldEventParser.twist(yaml("twist: {type: storm, kind: blossom}"), new ContentContext(issues)));
        assertNull(WorldEventParser.twist(yaml("twist: {kind: sand}"), new ContentContext(issues)));
        assertEquals(2, issues.errorCount());
    }

    private static WorldEventDef ev(EventType type, int duration, EventTwist t) {
        return new WorldEventDef("e", type, List.of("z"), 1, duration, 600, 1, RewardSpec.NONE,
                new EventParams.ShardFall(4, 3, 2, 3, List.of("m")), t);
    }

    @Test
    void validatorRules() {
        ContentIssues issues = new ContentIssues();
        AdventureValidator.twist("a", ev(EventType.SHARD_FALL, 300, new EventTwist(EventTwist.Type.BREAKDOWN, "axle", 30, 8, 1, 0.3, 6)), issues);
        assertEquals(1, issues.errorCount(), "breakdown belongs to caravans");
        issues.clear();
        AdventureValidator.twist("b", ev(EventType.SHARD_FALL, 300, new EventTwist(EventTwist.Type.STORM, "sand", 20, 20, 1, 0.3, 6)), issues);
        assertEquals(1, issues.errorCount(), "a storm must calm down before the next one");
        issues.clear();
        AdventureValidator.twist("c", ev(EventType.SHARD_FALL, 100, new EventTwist(EventTwist.Type.STORM, "sand", 80, 10, 1, 0.3, 6)), issues);
        assertEquals(0, issues.errorCount());
        assertEquals(1, issues.all().size(), "warns when it comes round less than twice");
        issues.clear();
        AdventureValidator.twist("d", ev(EventType.WANDERING_MERCHANT, 300, new EventTwist(EventTwist.Type.BOON, "blossom", 30, 8, 1, 0.3, 6)), issues);
        assertEquals(1, issues.errorCount());
        issues.clear();
        AdventureValidator.twist("e", ev(EventType.SHARD_FALL, 300, null), issues);
        assertEquals(0, issues.all().size());
    }

    @Test
    void parsesRiddles() throws Exception {
        ContentIssues issues = new ContentIssues();
        var y = yaml("riddles:\n  - [\"a\", \"b\"]\n  - [\"c\"]\n");
        List<List<String>> r = PuzzleParser.riddles(y, new ContentContext(issues));
        assertEquals(List.of(List.of("a", "b"), List.of("c")), r);
        assertEquals(0, issues.errorCount());
        assertEquals(List.of(), PuzzleParser.riddles(yaml("x: 1"), new ContentContext(issues)));
        assertEquals(List.of(), PuzzleParser.riddles(yaml("riddles: [\"loose\"]"), new ContentContext(issues)));
        assertEquals(1, issues.errorCount(), "a riddle must be a list of lines");
    }
}
