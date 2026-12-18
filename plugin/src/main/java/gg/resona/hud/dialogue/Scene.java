package gg.resona.hud.dialogue;

import gg.resona.core.text.Glyphs;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.npc.model.NpcDef;
import gg.resona.npc.runtime.NpcPortraits;
import gg.resona.ui.screen.Art;
import gg.resona.ui.screen.ChoiceScreen;
import gg.resona.ui.screen.DialogueScreen;
import gg.resona.ui.screen.Screen;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * One thing an NPC says, independent of how it is shown: the HUD dialogue box ({@link HudDialogueService}), chat lines
 * without the resource pack, or the chest {@link DialogueScreen} as the fallback ({@link #toScreen}). Immutable; build
 * with {@link #builder()} and show with {@link HudDialogues#present}.
 */
public final class Scene {

    /**
     * A player response.
     *
     * @param tooltip     lines for the chest screen's tooltip
     * @param description one line under the box while this choice is highlighted (lock reason, quest tip), or null
     * @param locked      shown greyed out; confirming it only plays a deny note (the chest screen still calls onPick)
     * @param danger      label drawn in the error colour (destructive confirm)
     * @param icon        icon on the chest screen (null = option bullet)
     */
    public record Choice(Component label, List<Component> tooltip, @Nullable Component description, boolean locked,
                         boolean danger, @Nullable ItemStack icon, Consumer<Player> onPick) {
        public Choice {
            Objects.requireNonNull(label, "label");
            Objects.requireNonNull(onPick, "onPick");
            tooltip = tooltip == null ? List.of() : List.copyOf(tooltip);
        }

        public static Choice of(Component label, Consumer<Player> onPick) {
            return new Choice(label, List.of(), null, false, false, null, onPick);
        }

        /** A choice with a tooltip; its first line is the HUD description. */
        public static Choice of(Component label, List<Component> tooltip, Consumer<Player> onPick) {
            return new Choice(label, tooltip, tooltip == null || tooltip.isEmpty() ? null : tooltip.getFirst(), false, false, null, onPick);
        }

        public Choice withDanger(boolean d) {
            return new Choice(label, tooltip, description, locked, d, icon, onPick);
        }

        public Choice withLocked(boolean l) {
            return new Choice(label, tooltip, description, l, danger, icon, onPick);
        }

        public Choice withDescription(@Nullable Component d) {
            return new Choice(label, tooltip, d, locked, danger, icon, onPick);
        }

        public Choice withIcon(@Nullable ItemStack i) {
            return new Choice(label, tooltip, description, locked, danger, i, onPick);
        }
    }

    /** The quest card page (§6.6): kind marker id ({@code main|side|daily|bounty}), title, objective, reward. */
    public record Card(String kind, Component title, @Nullable Component objective, @Nullable Component reward) {
    }

    private final Component speaker;
    private final @Nullable Component place;
    private final @Nullable String portrait;
    private final @Nullable String hudPortrait;
    private final Component text;
    private final List<Choice> choices;
    private final @Nullable Card card;
    private final @Nullable Consumer<Player> onNext;
    private final @Nullable Consumer<Player> onClose;
    private final @Nullable Consumer<Player> onResume;
    private final @Nullable Consumer<Player> onRefuse;
    private final @Nullable Object owner;
    private final @Nullable UUID anchorEntity;
    private final @Nullable Location anchor;
    private final boolean face;
    private final int initial;

    private Scene(Builder b) {
        this.speaker = b.speaker == null ? Component.empty() : b.speaker;
        this.place = b.place;
        this.portrait = b.portrait;
        this.hudPortrait = b.hudPortrait;
        this.text = b.text == null ? Component.empty() : b.text;
        this.choices = List.copyOf(b.choices);
        this.card = b.card;
        this.onNext = b.onNext;
        this.onClose = b.onClose;
        this.onResume = b.onResume;
        this.onRefuse = b.onRefuse;
        this.owner = b.owner;
        this.anchorEntity = b.anchorEntity;
        this.anchor = b.anchor == null ? null : b.anchor.clone();
        this.face = b.face;
        this.initial = Math.max(0, b.initial);
    }

    public static Builder builder() {
        return new Builder();
    }

    public Component speaker() {
        return speaker;
    }

    public @Nullable Component place() {
        return place;
    }

    /** Portrait id of the chest screen ({@code screen.portrait.<id>}). */
    public @Nullable String portrait() {
        return portrait;
    }

    /** Portrait id whose {@code screen.portrait.<id>@dlg} glyph exists, or null (no-portrait layout). */
    public @Nullable String hudPortrait() {
        return hudPortrait;
    }

    public Component text() {
        return text;
    }

    public List<Choice> choices() {
        return choices;
    }

    public @Nullable Card card() {
        return card;
    }

    public @Nullable Consumer<Player> onNext() {
        return onNext;
    }

    public @Nullable Consumer<Player> onClose() {
        return onClose;
    }

    public @Nullable Consumer<Player> onResume() {
        return onResume;
    }

    public @Nullable Consumer<Player> onRefuse() {
        return onRefuse;
    }

    public @Nullable Object owner() {
        return owner;
    }

    public @Nullable UUID anchorEntity() {
        return anchorEntity;
    }

    public @Nullable Location anchor() {
        return anchor == null ? null : anchor.clone();
    }

    public boolean face() {
        return face;
    }

    public int initial() {
        return initial;
    }

    /** True when both scenes say the same thing (a redraw of the same node: no typewriter again). */
    boolean sameContent(Scene o) {
        return o != null && Text.plain(text).equals(Text.plain(o.text)) && Text.plain(speaker).equals(Text.plain(o.speaker))
                && choices.size() == o.choices.size() && Objects.equals(card == null ? null : Text.plain(card.title()),
                o.card == null ? null : Text.plain(o.card.title()));
    }

    // ------------------------------------------------------------------ chest-screen fallback

    /** The same scene as the chest dialogue screen (HUD off, {@code dialogue.mode: screen}, or the HUD art missing). */
    public DialogueScreen toScreen(Player p) {
        DialogueScreen.Builder b = DialogueScreen.builder(p).frame(Screen.Frame.INVENTORY).speaker(speaker);
        if (place != null) b.role(place);
        if (portrait != null) b.portrait(portrait);
        Component body = text;
        if (card != null) {
            body = body.append(Component.newline()).append(Component.newline()).append(card.title());
            if (card.objective() != null) body = body.append(Component.newline()).append(card.objective());
            if (card.reward() != null) body = body.append(Component.newline()).append(card.reward());
        }
        b.text(body);
        if (choices.isEmpty() && onNext != null) {
            Consumer<Player> next = onNext;
            b.response(DialogueScreen.Response.of(Messages.get("ui.screen.dialogue.continue"), next::accept));
        } else if (choices.size() <= DialogueScreen.MAX_RESPONSES) {
            for (Choice c : choices) b.response(response(c));
        } else {
            for (Choice c : choices.subList(0, DialogueScreen.MAX_RESPONSES - 1)) b.response(response(c));
            List<Choice> rest = choices.subList(DialogueScreen.MAX_RESPONSES - 1, choices.size());
            b.response(DialogueScreen.Response.of(Messages.get("npc.dialogue.more", Text.ph("count", rest.size())),
                    pl -> more(pl, rest)));
        }
        if (onClose != null) b.onClose(onClose);
        return b.build();
    }

    private void more(Player p, List<Choice> rest) {
        List<ChoiceScreen.Option> opts = new ArrayList<>(rest.size());
        for (Choice c : rest) {
            ItemStack icon = c.icon() != null ? c.icon() : Art.icon(c.locked() ? "gui/slot_locked" : Art.OPTION_MODEL, c.label(), c.tooltip());
            opts.add(new ChoiceScreen.Option(icon, c.label(), null, c.tooltip(), c.onPick()));
        }
        new ChoiceScreen(p, Screen.Frame.INVENTORY, speaker, Messages.get("npc.dialogue.more_intro"), opts,
                pl -> toScreen(pl).show()).page(0).show();
    }

    private static DialogueScreen.Response response(Choice c) {
        ItemStack icon = c.icon();
        if (icon == null && c.locked()) icon = Art.icon("gui/slot_locked", c.label(), c.tooltip());
        return new DialogueScreen.Response(c.label(), c.tooltip(), icon, c.onPick());
    }

    // ------------------------------------------------------------------ builder

    public static final class Builder {
        private Component speaker;
        private Component place;
        private String portrait;
        private String hudPortrait;
        private Component text;
        private final List<Choice> choices = new ArrayList<>();
        private Card card;
        private Consumer<Player> onNext;
        private Consumer<Player> onClose;
        private Consumer<Player> onResume;
        private Consumer<Player> onRefuse;
        private Object owner;
        private UUID anchorEntity;
        private Location anchor;
        private boolean face;
        private int initial;

        Builder() {
        }

        public Builder speaker(Component name) {
            this.speaker = name;
            return this;
        }

        /** Small text in the name tab (role, place). */
        public Builder place(@Nullable Component p) {
            this.place = p;
            return this;
        }

        /** A portrait id ({@code screen.portrait.<id>}); the HUD uses its {@code @dlg} variant when the pack has it. */
        public Builder portrait(@Nullable String id) {
            this.portrait = id;
            this.hudPortrait = id != null && Glyphs.has(DialogueGlyphs.portrait(id)) ? id : null;
            return this;
        }

        /** The portrait of an NPC with an expression (null = narration). */
        public Builder portrait(@Nullable NpcDef npc, @Nullable String mood) {
            this.portrait = NpcPortraits.resolve(npc, mood);
            String hud = NpcPortraits.resolve(npc, mood, id -> Glyphs.has(DialogueGlyphs.portrait(id)));
            this.hudPortrait = Glyphs.has(DialogueGlyphs.portrait(hud)) ? hud : null;
            return this;
        }

        public Builder text(Component t) {
            this.text = t;
            return this;
        }

        public Builder choice(Choice c) {
            choices.add(Objects.requireNonNull(c));
            return this;
        }

        public Builder choices(List<Choice> cs) {
            for (Choice c : cs) choice(c);
            return this;
        }

        public Builder card(@Nullable Card c) {
            this.card = c;
            return this;
        }

        /** The scene continues when its last page is confirmed and it has no choices. */
        public Builder onNext(@Nullable Consumer<Player> n) {
            this.onNext = n;
            return this;
        }

        /** The player left (Shift, timeout, damage, distance, closed the last page …); not called after a pick. */
        public Builder onClose(@Nullable Consumer<Player> c) {
            this.onClose = c;
            return this;
        }

        /** A feature screen opened from this scene closed without calling back: redraw or let the box close. */
        public Builder onResume(@Nullable Consumer<Player> r) {
            this.onResume = r;
            return this;
        }

        /** The HUD refused to open (combat, another screen open …). */
        public Builder onRefuse(@Nullable Consumer<Player> r) {
            this.onRefuse = r;
            return this;
        }

        /** Whoever drives the scene; {@link HudDialogueService#closeOwned} closes only its own box. */
        public Builder owner(@Nullable Object o) {
            this.owner = o;
            return this;
        }

        /** The NPC entity the conversation is about: distance checks and the camera turn. */
        public Builder anchor(@Nullable Entity e, boolean faceIt) {
            this.anchorEntity = e == null ? null : e.getUniqueId();
            this.anchor = e == null ? null : e.getLocation();
            this.face = e != null && faceIt;
            return this;
        }

        /** A fixed anchor point (no camera turn). */
        public Builder anchor(@Nullable Location l) {
            this.anchor = l;
            return this;
        }

        /** First highlighted choice (index; a confirm dialog starts on "cancel"). */
        public Builder initial(int index) {
            this.initial = index;
            return this;
        }

        public Scene build() {
            return new Scene(this);
        }
    }
}
