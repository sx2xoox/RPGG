package gg.resona.dungeon.data;

/** Per-character rift progress ({@code dungeon.progress}). Gson: add fields only, never change a type. */
public final class RiftProgress {
    /** Highest tier this character may open. */
    public int keystone = 1;
    public int clears;
    public int timedClears;
    /** Best timed clear ever. */
    public int bestTier;
    public long bestTimeMillis;
    /** Best timed clear of {@link #season}. */
    public int season;
    public int seasonBestTier;
    public long seasonBestTimeMillis;
    /** Theme of the last run, preselected in the gate menu ("" = random). */
    public String lastTheme = "";
}
