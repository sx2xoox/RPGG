package gg.resona.ui.screen.text;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class JosaTest {

    @Test
    void objectParticleFollowsTheLastSyllable() {
        assertEquals("을", Josa.object("선봉"));
        assertEquals("를", Josa.object("추적자"));
        assertEquals("를", Josa.object("비전학자"));
        assertEquals("를", Josa.object("울림사제"));
        assertEquals("을", Josa.object("공명의 장검 "));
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
