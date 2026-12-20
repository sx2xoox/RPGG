package gg.resona.npc;

import gg.resona.npc.hook.QuestMarker;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * NPC head markers: state decides first (turn-in &gt; available &gt; repeatable &gt; in progress), and within one
 * state the main-story variant (gold diamond ring) wins over the plain side-quest marker.
 */
class QuestMarkerTest {

    @Test
    void mainVariantOfEachState() {
        assertEquals(QuestMarker.MAIN_AVAILABLE, QuestMarker.of(QuestMarker.AVAILABLE, true));
        assertEquals(QuestMarker.MAIN_TURN_IN, QuestMarker.of(QuestMarker.TURN_IN, true));
        assertEquals(QuestMarker.MAIN_IN_PROGRESS, QuestMarker.of(QuestMarker.IN_PROGRESS, true));
        assertEquals(QuestMarker.AVAILABLE, QuestMarker.of(QuestMarker.AVAILABLE, false));
        assertEquals(QuestMarker.REPEATABLE, QuestMarker.of(QuestMarker.REPEATABLE, true));
        assertTrue(QuestMarker.MAIN_AVAILABLE.main());
        assertTrue(QuestMarker.MAIN_AVAILABLE.glyph().startsWith("icon.ui.quest_main_"));
    }

    @Test
    void stateBeatsMainButMainBreaksTies() {
        assertEquals(QuestMarker.MAIN_AVAILABLE, QuestMarker.max(QuestMarker.AVAILABLE, QuestMarker.MAIN_AVAILABLE));
        assertEquals(QuestMarker.TURN_IN, QuestMarker.max(QuestMarker.MAIN_AVAILABLE, QuestMarker.TURN_IN));
        assertEquals(QuestMarker.MAIN_TURN_IN, QuestMarker.max(QuestMarker.TURN_IN, QuestMarker.MAIN_TURN_IN));
        assertEquals(QuestMarker.AVAILABLE, QuestMarker.max(QuestMarker.MAIN_IN_PROGRESS, QuestMarker.AVAILABLE));
        assertEquals(QuestMarker.NONE, QuestMarker.max(null, null));
    }
}
