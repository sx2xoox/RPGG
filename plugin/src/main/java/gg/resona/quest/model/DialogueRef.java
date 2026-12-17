package gg.resona.quest.model;

import org.jetbrains.annotations.Nullable;

/** An NPC-module dialogue opened when a stage starts or ends ({@code node} null = its start entries). */
public record DialogueRef(String npc, String dialogue, @Nullable String node) {
}
