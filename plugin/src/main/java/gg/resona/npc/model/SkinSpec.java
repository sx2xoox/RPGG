package gg.resona.npc.model;

/**
 * Mannequin skin.
 *
 * @param texture  texture asset id for the body (e.g. {@code resona:entity/npc/mira}). The resource pack must contain
 *                 {@code assets/<ns>/textures/<path>.png}; otherwise the vanilla {@code fallback} is used.
 * @param slim     slim (3 px) arms
 * @param fallback vanilla default skin name ({@code steve}, {@code alex}, {@code ari}, {@code efe}, {@code kai},
 *                 {@code makena}, {@code noor}, {@code sunny}, {@code zuri})
 */
public record SkinSpec(String texture, boolean slim, String fallback) {

    public static final java.util.List<String> VANILLA = java.util.List.of(
            "steve", "alex", "ari", "efe", "kai", "makena", "noor", "sunny", "zuri");

    /** Default texture id of an NPC: {@code resona:entity/npc/<id>}. */
    public static String defaultTexture(String npcId) {
        return "resona:entity/npc/" + npcId;
    }

    /** Vanilla texture id of the fallback skin for the arm model. */
    public String vanillaTexture() {
        return "minecraft:entity/player/" + (slim ? "slim/" : "wide/") + fallback;
    }

    /** Path of the texture inside a resource pack zip. */
    public static String packPath(String textureId) {
        int c = textureId.indexOf(':');
        String ns = c < 0 ? "minecraft" : textureId.substring(0, c);
        String path = c < 0 ? textureId : textureId.substring(c + 1);
        return "assets/" + ns + "/textures/" + path + ".png";
    }
}
