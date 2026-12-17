package gg.resona.npc.content;

import gg.resona.core.content.ContentIssues;
import gg.resona.npc.logic.DialogueGraph;
import gg.resona.npc.model.DialogueDef;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Graph validation: dangling links, unreachable nodes, response limits, branch (router) nodes. */
class DialogueGraphTest {

    static DialogueDef parse(String yaml) {
        return parse(yaml, new ContentIssues());
    }

    static DialogueDef parse(String yaml, ContentIssues issues) {
        YamlConfiguration y = new YamlConfiguration();
        try {
            y.loadFromString(yaml);
        } catch (Exception e) {
            throw new IllegalArgumentException(e);
        }
        Map<String, Object> m = Plain.map(Plain.of(y));
        return DialogueParser.parse("d", m, new Problems(issues, "test.yml"));
    }

    private static List<String> errors(DialogueDef d) {
        return DialogueGraph.check(d).stream().filter(DialogueGraph.Problem::error).map(p -> p.where() + ": " + p.message()).toList();
    }

    private static List<String> warnings(DialogueDef d) {
        return DialogueGraph.check(d).stream().filter(p -> !p.error()).map(DialogueGraph.Problem::where).toList();
    }

    @Test
    void validGraphHasNoProblems() {
        DialogueDef d = parse("""
                start:
                  - {if: {level: 10}, node: vet}
                  - hi
                nodes:
                  hi:
                    text: hello
                    choices:
                      - {text: more, goto: more}
                      - {text: bye}
                  vet:
                    text: veteran
                    next: more
                  more:
                    text: done
                """);
        assertEquals(List.of(), DialogueGraph.check(d));
    }

    @Test
    void danglingLinksAreErrors() {
        DialogueDef d = parse("""
                start: [nope]
                nodes:
                  hi:
                    text: hello
                    next: missing
                    choices: []
                  two:
                    text: x
                    choices:
                      - {text: go, goto: gone}
                """);
        List<String> e = errors(d);
        assertTrue(e.stream().anyMatch(s -> s.startsWith("d.start[0]") && s.contains("'nope'")), e.toString());
        assertTrue(e.stream().anyMatch(s -> s.startsWith("d.nodes.hi.next") && s.contains("'missing'")), e.toString());
        assertTrue(e.stream().anyMatch(s -> s.startsWith("d.nodes.two.choices[0].goto") && s.contains("'gone'")), e.toString());
    }

    @Test
    void unreachableNodesAreWarnings() {
        DialogueDef d = parse("""
                start: a
                nodes:
                  a: {text: a, next: b}
                  b: {text: b}
                  island: {text: nobody comes here, next: a}
                """);
        assertEquals(List.of(), errors(d));
        assertEquals(List.of("d.nodes.island"), warnings(d));
        assertEquals(List.of("island"), DialogueGraph.unreachable(d));
    }

    @Test
    void startNeedsUnconditionalFallback() {
        DialogueDef d = parse("""
                start:
                  - {if: {level: 10}, node: a}
                nodes:
                  a: {text: a}
                """);
        assertTrue(errors(d).stream().anyMatch(s -> s.contains("unconditional")), errors(d).toString());
        DialogueDef hidden = parse("""
                start: [a, b]
                nodes:
                  a: {text: a}
                  b: {text: b}
                """);
        assertTrue(warnings(hidden).contains("d.start[0]"), "an early fallback hides later entries");
    }

    @Test
    void responseLimitsAndExtensionRow() {
        String five = """
                start: a
                nodes:
                  a:
                    text: a
                    %s
                    choices:
                      - {text: '1'}
                      - {text: '2'}
                      - {text: '3'}
                      - {text: '4'}
                """;
        assertEquals(List.of(), errors(parse(five.formatted(""))), "four responses fit");
        assertEquals(1, errors(parse(five.formatted("extensions: true"))).size(), "extensions keep a row free");
    }

    @Test
    void choicesAndNextAreExclusive_andEmptyTextIsAnError() {
        DialogueDef d = parse("""
                start: a
                nodes:
                  a:
                    text: a
                    next: b
                    choices: [{text: x}]
                  b:
                    text: ''
                """);
        List<String> e = errors(d);
        assertTrue(e.stream().anyMatch(s -> s.startsWith("d.nodes.a.next")), e.toString());
        assertTrue(e.stream().anyMatch(s -> s.startsWith("d.nodes.b.text")), e.toString());
    }

    @Test
    void leavingActionsCannotGoToANode() {
        DialogueDef d = parse("""
                start: a
                nodes:
                  a:
                    text: a
                    actions: [{open: shop, id: weapons}]
                    choices:
                      - {text: shop, actions: [{open: shop, id: weapons}], goto: a}
                      - {text: two, actions: [{open: bank}, {teleport: {anchor: spawn}}]}
                """);
        List<String> e = errors(d);
        assertTrue(e.stream().anyMatch(s -> s.startsWith("d.nodes.a.actions")), e.toString());
        assertTrue(e.stream().anyMatch(s -> s.startsWith("d.nodes.a.choices[0].goto")), e.toString());
        assertTrue(e.stream().anyMatch(s -> s.startsWith("d.nodes.a.choices[1].actions")), e.toString());
    }

    @Test
    void branchNodesRouteAndAreChecked() {
        DialogueDef ok = parse("""
                start: a
                nodes:
                  a:
                    text: a
                    choices: [{text: tips, goto: tips}]
                  tips:
                    branch:
                      - {if: {class: vanguard}, node: t1}
                      - t2
                  t1: {text: shield up}
                  t2: {text: run}
                """);
        assertEquals(List.of(), DialogueGraph.check(ok));
        assertTrue(DialogueGraph.reachable(ok).containsAll(List.of("t1", "t2")));

        DialogueDef bad = parse("""
                start: r
                nodes:
                  r:
                    text: should not be here
                    branch:
                      - {if: {level: 5}, node: r}
                      - {if: {level: 9}, node: nowhere}
                """);
        List<String> e = errors(bad);
        assertTrue(e.stream().anyMatch(s -> s.startsWith("d.nodes.r.text")), e.toString());
        assertTrue(e.stream().anyMatch(s -> s.contains("itself")), e.toString());
        assertTrue(e.stream().anyMatch(s -> s.contains("'nowhere'")), e.toString());
        assertTrue(e.stream().anyMatch(s -> s.contains("unconditional")), e.toString());
    }

    @Test
    void branchOnlyLoopsAreErrors() {
        DialogueDef d = parse("""
                start: [a]
                nodes:
                  a:
                    branch:
                      - {if: {level: 10}, node: shown}
                      - b
                  b:
                    branch:
                      - {if: {level: 5}, node: a}
                      - shown
                  shown:
                    text: hi
                    next: a
                """);
        List<String> e = errors(d);
        assertTrue(e.stream().anyMatch(s -> s.contains("loop")), e.toString());
        // a loop through a node that shows text is a normal conversation cycle
        DialogueDef ok = parse("""
                start: [a]
                nodes:
                  a:
                    branch:
                      - {if: {level: 10}, node: shown}
                      - shown
                  shown:
                    text: hi
                    next: a
                """);
        assertEquals(List.of(), errors(ok));
    }
}
