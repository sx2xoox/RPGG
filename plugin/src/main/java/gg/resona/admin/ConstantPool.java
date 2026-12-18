package gg.resona.admin;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Minimal class-file reader: returns the {@code CONSTANT_Utf8} entries of a class's constant pool (string literals,
 * names, descriptors). Used by the reference scanner to find glyph and item-model names written in code. Pure.
 */
public final class ConstantPool {

    private static final int MAGIC = 0xCAFEBABE;

    private ConstantPool() {
    }

    /** UTF-8 constants of the class read from {@code in} (not closed). Throws on a malformed class file. */
    public static List<String> utf8(InputStream in) throws IOException {
        DataInputStream d = new DataInputStream(in);
        if (d.readInt() != MAGIC) throw new IOException("not a class file");
        d.readUnsignedShort(); // minor
        d.readUnsignedShort(); // major
        int count = d.readUnsignedShort();
        List<String> out = new ArrayList<>();
        for (int i = 1; i < count; i++) {
            int tag = d.readUnsignedByte();
            switch (tag) {
                case 1 -> out.add(d.readUTF());
                case 3, 4 -> d.skipNBytes(4);
                case 5, 6 -> {
                    d.skipNBytes(8);
                    i++; // long and double take two slots
                }
                case 7, 8, 16, 19, 20 -> d.skipNBytes(2);
                case 9, 10, 11, 12, 17, 18 -> d.skipNBytes(4);
                case 15 -> d.skipNBytes(3);
                default -> throw new IOException("unknown constant pool tag " + tag + " at " + i);
            }
        }
        return out;
    }
}
