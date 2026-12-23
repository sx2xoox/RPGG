package gg.resona.client;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.UUID;

/**
 * Messages of the {@value #CHANNEL} channel shared with client-mod (gg.resona.client.Wire there; docs/modules/client.md).
 * The first byte is the message id. Change {@link #VERSION} when a message changes shape.
 */
final class ClientProtocol {

    static final String CHANNEL = "resona:client";
    static final int VERSION = 1;

    // client to server
    static final int HELLO = 0, OPEN = 1, CAST = 2, ASSIGN = 3;
    // server to client
    static final int WELCOME = 0, MAP = 1;

    /** Screens a key can open, in wire order. */
    enum Target {MAP, SKILLS, JOURNAL, HUB}

    sealed interface Message permits Hello, Open, Cast, Assign {
    }

    record Hello(int version, String mod, String[] keys) implements Message {
    }

    record Open(Target target) implements Message {
    }

    record Cast(int slot) implements Message {
    }

    record Assign(int topSlot, int barSlot) implements Message {
    }

    /** An icon of the minimap; {@code entity} lets the client follow a player it can see. */
    record Dot(String icon, int x, int z, UUID entity) {
    }

    private ClientProtocol() {
    }

    /** Null for anything malformed or unknown. */
    static Message read(byte[] data) {
        if (data.length == 0 || data.length > 512) return null;
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(data))) {
            switch (in.readUnsignedByte()) {
                case HELLO -> {
                    int version = in.readUnsignedByte();
                    String mod = in.readUTF();
                    String[] keys = new String[ClientLinks.SKILLS];
                    for (int i = 0; i < keys.length; i++) keys[i] = in.readUTF();
                    return new Hello(version, mod, keys);
                }
                case OPEN -> {
                    int t = in.readUnsignedByte();
                    return t < Target.values().length ? new Open(Target.values()[t]) : null;
                }
                case CAST -> {
                    int slot = in.readUnsignedByte();
                    return slot < ClientLinks.SKILLS ? new Cast(slot) : null;
                }
                case ASSIGN -> {
                    int top = in.readUnsignedByte(), bar = in.readUnsignedByte();
                    return bar < ClientLinks.SKILLS ? new Assign(top, bar) : null;
                }
                default -> {
                    return null;
                }
            }
        } catch (IOException e) {
            return null;
        }
    }

    static byte[] welcome() {
        return new byte[]{WELCOME, VERSION};
    }

    /** @param armed a class weapon is held, so the skill keys work and win over vanilla actions on the same key */
    static byte[] map(boolean visible, boolean armed, List<Dot> dots) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(bytes)) {
            out.writeByte(MAP);
            out.writeBoolean(visible);
            out.writeBoolean(armed);
            out.writeShort(dots.size());
            for (Dot d : dots) {
                out.writeUTF(d.icon());
                out.writeInt(d.x());
                out.writeInt(d.z());
                out.writeBoolean(d.entity() != null);
                if (d.entity() != null) {
                    out.writeLong(d.entity().getMostSignificantBits());
                    out.writeLong(d.entity().getLeastSignificantBits());
                }
            }
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
        return bytes.toByteArray();
    }
}
