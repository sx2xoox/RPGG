package gg.resona.npc;

import gg.resona.core.action.ActionRegistry;
import gg.resona.core.service.Services;
import gg.resona.npc.logic.CommandWhitelist;
import gg.resona.npc.logic.GroundFinder;
import gg.resona.npc.logic.LookMath;
import gg.resona.npc.logic.NpcGrid;
import gg.resona.npc.runtime.RegistryAction;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LogicTest {

    @Test
    void whitelistMatchesWholeWordsAndRefusesTags() {
        CommandWhitelist w = new CommandWhitelist(List.of("rpgzone unlock", "/say"));
        assertTrue(w.allows("rpgzone unlock <player> lumen_plaza"));
        assertTrue(w.allows("/RPGZONE unlock <player>"));
        assertTrue(w.allows("say hello"));
        assertFalse(w.allows("rpgzone unlockall"), "prefix is matched by words");
        assertFalse(w.allows("rpgzone rebuild hub"));
        assertFalse(w.allows("op <player>"));
        assertFalse(w.allows("say <red>hi"), "only the <player> placeholder is allowed");
        assertFalse(w.allows("say a\nop me"));
        assertEquals("rpgzone unlock Steve_1", CommandWhitelist.fill("/rpgzone unlock <player>", "Steve_1"));
        assertNull(CommandWhitelist.fill("say <player>", "bad name;op"));
    }

    @Test
    void lookMath() {
        assertEquals(0f, LookMath.yawTo(0, 0, 0, 5), 1e-3, "south is yaw 0");
        assertEquals(90f, LookMath.yawTo(0, 0, -5, 0), 1e-3, "west is yaw 90");
        assertEquals(-90f, LookMath.yawTo(0, 0, 5, 0), 1e-3);
        assertEquals(-170f, LookMath.wrap(190f), 1e-3);
        assertEquals(10f, LookMath.step(0f, 40f, 10f), 1e-3);
        assertEquals(-175f, LookMath.step(175f, -175f, 20f), 1e-3, "steps across the ±180 seam the short way");
        assertEquals(30f, LookMath.clampAround(80f, 0f, 30f), 1e-3);
    }

    @Test
    void gridFindsNearOnly() {
        NpcGrid<String> g = new NpcGrid<>();
        g.put("w", "a", 0, 64, 0);
        g.put("w", "b", 100, 64, 0);
        g.put("w", "c", 31, 64, 31);
        g.put("other", "d", 0, 64, 0);
        List<String> near = g.near("w", 0, 64, 0, 48).stream().map(NpcGrid.Entry::value).sorted().toList();
        assertEquals(List.of("a", "c"), near);
        assertEquals(4, g.size());
        g.clear();
        assertEquals(0, g.size());
    }

    @Test
    void groundFinderSkipsWaterAndPicksClosestColumn() {
        // water everywhere except a dry column two blocks east
        GroundFinder.Columns c = new GroundFinder.Columns() {
            public int surface(int x, int z) {
                return 62;
            }

            public boolean standable(int x, int y, int z) {
                return x == 2 && z == 0;
            }

            public boolean passable(int x, int y, int z) {
                return true;
            }
        };
        GroundFinder.Spot s = GroundFinder.find(c, 0, 0);
        assertNotNull(s);
        assertEquals(new GroundFinder.Spot(2, 63, 0), s);

        GroundFinder.Columns none = new GroundFinder.Columns() {
            public int surface(int x, int z) {
                return 62;
            }

            public boolean standable(int x, int y, int z) {
                return false;
            }

            public boolean passable(int x, int y, int z) {
                return true;
            }
        };
        assertNull(GroundFinder.find(none, 0, 0));
    }

    @Test
    void groundNearReferenceHeightIgnoresRoofs() {
        // Plaza floor at y=60 everywhere; a roof at y=229 over every column (surface reports the roof).
        GroundFinder.Columns c = new GroundFinder.Columns() {
            public int surface(int x, int z) {
                return 229;
            }

            public boolean standable(int x, int y, int z) {
                return y == 60 || y == 229;
            }

            public boolean passable(int x, int y, int z) {
                return y != 60 && y != 229;
            }
        };
        assertEquals(new GroundFinder.Spot(0, 230, 0), GroundFinder.find(c, 0, 0));
        assertEquals(new GroundFinder.Spot(0, 61, 0), GroundFinder.find(c, 0, 0, 61));
        // Nothing within the window around y=150: falls back to the topmost surface.
        assertEquals(new GroundFinder.Spot(0, 230, 0), GroundFinder.find(c, 0, 0, 150));
    }

    @Test
    void registryActionStrings() {
        assertEquals("shop:outfitter", RegistryAction.actionString("shop", Map.of("id", "outfitter")));
        assertEquals("bank:shared", RegistryAction.actionString("bank", Map.of("shared", "true")));
        assertEquals("bank", RegistryAction.actionString("bank", Map.of("shared", "false")));
        assertEquals("market", RegistryAction.actionString("market", Map.of()));
        assertEquals("x:y", RegistryAction.actionString("x", Map.of("arg", "y")));
        assertNull(RegistryAction.actionString("x", Map.of("a", "1", "b", "2")));
        assertNull(RegistryAction.actionString("x", Map.of("arg", "1", "b", "2")));
    }

    @Test
    void registryActionForwardsBack() {
        // A menu opened from NPC dialogue (open: bank) must get the dialogue's way back for its slot-45 button.
        ActionRegistry registry = ActionRegistry.of(new Services());
        Runnable[] seen = new Runnable[1];
        String[] arg = new String[1];
        registry.register("bank", (ActionRegistry.BackHandler) (player, a, back) -> {
            arg[0] = a;
            seen[0] = back;
            return true;
        }, a -> true, "test");
        Runnable back = () -> { };
        assertTrue(new RegistryAction(registry, "bank").open(null, null, Map.of("shared", "true"), back));
        assertEquals("shared", arg[0]);
        assertEquals(back, seen[0]);
    }
}
