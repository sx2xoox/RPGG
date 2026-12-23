package gg.resona.hud.render;

import gg.resona.hud.Toast;
import gg.resona.hud.layout.Sig;

/**
 * Snapshot of everything the bottom HUD line shows, refilled in place every frame (no allocation in the steady
 * state). {@link #signature} decides whether the line must be rebuilt; it hashes values at display precision
 * (whole points, bar pixels, cooldown steps), so sub-pixel changes never cause a resend.
 */
public final class BottomState {

    public static final int SLOTS = 5;
    public static final int MAX_STATUS = 16;
    public static final int MAX_TOASTS = 3;

    public enum SlotMode { EMPTY, IDLE, READY_FLASH, COOLDOWN, NO_MANA, LOCKED, ACTIVE }

    public static final class Slot {
        public String skillId;
        public String name = "";
        public SlotMode mode = SlotMode.EMPTY;
        /** Sweep step 0..8 (cooldown or cast progress). */
        public int step;
        /** Seconds label ("" = none). */
        public String label = "";
        /** Number key that casts this slot (1–5; 6 only when the stance selection could not park). */
        public int key = 1;
        /** Label of the client mod's own key for this slot, or null: then {@link #key} is shown. */
        public String keyName;
        /** Silenced/stunned: the whole bar is dimmed. */
        public boolean silenced;
    }

    public static final class Status {
        public String id;
        public String icon;
        public String nameKey;
        public boolean harmful;
        public int stacks;
        public boolean flash;
        public int seconds;
    }

    /** False: nothing is drawn (no character, spectator, suppressed). */
    public boolean visible;
    public long hp, hpMax, mp, mpMax, shield;
    public double hpFrac, hpTrailFrac, shieldFrac, mpFrac, mpTrailFrac;
    public boolean lowHp, pulse, lowMp;
    public boolean stance;
    public final Slot[] slots = new Slot[SLOTS];
    public int statusCount;
    public final Status[] status = new Status[MAX_STATUS];
    /** Notifications drawn in the action bar (row 0 = lowest = newest); 0 when they go to the top lines. */
    public int toastCount;
    public final Toast[] toasts = new Toast[MAX_TOASTS];
    /** Identity of each shown notification (stack sequence number + payload version). */
    public final long[] toastIds = new long[MAX_TOASTS];
    /** Bar interior width in pixels (quantises the fractions in the signature). */
    public int barSpan = 65;

    public BottomState() {
        for (int i = 0; i < SLOTS; i++) {
            slots[i] = new Slot();
            slots[i].key = i + 1;
        }
        for (int i = 0; i < MAX_STATUS; i++) status[i] = new Status();
    }

    private int px(double frac) {
        return (int) Math.round(Math.clamp(frac, 0, 1) * barSpan);
    }

    public long signature(Sig sig) {
        sig.reset().add(visible);
        if (!visible) return sig.value();
        sig.add(hp).add(hpMax).add(mp).add(mpMax).add(shield)
                .add(px(hpFrac)).add(px(hpTrailFrac)).add(px(shieldFrac)).add(px(mpFrac)).add(px(mpTrailFrac))
                .add(lowHp).add(lowHp && pulse).add(lowMp).add(stance);
        if (stance) {
            for (Slot s : slots) {
                sig.add(s.skillId).add(s.mode.ordinal()).add(s.step).add(s.label).add(s.silenced).add(s.key).add(s.keyName);
            }
        }
        sig.add(statusCount);
        for (int i = 0; i < statusCount; i++) {
            Status s = status[i];
            sig.add(s.icon).add(s.harmful).add(s.stacks).add(s.flash);
        }
        sig.add(toastCount);
        for (int i = 0; i < toastCount; i++) sig.add(toastIds[i]);
        return sig.value();
    }
}
