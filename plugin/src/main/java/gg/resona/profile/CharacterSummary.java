package gg.resona.profile;

/** Lightweight row for the character selection screen. */
public record CharacterSummary(long id, int slot, String classId, int level, int paragon, long playtimeSeconds, long lastPlayed) {
}
