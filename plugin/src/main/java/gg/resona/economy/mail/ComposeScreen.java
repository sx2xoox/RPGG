package gg.resona.economy.mail;

import gg.resona.core.economy.Currency;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.economy.MailService;
import gg.resona.economy.common.EconomyText;
import gg.resona.economy.common.Ui;
import gg.resona.profile.PlayerSession;
import gg.resona.ui.menu.Button;
import gg.resona.ui.menu.ClickContext;
import gg.resona.ui.screen.Art;
import gg.resona.ui.screen.Canvas;
import gg.resona.ui.screen.Grid;
import gg.resona.ui.screen.Screen;
import gg.resona.ui.screen.TextInputScreen;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Writing a letter: recipient, gold and message plates (each opens a text input), five attachment wells filled by
 * clicking items in the inventory below (click a well to take an item off), postage summary, send / cancel.
 * Everything is re-validated by {@link MailService#sendPlayerMail} when sent.
 */
final class ComposeScreen extends Screen {

    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9_]{3,16}");
    private static final int ROW_TO = 0;
    private static final int ROW_GOLD = 1;
    private static final int ROW_TEXT = 2;
    private static final int ROW_ITEMS = 3;
    private static final int ROW_SUMMARY = 4;
    private static final int ROW_BUTTONS = 5;
    private static final int PLATE_COL = 2;
    private static final int LABEL_X = Grid.TEXT_LEFT;
    private static final int LABEL_WIDTH = Grid.slotX(PLATE_COL) - Grid.TEXT_LEFT - 4;
    private static final int PLATE_TEXT_X = Grid.slotX(PLATE_COL) + 45;
    private static final int PLATE_TEXT_WIDTH = 84;
    private static final int SEND_COL = 1;
    private static final int CANCEL_COL = 5;

    private final MailService mail;
    private final ComposeState st;

    ComposeScreen(Player viewer, MailService mail, ComposeState state) {
        super(viewer, Frame.INVENTORY);
        this.mail = mail;
        this.st = state;
    }

    private long postage() {
        return mail.postage(st.attachments().size());
    }

    private String problem() {
        return mail.composeProblem(viewer, st);
    }

    /** Drops picks whose slot no longer holds the picked item (moved or used while writing). */
    private void prune() {
        st.attachments().removeIf(p -> {
            ItemStack cur = viewer.getInventory().getItem(p.slot());
            return cur == null || !cur.isSimilar(p.snapshot()) || cur.getAmount() != p.snapshot().getAmount();
        });
        int max = mail.maxItems(st.gold());
        while (st.attachments().size() > max) st.attachments().removeLast();
    }

    // ------------------------------------------------------------------ art

    @Override
    protected void compose(Canvas c) {
        prune();
        header(c, Messages.get("economy.mail.compose.title"), null);
        plate(c, ROW_TO, Messages.get("economy.mail.compose.to"), st.recipient() == null
                ? Messages.get("economy.mail.compose.to_empty")
                : Messages.get("economy.mail.compose.to_value", Text.ph("name", EconomyText.safe(st.recipientName()))));
        plate(c, ROW_GOLD, Messages.get("economy.mail.compose.gold"), st.gold() > 0
                ? Ui.amount(Currency.GOLD, st.gold()) : Messages.get("economy.mail.compose.gold_empty"));
        plate(c, ROW_TEXT, Messages.get("economy.mail.compose.message"), st.message().isEmpty()
                ? Messages.get("economy.mail.compose.message_empty")
                : Messages.get("economy.mail.compose.message_value", Text.ph("text", EconomyText.safe(st.message()))));

        c.text(fonts.body(), Grid.rowTop(ROW_ITEMS), LABEL_X, fit(Messages.get("economy.mail.compose.items",
                Text.ph("count", st.attachments().size()), Text.ph("max", mail.maxItems(st.gold()))), LABEL_WIDTH), Canvas.Align.LEFT);
        for (int i = 0; i < 5; i++) c.glyph(Art.well(ROW_ITEMS), Grid.slotX(PLATE_COL + i));
        c.text(fonts.body(), Grid.rowTop(ROW_ITEMS), Grid.slotX(PLATE_COL + 5) + 4,
                fit(Messages.get("economy.mail.compose.items_hint"), Grid.TEXT_RIGHT - Grid.slotX(PLATE_COL + 5) - 4), Canvas.Align.LEFT);

        long total = st.gold() + postage();
        c.text(fonts.body(), Grid.rowTop(ROW_SUMMARY), Grid.CENTER, fit(Messages.get("economy.mail.compose.summary",
                Text.ph("postage", Ui.amount(Currency.GOLD, postage())), Text.ph("total", Ui.amount(Currency.GOLD, total))),
                Grid.TEXT_WIDTH - 20), Canvas.Align.CENTER);

        boolean ok = problem() == null;
        c.glyph(Art.button(3, ok ? Art.Style.PRIMARY : Art.Style.DISABLED, ROW_BUTTONS), Grid.slotX(SEND_COL));
        c.glyph(Art.button(3, Art.Style.NORMAL, ROW_BUTTONS), Grid.slotX(CANCEL_COL));
        c.text(fonts.body(), Grid.rowTop(ROW_BUTTONS), Grid.slotX(SEND_COL) + 27, fit(Messages.get("economy.mail.compose.send"), 48),
                Canvas.Align.CENTER);
        c.text(fonts.body(), Grid.rowTop(ROW_BUTTONS), Grid.slotX(CANCEL_COL) + 27, fit(Messages.get("economy.ui.cancel"), 48),
                Canvas.Align.CENTER);
    }

    private void plate(Canvas c, int row, Component label, Component value) {
        c.text(fonts.body(), Grid.rowTop(row), LABEL_X, fit(label, LABEL_WIDTH), Canvas.Align.LEFT);
        c.glyph(Art.button(5, Art.Style.NORMAL, row), Grid.slotX(PLATE_COL));
        c.text(fonts.body(), Grid.rowTop(row), PLATE_TEXT_X, fit(value, PLATE_TEXT_WIDTH), Canvas.Align.CENTER);
    }

    // ------------------------------------------------------------------ buttons

    @Override
    protected void render() {
        prune();
        Button to = action(Art.blank(Messages.get("economy.mail.compose.to"), List.of(Ui.line("economy.mail.compose.click_edit"))),
                ctx -> askRecipient());
        spanRow(to, ROW_TO, PLATE_COL, PLATE_COL + 4);
        Button gold = action(Art.blank(Messages.get("economy.mail.compose.gold"), List.of(Ui.line("economy.mail.compose.gold_hint"),
                Ui.line("economy.mail.compose.click_edit"))), ctx -> askGold());
        spanRow(gold, ROW_GOLD, PLATE_COL, PLATE_COL + 4);
        List<Component> msgLore = new ArrayList<>();
        if (!st.message().isEmpty()) {
            for (String line : MailMenu.wrap(st.message(), 26)) msgLore.add(Ui.line("economy.mail.lore.body_line", Text.ph("text", line)));
            msgLore.add(Component.empty());
        }
        msgLore.add(Ui.line("economy.mail.compose.click_edit"));
        Button text = action(Art.blank(Messages.get("economy.mail.compose.message"), msgLore), ctx -> askMessage());
        spanRow(text, ROW_TEXT, PLATE_COL, PLATE_COL + 4);

        for (int i = 0; i < st.attachments().size() && i < 5; i++) {
            ComposeState.Pick pick = st.attachments().get(i);
            ItemStack icon = Ui.display(pick.snapshot(), mail.items(), viewer, List.of(Ui.line("economy.mail.compose.click_remove")));
            set(Grid.slot(ROW_ITEMS, PLATE_COL + i), toggle(icon, ctx -> {
                st.unpick(pick.slot());
                reopen();
            }));
        }

        String why = problem();
        List<Component> sendLore = new ArrayList<>();
        sendLore.add(Ui.line("economy.mail.compose.cost", Text.ph("total", Ui.amount(Currency.GOLD, st.gold() + postage()))));
        if (why != null) sendLore.add(Ui.line("economy.mail.compose.blocked",
                Text.ph("reason", Messages.get("economy.mail.compose.refuse." + why))));
        Button send = action(Art.blank(Messages.get("economy.mail.compose.send"), sendLore), ctx -> {
            if (problem() != null) {
                Messages.send(viewer, "economy.mail.compose.refused", Text.ph("reason",
                        Messages.get("economy.mail.compose.refuse." + problem())));
                new ComposeScreen(viewer, mail, st).show();
                return;
            }
            mail.sendPlayerMail(viewer, st, ok -> {
                if (!viewer.isOnline()) return;
                if (ok) mail.open(viewer, st.back());
                else new ComposeScreen(viewer, mail, st).show();
            });
        });
        spanRow(send, ROW_BUTTONS, SEND_COL, SEND_COL + 2);
        Button cancel = action(Art.blank(Messages.get("economy.ui.cancel"), List.of()), ctx -> mail.open(viewer, st.back()));
        spanRow(cancel, ROW_BUTTONS, CANCEL_COL, CANCEL_COL + 2);
    }

    @Override
    protected void onEscape() {
        mail.open(viewer, st.back());
    }

    @Override
    protected void onPlayerInventoryClick(ClickContext ctx, int slot, ItemStack item) {
        if (ctx.click() != ClickType.LEFT && ctx.click() != ClickType.SHIFT_LEFT) return;
        if (item == null || item.isEmpty()) return;
        if (slot >= 36 && slot <= 39) {
            refuse("equipped");
            return;
        }
        if (st.picked(slot)) {
            st.unpick(slot);
            reopen();
            return;
        }
        if (!mail.items().isTradeable(item)) {
            refuse("untradeable");
            return;
        }
        if (st.attachments().size() >= mail.maxItems(st.gold())) {
            refuse("too_many");
            return;
        }
        st.attachments().add(new ComposeState.Pick(slot, item.clone()));
        sound(org.bukkit.Sound.ITEM_BUNDLE_INSERT, 1.0f);
        reopen();
    }

    private void refuse(String reason) {
        Messages.send(viewer, "economy.mail.compose.refused", Text.ph("reason", Messages.get("economy.mail.compose.refuse." + reason)));
        sound(org.bukkit.Sound.BLOCK_NOTE_BLOCK_BASS, 0.7f);
    }

    // ------------------------------------------------------------------ inputs

    private void askRecipient() {
        TextInputScreen.builder(viewer)
                .title(Messages.get("economy.mail.compose.to_title"))
                .label(Messages.get("economy.mail.compose.to"))
                .prompt(Messages.get("economy.mail.compose.to_prompt"))
                .initial(st.recipientName())
                .coverInventory(false)
                .validator(t -> NAME.matcher(t.strip()).matches() ? null : Messages.get("economy.mail.compose.to_invalid"))
                .onSubmit((p, t) -> {
                    String name = t.strip();
                    mail.findRecipient(name, r -> {
                        if (!viewer.isOnline()) return;
                        if (r == null) {
                            Messages.send(viewer, "economy.mail.compose.to_unknown", Text.ph("name", EconomyText.safe(name)));
                        } else {
                            st.recipient(UUID.fromString(r[0]), r[1]);
                            PlayerSession s = mail.plugin().sessions().active(viewer);
                            if (s != null && s.account().uuid().equals(st.recipient())) {
                                Messages.send(viewer, "economy.mail.compose.refused",
                                        Text.ph("reason", Messages.get("economy.mail.compose.refuse.self")));
                                st.recipient(null, "");
                            }
                        }
                        new ComposeScreen(viewer, mail, st).show();
                    });
                })
                .onCancel(p -> new ComposeScreen(viewer, mail, st).show())
                .build().show();
    }

    private void askGold() {
        PlayerSession s = mail.plugin().sessions().active(viewer);
        if (s == null) return;
        long balance = mail.wallet().balance(s, Currency.GOLD);
        long max = Math.max(0, balance - mail.postage(st.attachments().size()));
        TextInputScreen.builder(viewer)
                .title(Messages.get("economy.mail.compose.gold_title"))
                .label(Messages.get("economy.mail.compose.gold"))
                .prompt(Messages.get("economy.mail.compose.gold_prompt", Text.ph("max", Ui.amount(Currency.GOLD, max))))
                .initial(st.gold() > 0 ? Long.toString(st.gold()) : "")
                .coverInventory(false)
                .validator(t -> {
                    if (t.isBlank()) return null;
                    Long v = EconomyText.parseAmount(t);
                    if (v == null) return Messages.get("economy.input.not_number");
                    if (v < 0 || v > max) return Messages.get("economy.input.range", Text.ph("min", 0), Text.ph("max", max));
                    return null;
                })
                .onSubmit((p, t) -> {
                    Long v = t.isBlank() ? Long.valueOf(0) : EconomyText.parseAmount(t);
                    if (v != null) st.gold(v);
                    new ComposeScreen(viewer, mail, st).show();
                })
                .onCancel(p -> new ComposeScreen(viewer, mail, st).show())
                .build().show();
    }

    private void askMessage() {
        TextInputScreen.builder(viewer)
                .title(Messages.get("economy.mail.compose.message_title"))
                .label(Messages.get("economy.mail.compose.message"))
                .prompt(Messages.get("economy.mail.compose.message_prompt"))
                .initial(st.message())
                .coverInventory(false)
                .onSubmit((p, t) -> {
                    st.message(t);
                    new ComposeScreen(viewer, mail, st).show();
                })
                .onCancel(p -> new ComposeScreen(viewer, mail, st).show())
                .build().show();
    }
}
