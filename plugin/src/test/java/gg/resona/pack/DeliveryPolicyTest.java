package gg.resona.pack;

import gg.resona.pack.delivery.DeliveryPolicy;
import gg.resona.pack.delivery.DeliveryPolicy.Reaction;
import net.kyori.adventure.resource.ResourcePackStatus;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class DeliveryPolicyTest {

    private static void expect(ResourcePackStatus s, boolean enforce, PackState state, Reaction reaction, String reason) {
        DeliveryPolicy.Decision d = DeliveryPolicy.decide(s, enforce);
        assertEquals(state, d.state(), s + " state");
        assertEquals(reaction, d.reaction(), s + " reaction");
        assertEquals(reason, d.reason(), s + " reason");
    }

    @Test
    void strict() {
        expect(ResourcePackStatus.ACCEPTED, true, PackState.ACCEPTED, Reaction.PROGRESS, null);
        expect(ResourcePackStatus.DOWNLOADED, true, PackState.DOWNLOADED, Reaction.PROGRESS, null);
        expect(ResourcePackStatus.SUCCESSFULLY_LOADED, true, PackState.LOADED, Reaction.LOADED, null);
        expect(ResourcePackStatus.DECLINED, true, PackState.DECLINED, Reaction.DISCONNECT, "declined");
        // download failure is soft by default even under strict enforcement (manual install must work)
        expect(ResourcePackStatus.FAILED_DOWNLOAD, true, PackState.FAILED, Reaction.NOTIFY, "failed_download");
        expect(ResourcePackStatus.INVALID_URL, true, PackState.FAILED, Reaction.NOTIFY, "invalid_url");
        assertEquals(Reaction.DISCONNECT,
                DeliveryPolicy.decide(ResourcePackStatus.FAILED_DOWNLOAD, true, false).reaction());
        // a pack the client cannot apply is the server's fault: never disconnect for it
        expect(ResourcePackStatus.FAILED_RELOAD, true, PackState.FAILED, Reaction.NOTIFY, "failed_reload");
        expect(ResourcePackStatus.DISCARDED, true, null, Reaction.IGNORE, null);
    }

    @Test
    void soft() {
        expect(ResourcePackStatus.SUCCESSFULLY_LOADED, false, PackState.LOADED, Reaction.LOADED, null);
        expect(ResourcePackStatus.DECLINED, false, PackState.DECLINED, Reaction.NOTIFY, "declined");
        expect(ResourcePackStatus.FAILED_DOWNLOAD, false, PackState.FAILED, Reaction.NOTIFY, "failed_download");
        expect(ResourcePackStatus.INVALID_URL, false, PackState.FAILED, Reaction.NOTIFY, "invalid_url");
        expect(ResourcePackStatus.FAILED_RELOAD, false, PackState.FAILED, Reaction.NOTIFY, "failed_reload");
        expect(ResourcePackStatus.DISCARDED, false, null, Reaction.IGNORE, null);
    }

    @Test
    void timeout() {
        assertEquals(Reaction.NOTIFY, DeliveryPolicy.timeout(true).reaction());
        assertEquals(Reaction.DISCONNECT, DeliveryPolicy.timeout(true, false).reaction());
        assertEquals(Reaction.NOTIFY, DeliveryPolicy.timeout(false).reaction());
        assertEquals("timeout", DeliveryPolicy.timeout(false).reason());
        assertEquals(PackState.FAILED, DeliveryPolicy.timeout(true).state());
    }

    @Test
    void everyStatusIsHandledAndMapsBothWays() {
        for (ResourcePackStatus s : ResourcePackStatus.values()) {
            DeliveryPolicy.decide(s, true);
            assertEquals(s, DeliveryPolicy.fromBukkit(DeliveryPolicy.toBukkit(s)));
        }
        for (PlayerResourcePackStatusEvent.Status s : PlayerResourcePackStatusEvent.Status.values()) {
            assertEquals(s, DeliveryPolicy.toBukkit(DeliveryPolicy.fromBukkit(s)));
        }
    }

    @Test
    void stateHelpers() {
        assertEquals(true, PackState.PENDING.waiting());
        assertEquals(true, PackState.DOWNLOADED.waiting());
        assertEquals(false, PackState.LOADED.waiting());
        assertEquals(true, PackState.DECLINED.without());
        assertEquals(false, PackState.NONE.without());
        assertNull(DeliveryPolicy.decide(ResourcePackStatus.DISCARDED, true).state());
    }
}
