package gg.resona.social;

import gg.resona.social.guild.GuildNameRules;
import gg.resona.social.guild.GuildNameRules.Problem;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GuildNameRulesTest {

    private final GuildNameRules rules = new GuildNameRules(2, 12, 2, 4,
            List.of("시발", "병신", "fuck", "ㅅㅂ"), List.of("운영자", "admin", "resona", "gm"));

    @Test
    void validNames() {
        assertNull(rules.checkName("등대지기"));
        assertNull(rules.checkName("Harbor Watch"));
        assertNull(rules.checkName("종탑 3번지"));
        assertNull(rules.checkName("가나"));
    }

    @Test
    void lengthAndCharacters() {
        assertEquals(Problem.EMPTY, rules.checkName(" "));
        assertEquals(Problem.TOO_SHORT, rules.checkName("가"));
        assertEquals(Problem.TOO_LONG, rules.checkName("가나다라마바사아자차카타파"));
        assertEquals(Problem.CHARACTERS, rules.checkName("등대★지기"));
        assertEquals(Problem.CHARACTERS, rules.checkName("ㄱㄴㄷ"), "bare jamo are not allowed");
        assertEquals(Problem.CHARACTERS, rules.checkName("<red>길드"));
        assertEquals(Problem.SPACES, rules.checkName(" 등대"));
        assertEquals(Problem.SPACES, rules.checkName("등대  지기"));
    }

    @Test
    void profanityEvasionIsCaught() {
        assertEquals(Problem.PROFANITY, rules.checkName("시발길드"));
        assertEquals(Problem.PROFANITY, rules.checkName("시 발"));
        assertEquals(Problem.PROFANITY, rules.checkName("FUCK"));
        assertEquals(Problem.PROFANITY, rules.checkName("Fu ck"));
        assertEquals(Problem.PROFANITY, rules.checkName("시1발"), "digits between syllables");
        assertEquals(Problem.PROFANITY, rules.checkName("병x신단"), "latin letters between syllables");
        assertEquals(Problem.PROFANITY, rules.checkTag("병8신"));
        assertNull(rules.checkName("종탑 3번지"), "hangul-only matching must not invent words");
        assertFalse(rules.clean("ㅅ ㅂ 진짜"));
        assertFalse(rules.clean("시.1.발 진짜"));
        assertTrue(rules.clean("오늘 밤 균열 갑니다"));
    }

    @Test
    void reservedWords() {
        assertEquals(Problem.RESERVED, rules.checkName("운영자모임"));
        assertEquals(Problem.RESERVED, rules.checkName("ADMIN"));
        assertEquals(Problem.RESERVED, rules.checkName("Resona Guard"));
        assertEquals(Problem.RESERVED, rules.checkName("G M"));
        assertEquals(Problem.RESERVED, rules.checkName("4dmin"), "digit look-alikes are folded");
    }

    @Test
    void tags() {
        assertNull(rules.checkTag("등대"));
        assertNull(rules.checkTag("HW"));
        assertEquals(Problem.SPACES, rules.checkTag("H W"));
        assertEquals(Problem.TOO_LONG, rules.checkTag("가나다라마"));
        assertEquals(Problem.TOO_SHORT, rules.checkTag("가"));
        assertEquals(Problem.PROFANITY, rules.checkTag("병신"));
    }

    @Test
    void uniquenessKeyIgnoresCaseAndSpaces() {
        assertEquals(GuildNameRules.key("Harbor Watch"), GuildNameRules.key("harborwatch"));
        assertEquals(GuildNameRules.key("등대 지기"), GuildNameRules.key("등대지기"));
    }
}
