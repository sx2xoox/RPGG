package gg.resona.cosmetic.data;

import java.util.HashMap;
import java.util.Map;

/**
 * Per-character wardrobe ({@code cosmetic.wardrobe}): {@code looks} kind key (weapon:greatsword, helmet:heavy, …)
 * to appearance id or {@code hidden}; {@code dyes} armor slot (helmet/chest/legs/boots) to dye id.
 */
public final class WardrobeData {
    public static final String HIDDEN = "hidden";
    public Map<String, String> looks = new HashMap<>();
    public Map<String, String> dyes = new HashMap<>();
    public int version = 1;
}
