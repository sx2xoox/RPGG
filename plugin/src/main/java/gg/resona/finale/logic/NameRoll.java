package gg.resona.finale.logic;

import java.util.ArrayList;
import java.util.List;

/**
 * Names the last shard calls out in the third phase, each one bringing a wandering will (hush echo). The pool is the
 * people whose names were given up along the road (토마 the surveyor is always there: nobody called him back), minus
 * the ones the player called back or wrote down:
 * <ul>
 *   <li>{@code quest.ch6.names}: 1 = all three miners called home (no 하스, 몰리, 키트), 3 = only 키트 called.</li>
 *   <li>{@code quest.ch7.serban}: 1 or 2 = 베르트 / 세르반 written in the record (no 베르트).</li>
 *   <li>{@code quest.ch4.orvin_named}: 2 = left struck from the roll (오르빈 is in the pool).</li>
 * </ul>
 */
public final class NameRoll {

    private NameRoll() {
    }

    public static List<String> pool(int names, int serban, int orvin) {
        List<String> out = new ArrayList<>();
        if (names != 1) {
            out.add("하스");
            out.add("몰리");
        }
        if (names != 1 && names != 3) out.add("키트");
        out.add("토마");
        if (serban != 1 && serban != 2) out.add("베르트");
        if (orvin == 2) out.add("오르빈");
        return out;
    }
}
