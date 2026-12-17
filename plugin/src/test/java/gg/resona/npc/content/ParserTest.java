package gg.resona.npc.content;

import gg.resona.core.content.ContentIssues;
import gg.resona.npc.model.Action;
import gg.resona.npc.model.Choice;
import gg.resona.npc.model.Condition;
import gg.resona.npc.model.DialogueDef;
import gg.resona.npc.model.NpcDef;
import gg.resona.npc.model.Placement;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ParserTest {

    private static Map<String, Object> yaml(String s) {
        YamlConfiguration y = new YamlConfiguration();
        try {
            y.loadFromString(s);
        } catch (Exception e) {
            throw new IllegalArgumentException(e);
        }
        return Plain.map(Plain.of(y));
    }

    private static List<String> messages(ContentIssues issues) {
        return issues.all().stream().map(i -> i.where() + ": " + i.message()).toList();
    }

    @Test
    void conditionsParseIntoTheModel() {
        ContentIssues issues = new ContentIssues();
        Problems p = new Problems(issues, "t");
        Condition c = ConditionParser.parse(yaml("""
                c:
                  level: [10, 20]
                  class: [vanguard, seeker]
                  flag: {key: door, min: 2}
                  not_met: mira
                  gold: 50
                """).get("c"), "c", p);
        assertEquals(List.of(), messages(issues));
        Condition.All all = (Condition.All) c;
        assertEquals(5, all.terms().size());
        assertTrue(all.terms().contains(new Condition.Level(10, 20)));
        assertTrue(all.terms().contains(new Condition.ClassIs(Set.of("vanguard", "seeker"))));
        assertTrue(all.terms().contains(new Condition.Flag("door", 2, Integer.MAX_VALUE)));
        assertTrue(all.terms().contains(new Condition.Not(new Condition.Met("mira"))));
    }

    @Test
    void badConditionsAreErrors() {
        ContentIssues issues = new ContentIssues();
        Problems p = new Problems(issues, "t");
        ConditionParser.parse(yaml("c: {level: [20, 10]}").get("c"), "a", p);
        ConditionParser.parse(yaml("c: {quest: {id: q}}").get("c"), "b", p);
        ConditionParser.parse(yaml("c: {currency: {type: diamonds, amount: 1}}").get("c"), "c", p);
        assertEquals(3, issues.errorCount(), messages(issues).toString());
    }

    @Test
    void actionsParse_andGiveItemNeedsOnce() {
        ContentIssues issues = new ContentIssues();
        Problems p = new Problems(issues, "t");
        List<Action> ok = ActionParser.parseList(yaml("""
                a:
                  - {set_flag: door, value: 2}
                  - {add_flag: count, by: -1}
                  - {give_item: health_potion_fields, amount: 3, once: gift}
                  - {open: forge, tab: salvage}
                  - {teleport: {waystone: fields_wayside}}
                  - {sound: minecraft:block.bell.use, pitch: 1.5}
                """).get("a"), "a", p);
        assertEquals(List.of(), messages(issues));
        assertEquals(new Action.SetFlag("door", 2), ok.get(0));
        assertEquals(new Action.AddFlag("count", -1), ok.get(1));
        assertEquals(new Action.GiveItem("health_potion_fields", 3, "gift"), ok.get(2));
        assertEquals(new Action.Open("forge", Map.of("tab", "salvage")), ok.get(3));
        assertTrue(ok.get(3).leaves() && ok.get(4).leaves());
        assertFalse(ok.get(0).leaves());

        ActionParser.parseList(yaml("""
                a:
                  - {give_item: health_potion_fields}
                  - {teleport: {anchor: spawn, waystone: x}}
                  - {explode: now}
                  - {sound: minecraft:x, pitch: 9}
                """).get("a"), "a", p);
        assertEquals(4, issues.errorCount(), messages(issues).toString());
    }

    @Test
    void choicesAndTextParse() {
        ContentIssues issues = new ContentIssues();
        DialogueDef d = DialogueParser.parse("d", yaml("""
                npc: mira
                start: a
                nodes:
                  a:
                    text: |-
                      first
                      second
                    choices:
                      - text: go
                        tooltip: tip
                        if: {level: 30}
                        locked: true
                        goto: end
                """), new Problems(issues, "t"));
        assertEquals(List.of(), messages(issues));
        assertEquals("first<newline>second", d.nodes().get("a").text());
        Choice c = d.nodes().get("a").choices().getFirst();
        assertEquals(List.of("tip"), c.tooltip());
        assertTrue(c.showLocked());
        assertEquals(null, c.next(), "goto: end closes the conversation");
    }

    @Test
    void unknownKeysWarn() {
        ContentIssues issues = new ContentIssues();
        DialogueParser.parse("d", yaml("""
                start: a
                nodes:
                  a:
                    txt: typo
                    text: a
                    choices: [{text: x, gogo: a}]
                """), new Problems(issues, "t"));
        assertEquals(0, issues.errorCount());
        assertEquals(2, issues.all().size(), messages(issues).toString());
    }

    @Test
    void npcPlacementForms() {
        ContentIssues issues = new ContentIssues();
        Problems p = new Problems(issues, "t");
        Placement exact = NpcParser.placement(yaml("l: {anchor: bank}").get("l"), "l", p);
        Placement near = NpcParser.placement(yaml("l: {anchor: plaza, offset: [5, 2]}").get("l"), "l", p);
        Placement way = NpcParser.placement(yaml("l: {waystone: fields_wayside, offset: [8, 3], yaw: 90}").get("l"), "l", p);
        Placement xyz = NpcParser.placement(yaml("l: {xyz: [1, 64, 2]}").get("l"), "l", p);
        Placement xz = NpcParser.placement(yaml("l: {xz: [1, 2]}").get("l"), "l", p);
        assertEquals(List.of(), messages(issues));
        assertFalse(exact.groundSnap());
        assertTrue(near.groundSnap(), "a horizontal anchor offset stands on the ground");
        assertEquals(5, near.x());
        assertTrue(way.groundSnap() && way.hasYaw());
        assertFalse(xyz.groundSnap());
        assertTrue(xz.groundSnap());

        NpcParser.placement(yaml("l: {anchor: a, waystone: b}").get("l"), "l", p);
        NpcParser.placement(yaml("l: {xz: [1]}").get("l"), "l", p);
        assertEquals(2, issues.errorCount());
    }

    @Test
    void npcDefaultsAndChecks() {
        ContentIssues issues = new ContentIssues();
        NpcParser parser = new NpcParser(m -> m.equals("LANTERN"));
        NpcDef n = parser.parse("mira", yaml("""
                name: 미라
                role: 등대지기
                icon: guide
                location: {anchor: guide}
                skin: {model: slim}
                equipment:
                  main_hand: {material: lantern}
                  off_hand: {material: diamond_sword}
                gestures: {swing: [5, 3]}
                scale: 3
                pose: flying
                dialogue: mira
                voice: {register: 해요체, wants: 불}
                """), new Problems(issues, "t"));
        assertEquals("icon.ui.npc_guide", n.roleIcon());
        assertEquals("mira", n.portrait(), "portrait defaults to the npc id");
        assertTrue(n.skin().slim());
        assertEquals("alex", n.skin().fallback());
        assertEquals("resona:entity/npc/mira", n.skin().texture());
        assertEquals("standing", n.pose());
        assertEquals(1.0, n.scale());
        assertEquals(1, n.equipment().size());
        assertEquals(4, issues.errorCount(), messages(issues).toString());
    }
}
