package gg.resona.zone.worldgen;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The build record goes into the world's saved data as gzipped bytes: NBT strings stop at 65,535 UTF-8 bytes. */
class BuiltStateTest {

    @Test
    void aRecordPastTheNbtStringCapRoundTrips() {
        BuiltState s = new BuiltState();
        Random r = new Random(7);
        for (int i = 0; i < 40; i++) {
            BuiltState.Structure st = new BuiltState.Structure();
            st.planner = "site_" + i;
            st.version = 3;
            st.bbox = new int[] {i, -i, i + 400, 300 - i};
            byte[] bits = new byte[3000];
            r.nextBytes(bits);
            st.footprint = java.util.Base64.getEncoder().encodeToString(bits);
            st.phase = "done";
            s.structures.put(st.planner, st);
        }
        String json = s.toJson();
        assertTrue(json.getBytes(StandardCharsets.UTF_8).length > 65_535, "test record must pass the NBT string cap");
        assertEquals(json, BuiltState.gunzip(BuiltState.gzip(json)));
    }
}
