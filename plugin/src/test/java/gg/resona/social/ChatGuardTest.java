package gg.resona.social;

import gg.resona.social.chat.ChatChannel;
import gg.resona.social.chat.ChatGuard;
import gg.resona.social.chat.ChatGuard.Verdict;
import gg.resona.social.chat.RateLimiter;
import gg.resona.social.chat.RepeatFilter;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChatGuardTest {

    @Test
    void bucketAllowsBurstThenRefills() {
        RateLimiter r = new RateLimiter(3, 1000);
        assertTrue(r.tryAcquire(0));
        assertTrue(r.tryAcquire(0));
        assertTrue(r.tryAcquire(0));
        assertFalse(r.tryAcquire(10));
        assertEquals(990, r.waitMs(10));
        assertTrue(r.tryAcquire(1000));
        assertFalse(r.tryAcquire(1001));
        assertTrue(r.tryAcquire(3500));
        assertTrue(r.tryAcquire(3500));
    }

    @Test
    void bucketNeverExceedsBurst() {
        RateLimiter r = new RateLimiter(2, 100);
        r.tryAcquire(0);
        assertTrue(r.tryAcquire(1_000_000));
        assertTrue(r.tryAcquire(1_000_000));
        assertFalse(r.tryAcquire(1_000_000));
    }

    @Test
    void repeatFilterNormalizes() {
        RepeatFilter f = new RepeatFilter(3, 30_000);
        assertFalse(f.repeated("팝니다 대검", 0));
        assertTrue(f.repeated("팝니다  대검!!", 1000));
        assertTrue(f.repeated("팝니다...대검", 2000));
        assertFalse(f.repeated("삽니다 대검", 3000));
        assertFalse(f.repeated("팝니다 대검", 40_000), "outside the window");
        assertFalse(f.repeated("ㅋㅋ", 0));
        assertTrue(f.repeated("ㅋㅋㅋㅋㅋㅋ", 100));
    }

    @Test
    void repeatHistoryIsBounded() {
        RepeatFilter f = new RepeatFilter(2, 60_000);
        f.repeated("a", 0);
        f.repeated("b", 1);
        f.repeated("c", 2);
        assertFalse(f.repeated("a", 3), "a fell out of the 2-message history");
    }

    private static ChatGuard guard() {
        return new ChatGuard(new ChatGuard.Settings(4, 1500, Map.of(ChatChannel.TRADE, 20_000L), 3, 30_000, 4, 30_000));
    }

    @Test
    void channelCooldown() {
        ChatGuard g = guard();
        assertTrue(g.check(ChatChannel.TRADE, "철광석 팝니다", 0).ok());
        ChatGuard.Check c = g.check(ChatChannel.TRADE, "대검 팝니다", 5000);
        assertEquals(Verdict.COOLDOWN, c.verdict());
        assertEquals(15_000, c.waitMs());
        assertTrue(g.check(ChatChannel.LOCAL, "안녕", 5000).ok(), "other channels are not on cooldown");
        assertTrue(g.check(ChatChannel.TRADE, "대검 팝니다", 20_000).ok());
    }

    @Test
    void floodGetsTooFastAndThenAutoMute() {
        ChatGuard g = guard();
        for (int i = 0; i < 4; i++) assertTrue(g.check(ChatChannel.LOCAL, "msg" + i, 0).ok());
        assertEquals(Verdict.TOO_FAST, g.check(ChatChannel.LOCAL, "x1", 10).verdict());
        assertEquals(Verdict.TOO_FAST, g.check(ChatChannel.LOCAL, "x2", 20).verdict());
        assertEquals(Verdict.TOO_FAST, g.check(ChatChannel.LOCAL, "x3", 30).verdict());
        assertEquals(Verdict.AUTO_MUTE, g.check(ChatChannel.LOCAL, "x4", 40).verdict());
    }

    @Test
    void repeatsAreRefused() {
        ChatGuard g = guard();
        assertTrue(g.check(ChatChannel.LOCAL, "같이 사냥하실 분", 0).ok());
        assertEquals(Verdict.REPEAT, g.check(ChatChannel.LOCAL, "같이 사냥하실 분", 2000).verdict());
    }

    @Test
    void channelParse() {
        assertEquals(ChatChannel.GUILD, ChatChannel.parse("길드"));
        assertEquals(ChatChannel.PARTY, ChatChannel.parse("P"));
        assertEquals(ChatChannel.GLOBAL, ChatChannel.parse("전체"));
        assertEquals(null, ChatChannel.parse("귓속말"));
    }
}
