package gg.resona.social.common;

import java.util.HashMap;
import java.util.Map;

/** {@code social.character} data: guild XP earned today per category, last guild seen (removal notice). */
public final class SocialCharData {
    /** Reset-clock day of {@link #guildEarned}. */
    public int guildDay = -1;
    public Map<String, Long> guildEarned = new HashMap<>();
    /** Guild id the character belonged to when last loaded (0 = none). */
    public long lastGuild;
    public String lastGuildName = "";
}
