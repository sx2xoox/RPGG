package gg.resona.hud.runtime;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The right-edge sidebar composition (quest tracker over party section): both sections fit, the party section is
 * separated by a blank line and its header, and over the client's 15-line limit the quest lines give way before
 * party health does.
 */
class SidebarComposeTest {

    private static List<Component> lines(String prefix, int n) {
        return IntStream.range(0, n).<Component>mapToObj(i -> Component.text(prefix + i)).toList();
    }

    private static List<String> plain(List<Component> lines) {
        return lines.stream().map(c -> ((net.kyori.adventure.text.TextComponent) c).content()).toList();
    }

    @Test
    void trackerOnlyAndPartyOnlyPassThrough() {
        assertEquals(List.of("q0", "q1"), plain(TrackerBoard.compose(lines("q", 2), List.of(), Component.text("파티"))));
        assertEquals(List.of("p0"), plain(TrackerBoard.compose(List.of(), lines("p", 1), Component.text("파티"))));
    }

    @Test
    void bothSectionsGetBlankLineAndPartyHeader() {
        List<Component> out = TrackerBoard.compose(lines("q", 2), lines("p", 2), Component.text("파티"));
        assertEquals(List.of("q0", "q1", " ", "파티", "p0", "p1"), plain(out));
    }

    @Test
    void overLimitQuestLinesGiveWayBeforeParty() {
        List<Component> out = TrackerBoard.compose(lines("q", 14), lines("p", 4), Component.text("파티"));
        assertEquals(15, out.size());
        assertTrue(plain(out).containsAll(List.of("p0", "p1", "p2", "p3")), plain(out).toString());
        assertEquals("p3", plain(out).getLast());
    }

    @Test
    void shortLinesArePaddedOffBothEdges() {
        Component fitted = TrackerBoard.fit(Component.text("메아리 늑대 처치 (3/12)"), 188);
        assertEquals(" 메아리 늑대 처치 (3/12) ",
                PlainTextComponentSerializer.plainText().serialize(fitted));
        assertTrue(TrackerBoard.estimateWidth(fitted) <= 188);
    }

    @Test
    void longLinesAreCutWithEllipsisInsideTheCap() {
        Component line = Component.text("[메인] ", NamedTextColor.GOLD, TextDecoration.BOLD)
                .append(Component.text("아주 긴 목표 줄이 오른쪽 가장자리에서 잘리는지 확인하는 줄입니다 (7/20)"));
        Component fitted = TrackerBoard.fit(line, 188);
        String plain = PlainTextComponentSerializer.plainText().serialize(fitted);
        assertTrue(plain.startsWith(" [메인] "), plain);
        assertTrue(plain.endsWith("… "), plain);
        assertTrue(TrackerBoard.estimateWidth(fitted) <= 188,
                plain + " = " + TrackerBoard.estimateWidth(fitted));
    }

    @Test
    void blankSeparatorPassesThrough() {
        assertEquals(Component.space(), TrackerBoard.fit(Component.space(), 188));
    }

    @Test
    void partyAloneIsCappedAtClientLimit() {
        assertEquals(15, TrackerBoard.compose(List.of(), lines("p", 20), Component.text("파티")).size());
    }
}
