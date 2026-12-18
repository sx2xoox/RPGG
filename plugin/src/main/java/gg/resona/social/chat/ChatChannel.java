package gg.resona.social.chat;

import java.util.Locale;

/**
 * Chat channels. Lang: {@code social.chat.channel.<id>} (name), {@code social.chat.prefix.<id>} (line prefix).
 * {@code aliases} are the words accepted by {@code /채널}.
 */
public enum ChatChannel {
    GLOBAL(true, "전체", "global", "g", "all"),
    LOCAL(false, "지역", "local", "l", "근처"),
    PARTY(false, "파티", "party", "p"),
    GUILD(false, "길드", "guild", "gu"),
    TRADE(true, "거래", "trade", "t");

    public static final ChatChannel[] VALUES = values();

    private final boolean serverWide;
    private final String[] aliases;

    ChatChannel(boolean serverWide, String... aliases) {
        this.serverWide = serverWide;
        this.aliases = aliases;
    }

    /** Heard by every player (unless hidden in their settings). */
    public boolean serverWide() {
        return serverWide;
    }

    /** Players may hide this channel (only server-wide channels). */
    public boolean hideable() {
        return serverWide;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public String[] aliases() {
        return aliases.clone();
    }

    public static ChatChannel parse(String raw) {
        if (raw == null) return null;
        String s = raw.trim().toLowerCase(Locale.ROOT);
        for (ChatChannel c : VALUES) {
            if (c.id().equals(s)) return c;
            for (String a : c.aliases) if (a.equals(s)) return c;
        }
        return null;
    }
}
