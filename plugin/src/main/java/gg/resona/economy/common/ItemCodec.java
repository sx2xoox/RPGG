package gg.resona.economy.common;

import org.bukkit.inventory.ItemStack;

import java.util.Base64;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Item stack ⇄ bytes for the economy tables (bank, mail, market) and buyback data. Uses Paper's versioned NBT
 * format ({@link ItemStack#serializeAsBytes()}), so stored items are upgraded by the server's data fixers after a
 * Minecraft update. Encode and decode on the main thread.
 */
public final class ItemCodec {

    private static Logger log = Logger.getLogger("Resona");

    private ItemCodec() {
    }

    public static void logger(Logger l) {
        log = l;
    }

    public static byte[] encode(ItemStack stack) {
        if (stack == null || stack.isEmpty()) throw new IllegalArgumentException("cannot store an empty stack");
        return stack.serializeAsBytes();
    }

    /** Decoded stack, or null (logged) when the bytes are unreadable. */
    public static ItemStack decode(byte[] bytes, String what) {
        if (bytes == null || bytes.length == 0) return null;
        try {
            ItemStack s = ItemStack.deserializeBytes(bytes);
            return s == null || s.isEmpty() ? null : s;
        } catch (RuntimeException e) {
            log.log(Level.SEVERE, "Unreadable stored item (" + what + "), base64=" + Base64.getEncoder().encodeToString(bytes), e);
            return null;
        }
    }

    public static String toBase64(ItemStack stack) {
        return Base64.getEncoder().encodeToString(encode(stack));
    }

    public static ItemStack fromBase64(String b64, String what) {
        if (b64 == null || b64.isEmpty()) return null;
        try {
            return decode(Base64.getDecoder().decode(b64), what);
        } catch (IllegalArgumentException e) {
            log.severe("Invalid base64 for stored item (" + what + ")");
            return null;
        }
    }
}
