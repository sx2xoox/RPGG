package gg.resona.profile;

/**
 * Per-character vanilla player state persisted in the {@code core.vanilla} section.
 * Inventory is Paper's binary item serialization (base64), which is data-version aware.
 */
public final class VanillaState {
    public String inventory;      // base64 of ItemStack.serializeItemsAsBytes(contents) (41 slots)
    public String world;
    public double x, y, z;
    public float yaw, pitch;
    public int heldSlot;
    public double healthFraction = 1.0;
    public double manaFraction = 1.0;
    public boolean hasLocation;
}
