package gg.resona.social;

import gg.resona.social.guild.GuildPermission;
import gg.resona.social.guild.GuildRank;
import gg.resona.social.guild.RankSettings;
import gg.resona.social.guild.RankTable;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.Map;

import static gg.resona.social.guild.GuildRank.MASTER;
import static gg.resona.social.guild.GuildRank.MEMBER;
import static gg.resona.social.guild.GuildRank.OFFICER;
import static gg.resona.social.guild.GuildRank.RECRUIT;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RankTableTest {

    private static RankTable defaults() {
        return new RankTable(Map.of(
                OFFICER, new RankSettings(EnumSet.of(GuildPermission.INVITE, GuildPermission.KICK, GuildPermission.PROMOTE,
                        GuildPermission.DEMOTE, GuildPermission.EDIT_MOTD, GuildPermission.BANK_VIEW, GuildPermission.BANK_DEPOSIT,
                        GuildPermission.BANK_WITHDRAW, GuildPermission.VIEW_LOGS, GuildPermission.GUILD_CHAT), 20, 50_000),
                MEMBER, new RankSettings(EnumSet.of(GuildPermission.BANK_VIEW, GuildPermission.BANK_DEPOSIT, GuildPermission.BANK_WITHDRAW,
                        GuildPermission.GUILD_CHAT), 5, 0),
                RECRUIT, new RankSettings(EnumSet.of(GuildPermission.GUILD_CHAT, GuildPermission.BANK_VIEW), 0, 0)));
    }

    @Test
    void masterHasEverything() {
        RankTable t = defaults();
        for (GuildPermission p : GuildPermission.VALUES) assertTrue(t.has(MASTER, p), p.id());
        assertEquals(Integer.MAX_VALUE, t.bankItemsLeft(MASTER, 1000));
        assertEquals(Long.MAX_VALUE, t.treasuryLeft(MASTER, 1000));
    }

    @Test
    void masterOnlyPermissionsCannotBeGranted() {
        RankTable t = defaults();
        assertFalse(t.set(OFFICER, GuildPermission.DISBAND, true));
        assertFalse(t.has(OFFICER, GuildPermission.DISBAND));
        assertFalse(t.set(MASTER, GuildPermission.INVITE, false));
        assertTrue(t.has(MASTER, GuildPermission.INVITE));
        // a stored mask with a master-only bit is cleaned on load
        RankTable loaded = new RankTable(Map.of(MEMBER, new RankSettings(EnumSet.of(GuildPermission.TRANSFER, GuildPermission.GUILD_CHAT), 1, 1)));
        assertFalse(loaded.has(MEMBER, GuildPermission.TRANSFER));
        assertTrue(loaded.has(MEMBER, GuildPermission.GUILD_CHAT));
    }

    @Test
    void kickMatrix() {
        RankTable t = defaults();
        assertTrue(t.canKick(MASTER, OFFICER));
        assertTrue(t.canKick(OFFICER, MEMBER));
        assertTrue(t.canKick(OFFICER, RECRUIT));
        assertFalse(t.canKick(OFFICER, OFFICER), "same rank");
        assertFalse(t.canKick(OFFICER, MASTER));
        assertFalse(t.canKick(MEMBER, RECRUIT), "member lacks KICK");
        t.set(MEMBER, GuildPermission.KICK, true);
        assertTrue(t.canKick(MEMBER, RECRUIT));
        assertFalse(t.canKick(MEMBER, MEMBER));
    }

    @Test
    void promoteStaysBelowActorAndNeverMakesAMaster() {
        RankTable t = defaults();
        assertTrue(t.canPromote(MASTER, MEMBER), "member -> officer by master");
        assertFalse(t.canPromote(MASTER, OFFICER), "officer -> master is a transfer");
        assertTrue(t.canPromote(OFFICER, RECRUIT), "recruit -> member by officer");
        assertFalse(t.canPromote(OFFICER, MEMBER), "member -> officer would equal the officer");
        assertFalse(t.canPromote(MEMBER, RECRUIT), "no PROMOTE");
    }

    @Test
    void demoteNeedsALowerTargetAndARankBelow() {
        RankTable t = defaults();
        assertTrue(t.canDemote(MASTER, OFFICER));
        assertTrue(t.canDemote(OFFICER, MEMBER));
        assertFalse(t.canDemote(OFFICER, RECRUIT), "nothing below recruit");
        assertFalse(t.canDemote(OFFICER, OFFICER));
        assertFalse(t.canDemote(MEMBER, RECRUIT));
    }

    @Test
    void transferIsMasterOnly() {
        RankTable t = defaults();
        assertTrue(t.canTransfer(MASTER));
        assertFalse(t.canTransfer(OFFICER));
    }

    @Test
    void dailyLimits() {
        RankTable t = defaults();
        assertEquals(5, t.bankItemsLeft(MEMBER, 0));
        assertEquals(2, t.bankItemsLeft(MEMBER, 3));
        assertEquals(0, t.bankItemsLeft(MEMBER, 9));
        assertEquals(0, t.bankItemsLeft(RECRUIT, 0), "no BANK_WITHDRAW");
        assertEquals(0, t.treasuryLeft(OFFICER, 0), "officer lacks TREASURY_WITHDRAW by default");
        t.set(OFFICER, GuildPermission.TREASURY_WITHDRAW, true);
        assertEquals(30_000, t.treasuryLeft(OFFICER, 20_000));
        t.setTreasury(OFFICER, -1);
        assertEquals(Long.MAX_VALUE, t.treasuryLeft(OFFICER, 20_000));
    }

    @Test
    void maskRoundTrip() {
        EnumSet<GuildPermission> s = EnumSet.of(GuildPermission.INVITE, GuildPermission.VIEW_LOGS, GuildPermission.TREASURY_DEPOSIT);
        assertEquals(s, GuildPermission.fromMask(GuildPermission.mask(s)));
        assertEquals(EnumSet.noneOf(GuildPermission.class), GuildPermission.fromMask(0));
    }

    @Test
    void rankOrder() {
        assertTrue(MASTER.above(OFFICER));
        assertEquals(MEMBER, RECRUIT.up());
        assertEquals(null, MASTER.up());
        assertEquals(null, RECRUIT.down());
        assertEquals(GuildRank.OFFICER, GuildRank.parse("officer"));
    }

    @Test
    void bankWithdrawalCountsItemsNotStacks() {
        assertEquals(16, gg.resona.social.guild.GuildBank.withdrawAmount(64, false, 16), "a full stack is cut to the allowance");
        assertEquals(10, gg.resona.social.guild.GuildBank.withdrawAmount(10, false, 16));
        assertEquals(1, gg.resona.social.guild.GuildBank.withdrawAmount(64, true, 16));
        assertEquals(0, gg.resona.social.guild.GuildBank.withdrawAmount(64, false, 0));
        assertEquals(64, gg.resona.social.guild.GuildBank.withdrawAmount(64, false, Integer.MAX_VALUE), "unlimited");
    }
}
