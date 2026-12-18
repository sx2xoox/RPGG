package gg.resona.progression.codex;

/**
 * Hunter's note on a monster ({@code content/codex/*.yml}, {@code type: monster}); shown once the third kill
 * milestone is reached. {@code author} is who wrote it.
 */
public record MonsterNote(String id, String mob, String author, String text) {
}
