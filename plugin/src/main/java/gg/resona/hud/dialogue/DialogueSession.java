package gg.resona.hud.dialogue;

import gg.resona.ui.screen.text.TextLayout;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;

/** One player's open HUD dialogue. Main thread only, except {@link #heldChat} (filled by the async chat event). */
final class DialogueSession {

    final UUID player;
    /** Chat lines instead of the box (no resource pack or {@code dialogue.mode: chat}). */
    final boolean chat;
    final boolean holdChat;
    final boolean mouseHints;
    final boolean tickSound;
    final DialogueFlow.Timing timing;
    final long openedAt;

    Scene scene;
    DialogueFlow flow;
    /** Text pages of the scene, then (when the scene has a card) one card page. */
    List<List<TextLayout.Line>> pages = List.of();
    boolean cardPage;
    /** Bumped on every scene change; late clicks of chat callbacks compare it. */
    int generation;

    // ---- anchor
    UUID anchorEntity;
    Location anchor;

    // ---- hotbar
    int origSlot = -1;
    int park = -1;
    SlotInput slots;

    // ---- pause (a feature screen opened from the scene)
    boolean paused;
    int pausedIdle;

    // ---- pick dispatch
    boolean inPick;
    boolean replaced;
    boolean closeAfterPick;
    String closeReason;

    // ---- rendering
    long viewSig = Long.MIN_VALUE;
    Component sent;
    long sentAt = Long.MIN_VALUE / 2;

    // ---- chat hold
    final ConcurrentLinkedQueue<Component> heldChat = new ConcurrentLinkedQueue<>();
    final AtomicInteger heldCount = new AtomicInteger();
    final AtomicInteger dropped = new AtomicInteger();

    boolean closed;

    DialogueSession(UUID player, boolean chat, boolean holdChat, boolean mouseHints, boolean tickSound,
                    DialogueFlow.Timing timing, long openedAt) {
        this.player = player;
        this.chat = chat;
        this.holdChat = holdChat && !chat;
        this.mouseHints = mouseHints;
        this.tickSound = tickSound;
        this.timing = timing;
        this.openedAt = openedAt;
    }

    /** The flow's view of the pages (card page has no typing). */
    DialogueFlow.Text text() {
        List<List<TextLayout.Line>> ps = new ArrayList<>(pages);
        int textPages = cardPage ? ps.size() - 1 : ps.size();
        return new DialogueFlow.Text() {
            @Override
            public int pages() {
                return ps.size();
            }

            @Override
            public int length(int page) {
                return page >= textPages ? 0 : DialoguePages.length(ps.get(page));
            }

            @Override
            public int codePointAt(int page, int index) {
                return page >= textPages ? -1 : DialoguePages.codePointAt(ps.get(page), index);
            }
        };
    }

    /** True while the current page is the quest card. */
    boolean onCard() {
        return cardPage && flow != null && flow.page() == pages.size() - 1;
    }
}
