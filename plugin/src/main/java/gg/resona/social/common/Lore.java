package gg.resona.social.common;

import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;

import java.util.ArrayList;
import java.util.List;

/** Lang helpers for menus: multi-line tooltips and chat lines shown inside a screen. */
public final class Lore {

    private Lore() {
    }

    /** Multi-line tooltip from one lang entry (a YAML list, or lines separated by {@code <newline>}). */
    public static List<Component> lines(String key, TagResolver... r) {
        List<Component> out = new ArrayList<>();
        for (String l : Messages.raw(key).split("<newline>")) out.add(Text.item(l, r));
        return out;
    }

    /**
     * A chat message shown inside a screen (a refusal reason as a note, tooltip or input error): the same lang entry
     * without its leading {@code <prefix>} marker.
     */
    public static Component bare(String key, TagResolver... r) {
        return Text.mm(Messages.raw(key).replace("<prefix>", ""), r);
    }

    /** {@link #bare} styled as an item line. */
    public static Component bareItem(String key, TagResolver... r) {
        return Text.item(Messages.raw(key).replace("<prefix>", ""), r);
    }
}
