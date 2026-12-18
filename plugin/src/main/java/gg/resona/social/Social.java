package gg.resona.social;

import gg.resona.social.common.SocialContext;

/** The social module's services, handed to menus and commands that cross features (party menu → trade, friends). */
public final class Social {

    private final SocialContext ctx;
    PartyService parties;
    GuildService guilds;
    TradeService trades;
    ChatService chat;
    FriendService friends;

    Social(SocialContext ctx) {
        this.ctx = ctx;
    }

    public SocialContext ctx() {
        return ctx;
    }

    public PartyService parties() {
        return parties;
    }

    public GuildService guilds() {
        return guilds;
    }

    public TradeService trades() {
        return trades;
    }

    public ChatService chat() {
        return chat;
    }

    public FriendService friends() {
        return friends;
    }
}
