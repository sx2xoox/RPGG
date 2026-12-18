package gg.resona.social.common;

import java.util.HashSet;
import java.util.Set;

/** {@code social.prefs} account data: chat channel and social privacy settings. */
public final class SocialPrefs {

    public enum Whispers { ALL, FRIENDS, NONE }

    /** Current chat channel id (party/guild fall back to the default when not applicable). */
    public String channel = "";
    /** Hidden server-wide channels (global, trade). */
    public Set<String> hidden = new HashSet<>();
    public boolean partyFrames = true;
    public boolean friendNotify = true;
    public Whispers whispers = Whispers.ALL;
    public boolean tradeRequests = true;
    public boolean partyInvites = true;
    public boolean guildInvites = true;
}
