package gg.resona.client;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Messages of the {@code resona:client} channel; the server half is gg.resona.client.ClientProtocol in plugin/. */
final class Wire {

    static final int VERSION = 1;
    static final int MAP = 0, SKILLS = 1, JOURNAL = 2, HUB = 3;

    record Packet(byte[] data) implements CustomPacketPayload {
        static final Type<Packet> TYPE = new Type<>(Identifier.fromNamespaceAndPath("resona", "client"));
        static final StreamCodec<FriendlyByteBuf, Packet> CODEC = CustomPacketPayload.codec(
                (p, buf) -> buf.writeBytes(p.data), buf -> {
                    byte[] b = new byte[buf.readableBytes()];
                    buf.readBytes(b);
                    return new Packet(b);
                });

        @Override
        public Type<Packet> type() {
            return TYPE;
        }
    }

    record Dot(String icon, int x, int z, UUID entity) {
    }

    interface Handler {
        void welcome();

        void map(boolean visible, boolean armed, List<Dot> dots);
    }

    private interface Body {
        void write(DataOutputStream out) throws IOException;
    }

    private Wire() {
    }

    static boolean available() {
        return ClientPlayNetworking.canSend(Packet.TYPE);
    }

    private static void send(Body body) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try {
            body.write(new DataOutputStream(bytes));
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
        ClientPlayNetworking.send(new Packet(bytes.toByteArray()));
    }

    static void hello(String mod, List<String> keys) {
        send(out -> {
            out.writeByte(0);
            out.writeByte(VERSION);
            out.writeUTF(mod);
            for (String k : keys) out.writeUTF(k);
        });
    }

    static void open(int target) {
        send(out -> {
            out.writeByte(1);
            out.writeByte(target);
        });
    }

    static void cast(int slot) {
        send(out -> {
            out.writeByte(2);
            out.writeByte(slot);
        });
    }

    static void assign(int topSlot, int barSlot) {
        send(out -> {
            out.writeByte(3);
            out.writeByte(topSlot);
            out.writeByte(barSlot);
        });
    }

    static void read(byte[] data, Handler h) {
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(data))) {
            switch (in.readUnsignedByte()) {
                case 0 -> h.welcome();
                case 1 -> {
                    boolean visible = in.readBoolean(), armed = in.readBoolean();
                    int n = in.readUnsignedShort();
                    List<Dot> dots = new ArrayList<>(Math.min(n, 256));
                    for (int i = 0; i < n; i++) {
                        String icon = in.readUTF();
                        int x = in.readInt(), z = in.readInt();
                        dots.add(new Dot(icon, x, z, in.readBoolean() ? new UUID(in.readLong(), in.readLong()) : null));
                    }
                    h.map(visible, armed, dots);
                }
                default -> {
                }
            }
        } catch (IOException ignored) {
            // a newer server: skip what this version does not know
        }
    }
}
