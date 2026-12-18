package gg.resona.progression.title;

import java.util.HashSet;
import java.util.Set;

/** Account-wide owned titles. {@code fresh} are owned but not yet seen in the title menu. */
public final class TitleData {
    public Set<String> owned = new HashSet<>();
    public Set<String> fresh = new HashSet<>();
    public int version = 1;
}
