package gg.resona.cosmetic.data;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Account-wide cosmetic collection ({@code cosmetic.collection}). {@code appearances} holds item definition ids
 * (an appearance is owned when any item of its group is). {@code fresh} holds {@code kind:id} not yet seen.
 */
public final class CollectionData {
    public Set<String> appearances = new LinkedHashSet<>();
    public Set<String> dyes = new LinkedHashSet<>();
    public Set<String> pets = new LinkedHashSet<>();
    public Set<String> mounts = new LinkedHashSet<>();
    public Set<String> fresh = new LinkedHashSet<>();
    /** Codex item records and starter grants were copied in once. */
    public boolean seeded;
    /** Hide other players' pets on this account's screen. */
    public boolean hideOthersPets;
    public int version = 1;
}
