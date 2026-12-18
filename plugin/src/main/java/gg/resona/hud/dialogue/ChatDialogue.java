package gg.resona.hud.dialogue;

import gg.resona.core.text.Messages;
import gg.resona.core.text.Palette;
import gg.resona.core.text.Text;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import org.bukkit.entity.Player;

import java.time.Duration;
import java.util.List;

/**
 * The dialogue as chat lines (docs/modules/hud_dialogue.md §12.1): players without the resource pack, or with
 * {@code dialogue.mode: chat}. Answers are clickable (one use, 120 s, tied to the scene generation so an old line
 * does nothing); the number keys and F work as in the box.
 */
final class ChatDialogue {

    private static final ClickCallback.Options ONCE = ClickCallback.Options.builder().uses(1).lifetime(Duration.ofSeconds(120)).build();

    private ChatDialogue() {
    }

    /** Prints the whole scene: header, text, card, answers. */
    static void show(Player p, DialogueSession s, HudDialogueService svc) {
        Scene sc = s.scene;
        Component header = sc.place() == null
                ? Messages.get("hud.dialogue.chat.header", Text.ph("name", sc.speaker()))
                : Messages.get("hud.dialogue.chat.header_place", Text.ph("name", sc.speaker()), Text.ph("place", sc.place()));
        p.sendMessage(header);
        if (!Text.plain(sc.text()).isBlank()) p.sendMessage(sc.text().colorIfAbsent(Palette.TEXT));
        Scene.Card c = sc.card();
        if (c != null) {
            p.sendMessage(c.title().colorIfAbsent(Palette.PRIMARY));
            if (c.objective() != null) p.sendMessage(c.objective().colorIfAbsent(Palette.TEXT));
            if (c.reward() != null) p.sendMessage(c.reward().colorIfAbsent(Palette.TEXT));
        }
        answers(p, s, svc);
    }

    /** The answer line of the visible choice page (or the continue / close button). */
    static void answers(Player p, DialogueSession s, HudDialogueService svc) {
        int gen = s.generation;
        DialogueFlow f = s.flow;
        Component out = Component.empty();
        if (f.choices() == 0) {
            String key = f.hasNext() ? "hud.dialogue.chat.next" : "hud.dialogue.chat.close";
            out = out.append(Messages.get(key).clickEvent(ClickEvent.callback(a -> {
                if (a instanceof Player pl) svc.chatNext(pl, gen);
            }, ONCE)));
            p.sendMessage(out);
            return;
        }
        List<Integer> rows = f.rows();
        for (int i = 0; i < rows.size(); i++) {
            int e = rows.get(i);
            int row = i;
            Component label;
            Component hover = null;
            boolean locked = false;
            if (e == DialogueFlow.ROW_MORE) {
                label = Messages.get("npc.dialogue.more", Text.ph("count", f.remainingAfterPage()));
            } else if (e == DialogueFlow.ROW_PREV) {
                label = Messages.get("hud.dialogue.prev");
            } else {
                Scene.Choice ch = s.scene.choices().get(e);
                locked = ch.locked();
                label = locked ? Messages.get("hud.dialogue.locked", Text.ph("label", Text.plain(ch.label()))) : ch.label();
                if (ch.description() != null) hover = ch.description();
                else if (!ch.tooltip().isEmpty()) hover = Component.join(net.kyori.adventure.text.JoinConfiguration.newlines(), ch.tooltip());
            }
            Component btn = Messages.get(locked ? "hud.dialogue.chat.choice_locked" : "hud.dialogue.chat.choice",
                    Text.ph("number", i + 1), Text.ph("label", label));
            if (!locked) btn = btn.clickEvent(ClickEvent.callback(a -> {
                if (a instanceof Player pl) svc.chatPick(pl, gen, row);
            }, ONCE));
            if (hover != null) btn = btn.hoverEvent(HoverEvent.showText(hover.colorIfAbsent(Palette.MUTED)));
            if (i > 0) out = out.append(Component.text("   "));
            out = out.append(btn);
        }
        p.sendMessage(out);
        p.sendMessage(Messages.get("hud.dialogue.chat.hint"));
    }
}
