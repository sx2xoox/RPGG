package gg.resona.economy.mail;

import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * A player mail being written. Attachments are references to inventory slots plus a snapshot; the items stay in the
 * inventory until the mail is sent, when every snapshot is re-checked against the slot.
 */
public final class ComposeState {

    /** An attached inventory slot and what it held when picked. */
    public record Pick(int slot, ItemStack snapshot) {
    }

    private UUID recipient;
    private String recipientName = "";
    private long gold;
    private String message = "";
    private final List<Pick> attachments = new ArrayList<>();
    /** Where the mailbox returns to after composing (the hub), null = nowhere. */
    private Runnable back;

    public Runnable back() {
        return back;
    }

    public ComposeState back(Runnable back) {
        this.back = back;
        return this;
    }

    public UUID recipient() {
        return recipient;
    }

    public String recipientName() {
        return recipientName;
    }

    public void recipient(UUID uuid, String name) {
        this.recipient = uuid;
        this.recipientName = name == null ? "" : name;
    }

    public long gold() {
        return gold;
    }

    public void gold(long gold) {
        this.gold = Math.max(0, gold);
    }

    public String message() {
        return message;
    }

    public void message(String message) {
        this.message = message == null ? "" : message.strip();
    }

    public List<Pick> attachments() {
        return attachments;
    }

    public boolean picked(int slot) {
        return attachments.stream().anyMatch(p -> p.slot() == slot);
    }

    public void unpick(int slot) {
        attachments.removeIf(p -> p.slot() == slot);
    }
}
