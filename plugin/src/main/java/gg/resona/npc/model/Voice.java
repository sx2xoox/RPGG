package gg.resona.npc.model;

import java.util.List;

/** Character voice card (docs/WRITING.md §4). Writers' reference; not shown in game. */
public record Voice(String age, String origin, String register, List<String> tics, String wants, String fears,
                    List<String> avoid) {

    public Voice {
        tics = List.copyOf(tics);
        avoid = List.copyOf(avoid);
    }
}
