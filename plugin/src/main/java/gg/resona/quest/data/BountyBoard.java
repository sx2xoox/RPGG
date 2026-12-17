package gg.resona.quest.data;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** One kind of board (daily or weekly) for one reset period. */
public final class BountyBoard {
    /** Reset period the offers belong to; -1 = never rolled. */
    public long period = -1;
    public List<String> offers = new ArrayList<>();
    /** Offers accepted this period (they stay on the board while active). */
    public Set<String> taken = new LinkedHashSet<>();
    /** Offers turned in this period. */
    public Set<String> done = new LinkedHashSet<>();
    public int rerolls;
    /** Level the offers were rolled for. */
    public int level;
}
