package gg.resona.pack;

/** Where a player stands with the server resource pack. */
public enum PackState {
    /** Nothing sent yet (just connected, or delivery is off / the pack is unavailable). */
    NONE,
    /** Offer sent, no answer yet. */
    PENDING,
    /** The client accepted the offer and is downloading. */
    ACCEPTED,
    /** Downloaded, applying. */
    DOWNLOADED,
    /** Applied: glyph HUD, menus and item models render. */
    LOADED,
    /** The player refused the pack (soft enforcement only; strict mode disconnects). */
    DECLINED,
    /** Download, URL or reload failure (soft enforcement only, or a failed in-game reload). */
    FAILED;

    public boolean waiting() {
        return this == PENDING || this == ACCEPTED || this == DOWNLOADED;
    }

    /** The player will not get the pack this session unless it is sent again. */
    public boolean without() {
        return this == DECLINED || this == FAILED;
    }
}
