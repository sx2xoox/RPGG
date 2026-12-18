package gg.resona.social.chat;

import net.kyori.adventure.text.Component;

import java.util.Set;
import java.util.UUID;

/**
 * What the chat thread may know about an online player: an immutable snapshot rebuilt on the main thread every
 * second and on every membership or preference change.
 *
 * @param partyId 0 = no party
 * @param guildId 0 = no guild
 * @param canGuildChat holds the guild chat permission of their rank
 */
public record ChatProfile(UUID uuid, UUID account, String name, boolean hasCharacter, int level, String classId, Component className,
                          Component emblem, Component title, long guildId, String guildName, String guildTag, Component guildRank,
                          boolean canGuildChat, long partyId, boolean partyLeader, UUID world, double x, double z, ChatChannel channel,
                          Set<ChatChannel> hidden, Set<UUID> blocked) {

    public boolean near(ChatProfile o, double radius) {
        if (!world.equals(o.world)) return false;
        double dx = x - o.x;
        double dz = z - o.z;
        return dx * dx + dz * dz <= radius * radius;
    }
}
