package gg.resona.npc.runtime;

import gg.resona.core.text.Glyphs;
import gg.resona.npc.model.NpcDef;
import gg.resona.npc.model.NpcKind;
import gg.resona.ui.screen.Art;
import org.jetbrains.annotations.Nullable;

import java.util.function.Predicate;

/**
 * Picks the dialogue portrait of a speaker (docs/modules/npc_presentation.md §6.3). The id goes to
 * {@code DialogueScreen.Builder.portrait}, which draws {@code screen.portrait.<id>}.
 *
 * <p>Order: {@code <portrait>.<mood>} → {@code <portrait>} → {@code generic_<kind>}. The pack draws a portrait for
 * every NPC that has a skin (projected from the skin, {@code tools/pack/gen/portraits.py}); the kind emblem covers an
 * NPC added before its skin. A speaker that is not an NPC (quest scene narration) uses {@link #NARRATOR}.
 */
public final class NpcPortraits {

    /** Portrait of narration lines (no NPC speaking). */
    public static final String NARRATOR = "narrator";
    /** Prefix of the per-kind fallback portraits ({@code generic_merchant} ...). */
    public static final String GENERIC = "generic_";

    private NpcPortraits() {
    }

    /** Portrait id for {@code npc} with the expression {@code mood} (null = default face). */
    public static String resolve(@Nullable NpcDef npc, @Nullable String mood) {
        return resolve(npc, mood, id -> Glyphs.has(Art.portrait(id)));
    }

    /** As {@link #resolve(NpcDef, String)} against an explicit set of existing portrait ids (tests). */
    public static String resolve(@Nullable NpcDef npc, @Nullable String mood, Predicate<String> exists) {
        if (npc == null) return NARRATOR;
        String base = npc.portrait() == null || npc.portrait().isBlank() ? npc.id() : npc.portrait();
        if (mood != null && !mood.isBlank()) {
            String m = base + "." + mood;
            if (exists.test(m)) return m;
        }
        if (exists.test(base)) return base;
        return generic(NpcKind.of(npc));
    }

    /** Fallback portrait id of a kind. */
    public static String generic(NpcKind kind) {
        return GENERIC + kind.id();
    }
}
