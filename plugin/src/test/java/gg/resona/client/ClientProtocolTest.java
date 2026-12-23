package gg.resona.client;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ClientProtocolTest {

    private static byte[] hello(String... keys) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(b);
        out.writeByte(ClientProtocol.HELLO);
        out.writeByte(ClientProtocol.VERSION);
        out.writeUTF("1.0.0");
        for (String k : keys) out.writeUTF(k);
        return b.toByteArray();
    }

    @Test
    void readsWhatTheModSends() throws IOException {
        var h = assertInstanceOf(ClientProtocol.Hello.class, ClientProtocol.read(hello("R", "Z", "X", "C", "V")));
        assertArrayEquals(new String[]{"R", "Z", "X", "C", "V"}, h.keys());
        assertEquals(new ClientProtocol.Open(ClientProtocol.Target.SKILLS), ClientProtocol.read(new byte[]{1, 1}));
        assertEquals(new ClientProtocol.Cast(4), ClientProtocol.read(new byte[]{2, 4}));
        assertEquals(new ClientProtocol.Assign(10, 2), ClientProtocol.read(new byte[]{3, 10, 2}));
    }

    @Test
    void ignoresAnythingMalformed() throws IOException {
        for (byte[] bad : new byte[][]{{}, {9}, {1}, {1, 4}, {2}, {2, 5}, {2, -1}, {3, 1}, {3, 1, 5}, {0, 1, 0}, new byte[4000]})
            assertNull(ClientProtocol.read(bad));
        assertNull(ClientProtocol.read(hello("R", "Z")));
    }

    @Test
    void onlyKnownKeyNamesReachTheMenus() {
        UUID id = UUID.randomUUID();
        ClientLinks.put(id, new String[]{"R", "<red>x", "", "M4", "10"});
        assertArrayEquals(new String[]{"R", ClientLinks.OTHER, ClientLinks.OTHER, "M4", ClientLinks.OTHER}, ClientLinks.skillKeys(id));
        ClientLinks.remove(id);
        assertNull(ClientLinks.skillKeys(id));
    }

    @Test
    void mapMessageCarriesEveryDot() throws IOException {
        UUID e = UUID.randomUUID();
        var in = new DataInputStream(new ByteArrayInputStream(ClientProtocol.map(true, false, List.of(
                new ClientProtocol.Dot("town", -5, 7, null), new ClientProtocol.Dot("marker_party", 1, 2, e)))));
        assertEquals(ClientProtocol.MAP, in.readByte());
        assertTrue(in.readBoolean());
        assertFalse(in.readBoolean());
        assertEquals(2, in.readShort());
        assertEquals("town", in.readUTF());
        assertEquals(-5, in.readInt());
        assertEquals(7, in.readInt());
        assertFalse(in.readBoolean());
        assertEquals("marker_party", in.readUTF());
        in.skipBytes(8);
        assertTrue(in.readBoolean());
        assertEquals(e, new UUID(in.readLong(), in.readLong()));
        assertEquals(0, in.available());
    }

    /** Both halves live in one repository: version, icons and key art must match. */
    @Test
    void modAndPackMatch() throws IOException {
        Path root = Path.of("..").toRealPath();
        String wire = Files.readString(root.resolve("client-mod/src/main/java/gg/resona/client/Wire.java"));
        assertTrue(wire.contains("VERSION = " + ClientProtocol.VERSION + ";"));
        Path icons = root.resolve("client-mod/src/main/resources/assets/resona_client/textures/map");
        for (String i : List.of("frame", "self", "town", "waystone", "waystone_off", "lair", "lair_off", "landmark", "unknown", "rift", "secret"))
            assertTrue(Files.exists(icons.resolve(i + ".png")), i);
        for (gg.resona.hud.MarkerKind k : gg.resona.hud.MarkerKind.values())
            assertTrue(Files.exists(icons.resolve("marker_" + k.id() + ".png")), k.id());
        String glyphs = Files.readString(root.resolve("resourcepack/glyphs/hud.yml"));
        for (String k : ClientLinks.LABELS)
            assertTrue(glyphs.contains("hud.skill.key_" + k.toLowerCase(Locale.ROOT) + ":"), k);
    }
}
