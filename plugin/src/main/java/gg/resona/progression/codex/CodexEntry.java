package gg.resona.progression.codex;

/** One parsed entry of {@code content/codex}: either a lore entry or a monster note. */
public record CodexEntry(LoreDef lore, MonsterNote note) {
}
