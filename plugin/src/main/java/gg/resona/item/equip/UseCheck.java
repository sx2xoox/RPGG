package gg.resona.item.equip;

/** Result of a can-equip check, in priority order. */
public enum UseCheck {
    OK, NO_CHARACTER, NOT_GEAR, BOUND_OTHER, CLASS, LEVEL;

    public boolean ok() {
        return this == OK;
    }

    /** Lang key of the denial message. */
    public String messageKey() {
        return "item.msg.deny_" + name().toLowerCase(java.util.Locale.ROOT);
    }
}
