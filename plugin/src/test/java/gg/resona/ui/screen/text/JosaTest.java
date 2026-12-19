package gg.resona.ui.screen.text;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class JosaTest {

    @Test
    void objectParticleFollowsTheLastSyllable() {
        assertEquals("를", Josa.object("워리어"));
        assertEquals("를", Josa.object("레인저"));
        assertEquals("를", Josa.object("메이지"));
        assertEquals("을", Josa.object("클레릭"));
        assertEquals("을", Josa.object("팔라딘"));
        assertEquals("을", Josa.object("녹철 대검 "));
    }

    @Test
    void directionTreatsRieulLikeAVowel() {
        assertEquals("로", Josa.direction("잿빛 항구"));
        assertEquals("로", Josa.direction("울림 마을"));
        assertEquals("으로", Josa.direction("울림 평원"));
        assertEquals("으로", Josa.direction("깊은 골 야영지 숲"));
    }

    @Test
    void digitsAndLatin() {
        assertEquals("을", Josa.object("Lv.1"));
        assertEquals("를", Josa.object("Lv.2"));
    }
}
