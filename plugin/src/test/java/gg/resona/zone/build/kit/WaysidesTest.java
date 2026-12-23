package gg.resona.zone.build.kit;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertTrue;

class WaysidesTest {
    /** A hidden place added to the content must be added to the keep-off list, or scenery may be drawn over it. */
    @Test
    void everyHiddenPlaceIsKeptClear() throws Exception {
        String yml;
        try (var in = getClass().getResourceAsStream("/content/points_of_interest/hidden_places.yml")) {
            yml = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        Matcher m = Pattern.compile("location: \\[(-?\\d+), *(?:-?\\d+, *)?(-?\\d+)]").matcher(yml);
        int n = 0;
        while (m.find()) {
            int x = Integer.parseInt(m.group(1)), z = Integer.parseInt(m.group(2));
            boolean kept = false;
            for (int[] h : Waysides.HIDDEN) kept |= Math.hypot(h[0] - x, h[1] - z) < 1;
            assertTrue(kept, "hidden place at " + x + ", " + z + " is missing from Waysides.HIDDEN");
            n++;
        }
        assertTrue(n >= 10, "hidden places read: " + n);
    }
}
