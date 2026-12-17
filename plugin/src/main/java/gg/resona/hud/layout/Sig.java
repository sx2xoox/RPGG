package gg.resona.hud.layout;

/**
 * 64-bit FNV-1a style state signature used for change detection: a HUD line is rebuilt and sent only when the
 * signature of its inputs differs from the last one sent. Allocation-free; reuse one instance per line.
 */
public final class Sig {

    private static final long OFFSET = 0xcbf29ce484222325L;
    private static final long PRIME = 0x100000001b3L;
    private long h = OFFSET;

    public Sig reset() {
        h = OFFSET;
        return this;
    }

    public Sig add(long v) {
        for (int i = 0; i < 8; i++) {
            h ^= (v >>> (i * 8)) & 0xff;
            h *= PRIME;
        }
        return this;
    }

    public Sig add(int v) {
        for (int i = 0; i < 4; i++) {
            h ^= (v >>> (i * 8)) & 0xff;
            h *= PRIME;
        }
        return this;
    }

    public Sig add(boolean v) {
        h ^= v ? 1 : 2;
        h *= PRIME;
        return this;
    }

    /** Strings hash by content; null differs from "". */
    public Sig add(CharSequence s) {
        if (s == null) return add(-1);
        add(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            h ^= c & 0xff;
            h *= PRIME;
            h ^= c >>> 8;
            h *= PRIME;
        }
        return this;
    }

    /** Any object by its {@code hashCode} (use for immutable values such as Components). */
    public Sig addHash(Object o) {
        return add(o == null ? 0x9e3779b9 : o.hashCode());
    }

    public long value() {
        return h;
    }
}
