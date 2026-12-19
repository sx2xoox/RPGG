package gg.resona.economy.mail;

import gg.resona.core.economy.Currency;
import gg.resona.core.text.Glyphs;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Palette;
import gg.resona.core.text.Text;
import gg.resona.economy.MailService;
import gg.resona.economy.common.EconomyText;
import gg.resona.economy.common.ItemCodec;
import gg.resona.economy.common.Ui;
import gg.resona.economy.mail.MailRepository.Attachment;
import gg.resona.economy.mail.MailRepository.Kind;
import gg.resona.economy.mail.MailRepository.Mail;
import gg.resona.item.ItemService;
import gg.resona.ui.menu.Button;
import gg.resona.ui.menu.IconState;
import gg.resona.ui.menu.ClickContext;
import gg.resona.ui.menu.Menu;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Mailbox ({@code menu.bg.mail}, ART §14.2): five letters per page, one per row. Row r: {@code 9r} wax seal (sender,
 * unread state), {@code 9r+1} letter (subject and text), {@code 9r+2} engraving, {@code 9r+3..9r+7} attachments (the
 * currency first), {@code 9r+8} claim seat (claims the letter, or deletes it once empty). 45 close, 47 claim all,
 * 48/50 pages, 49 mailbox summary, 53 write a letter.
 */
public final class MailMenu extends Menu {

    static final int PER_PAGE = 5;
    static final int CLOSE = 45;
    static final int CLAIM_ALL = 47;
    static final int PREV = 48;
    static final int INFO = 49;
    static final int NEXT = 50;
    static final int COMPOSE = 53;
    private static final int BODY_WRAP = 26;

    private final MailService mail;
    private final ItemService items;
    private List<Mail> mails;
    private int page;
    /** Decoded attachments by attachment id (decoding is not free; the list changes only on reload). */
    private final Map<Long, ItemStack> decoded = new HashMap<>();

    /** Reopens the screen this window came from (the hub); null = slot 45 closes. Survives a compose round trip. */
    private final Runnable back;

    public MailMenu(Player viewer, MailService mail, List<Mail> mails, int page) {
        this(viewer, mail, mails, page, null);
    }

    public MailMenu(Player viewer, MailService mail, List<Mail> mails, int page, Runnable back) {
        super(viewer, 6);
        this.mail = mail;
        this.items = mail.items();
        this.mails = List.copyOf(mails);
        this.page = Math.max(0, page);
        this.back = back;
    }

    /** Replaces the list (after a reload) and redraws. */
    public void update(List<Mail> fresh) {
        this.mails = List.copyOf(fresh);
        decoded.keySet().retainAll(fresh.stream().flatMap(m -> m.attachments().stream()).map(Attachment::id).toList());
        refresh();
    }

    @Override
    protected Component title() {
        Component text = Messages.get("economy.mail.title");
        return Glyphs.has("menu.bg.mail") ? Menu.title("menu.bg.mail", text) : text.colorIfAbsent(Palette.DARK);
    }

    private int pages() {
        return Math.max(1, (mails.size() + PER_PAGE - 1) / PER_PAGE);
    }

    @Override
    protected void render() {
        page = Math.min(page, pages() - 1);
        int from = page * PER_PAGE;
        for (int r = 0; r < PER_PAGE && from + r < mails.size(); r++) renderRow(r, mails.get(from + r));
        renderBar();
    }

    // ------------------------------------------------------------------ rows

    private Component sender(Mail m) {
        if (m.kind() == Kind.PLAYER) return Messages.get("economy.mail.from_player", Text.ph("name", EconomyText.safe(m.senderName())));
        return m.senderName() == null || m.senderName().isEmpty() ? Messages.get("economy.mail.sender.system") : Text.mm(m.senderName());
    }

    private Component subject(Mail m) {
        if (m.kind() == Kind.PLAYER) return Messages.get("economy.mail.player_subject", Text.ph("name", EconomyText.safe(m.senderName())));
        return m.subject() == null || m.subject().isEmpty() ? Messages.get("economy.mail.no_subject") : Text.mm(m.subject());
    }

    private List<Component> body(Mail m) {
        List<Component> out = new ArrayList<>();
        String b = m.body() == null ? "" : m.body();
        if (b.isBlank()) return out;
        if (m.kind() == Kind.PLAYER) {
            for (String line : wrap(b, BODY_WRAP)) out.add(Ui.line("economy.mail.lore.body_line", Text.ph("text", line)));
        } else {
            for (String line : b.replace("<newline>", "\n").replace("<br>", "\n").split("\n")) {
                out.add(Text.noItalic(Text.mm(line)));
            }
        }
        return out;
    }

    static List<String> wrap(String text, int width) {
        List<String> out = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : text.strip().split("\\s+")) {
            while (word.length() > width) {
                if (!line.isEmpty()) {
                    out.add(line.toString());
                    line.setLength(0);
                }
                out.add(word.substring(0, width));
                word = word.substring(width);
            }
            if (line.length() + (line.isEmpty() ? 0 : 1) + word.length() > width) {
                out.add(line.toString());
                line.setLength(0);
            }
            if (!line.isEmpty()) line.append(' ');
            line.append(word);
        }
        if (!line.isEmpty()) out.add(line.toString());
        return out;
    }

    private List<Component> meta(Mail m) {
        long now = System.currentTimeMillis();
        List<Component> lore = new ArrayList<>();
        lore.add(Ui.line("economy.mail.lore.kind", Text.ph("kind", Messages.get("economy.mail.kind." + m.kind().name().toLowerCase(java.util.Locale.ROOT)))));
        lore.add(Ui.line("economy.mail.lore.received", Text.ph("ago", EconomyText.span(now - m.deliverAt()))));
        lore.add(Ui.line(m.expiresAt() - now < 3L * 86_400_000L ? "economy.mail.lore.expires_soon" : "economy.mail.lore.expires",
                Text.ph("left", EconomyText.span(m.expiresAt() - now))));
        return lore;
    }

    private void renderRow(int r, Mail m) {
        int base = r * 9;
        boolean unread = m.unread();
        List<Component> sealLore = meta(m);
        sealLore.add(Component.empty());
        sealLore.add(Ui.line(unread ? "economy.mail.lore.unread" : "economy.mail.lore.read"));
        ItemStack seal = Ui.icon(unread ? "gui/mail/seal" : "gui/mail/seal_open", unread ? Material.RED_CANDLE : Material.CANDLE,
                sender(m), sealLore, unread);
        set(base, Button.of(seal, ctx -> markRead(m)));

        List<Component> letterLore = new ArrayList<>(body(m));
        if (!letterLore.isEmpty()) letterLore.add(Component.empty());
        letterLore.addAll(meta(m));
        if (unread) {
            letterLore.add(Component.empty());
            letterLore.add(Ui.line("economy.mail.lore.click_read"));
        }
        ItemStack letter = Ui.icon(unread ? "gui/mail/letter" : "gui/mail/letter_open", unread ? Material.WRITABLE_BOOK : Material.BOOK,
                subject(m), letterLore);
        set(base + 1, Button.of(letter, ctx -> markRead(m)));

        int cell = base + 3;
        if (m.hasCurrency()) {
            List<Component> lore = List.of(Ui.line("economy.mail.lore.click_take"));
            ItemStack pile = Ui.currencyPile(m.currency(), Ui.amount(m.currency(), m.amount()), lore);
            set(cell++, Button.of(pile, ctx -> claim(ctx, List.of(MailService.Target.currency(m.id())))));
        }
        for (Attachment a : m.attachments()) {
            if (cell > base + 7) break;
            ItemStack real = decoded.computeIfAbsent(a.id(), id -> {
                ItemStack it = ItemCodec.decode(a.item(), "mail attachment " + id);
                return it == null ? ItemStack.empty() : it;
            });
            if (real.isEmpty()) {
                set(cell++, Button.display(Ui.icon("gui/info", Material.BARRIER, Ui.line("economy.mail.broken"), List.of())));
                continue;
            }
            ItemStack icon = Ui.display(real, items, viewer, List.of(Ui.line("economy.mail.lore.click_take")));
            icon.setAmount(Math.max(1, Math.min(real.getAmount(), real.getMaxStackSize())));
            set(cell++, Button.of(icon, ctx -> claim(ctx, List.of(MailService.Target.item(m.id(), a.id())))));
        }

        if (m.hasContent()) {
            int n = m.attachments().size() + (m.hasCurrency() ? 1 : 0);
            ItemStack take = Ui.icon("gui/mail/claim", Material.HOPPER, Ui.line("economy.mail.claim.name"),
                    List.of(Ui.line("economy.mail.claim.lore", Text.ph("count", n))));
            set(base + 8, Button.of(take, ctx -> claim(ctx, List.of(MailService.Target.all(m.id())))));
        } else {
            ItemStack del = Ui.icon("gui/mail/discard", Material.FLINT_AND_STEEL, Ui.line("economy.mail.delete.name"),
                    List.of(Ui.line("economy.mail.delete.lore")));
            set(base + 8, Button.of(del, ctx -> {
                if (!plain(ctx) || mail.busy(viewer)) return;
                mail.delete(viewer, m.id(), this::reload);
            }));
        }
    }

    // ------------------------------------------------------------------ bar

    private void renderBar() {
        set(CLOSE, Ui.closeOrBack(viewer, back));

        int claimable = 0;
        int unread = 0;
        for (Mail m : mails) {
            if (m.hasContent()) claimable++;
            if (m.unread()) unread++;
        }
        if (claimable > 0) {
            ItemStack all = Ui.icon("gui/mail/claim_all", Material.CHEST, Ui.line("economy.mail.claim_all.name"),
                    Ui.lines("economy.mail.claim_all.lore", Text.ph("count", claimable)), true);
            set(CLAIM_ALL, Button.of(all, ctx -> {
                List<MailService.Target> t = new ArrayList<>();
                for (Mail m : mails) if (m.hasContent()) t.add(MailService.Target.all(m.id()));
                claim(ctx, t);
            }));
        } else {
            // the seat stays explained: a grey "claim all" instead of an empty well (ART §17.1, §17.3)
            set(CLAIM_ALL, Button.display(IconState.dim(Ui.icon("gui/mail/claim_all", Material.CHEST,
                    Ui.line("economy.mail.claim_all.none_name"), List.of(Ui.line("economy.mail.claim_all.none_lore"))))));
        }
        int pages = pages();
        if (page > 0) {
            set(PREV, Button.of(Ui.icon("gui/arrow_prev", Material.ARROW, Ui.line("economy.ui.prev"), List.of()), ctx -> {
                page--;
                refresh();
            }));
        }
        if (page + 1 < pages) {
            set(NEXT, Button.of(Ui.icon("gui/arrow_next", Material.ARROW, Ui.line("economy.ui.next"), List.of()), ctx -> {
                page++;
                refresh();
            }));
        }
        List<Component> info = new ArrayList<>(Ui.lines("economy.mail.info.lore", Text.ph("total", mails.size()), Text.ph("unread", unread),
                Text.ph("claimable", claimable), Text.ph("days", mail.config().mail().expireDays())));
        if (mails.size() >= mail.config().mail().listLimit()) info.add(Ui.line("economy.mail.info.limit"));
        set(INFO, Button.display(Ui.icon("gui/feature/mail", Material.BOOK,
                Ui.line("economy.mail.info.name", Text.ph("page", page + 1), Text.ph("pages", pages)), info)));
        if (mails.isEmpty()) {
            set(22, Button.display(Ui.icon("gui/slot_empty", Material.PAPER, Ui.line("economy.mail.empty.name"),
                    List.of(Ui.line("economy.mail.empty.lore")))));
        }
        ItemStack write = Ui.icon("gui/mail/compose", Material.FEATHER, Ui.line("economy.mail.compose.name"),
                Ui.lines("economy.mail.compose.lore", Text.ph("postage", Ui.amount(Currency.GOLD, mail.postage(0))),
                        Text.ph("per", Ui.amount(Currency.GOLD, mail.config().mail().postagePerAttachment())),
                        Text.ph("max", mail.config().mail().maxAttachments())));
        set(COMPOSE, Button.of(write, ctx -> {
            if (plain(ctx)) new ComposeScreen(viewer, mail, new ComposeState().back(back)).show();
        }));
    }

    // ------------------------------------------------------------------ actions

    private static boolean plain(ClickContext ctx) {
        ClickType c = ctx.click();
        return c == ClickType.LEFT || c == ClickType.SHIFT_LEFT || c == ClickType.RIGHT || c == ClickType.SHIFT_RIGHT;
    }

    private void markRead(Mail m) {
        if (!m.unread() || mail.busy(viewer)) return;
        mail.markRead(viewer, m.id(), this::reload);
    }

    private void claim(ClickContext ctx, List<MailService.Target> targets) {
        if (!plain(ctx) || mail.busy(viewer)) return;
        mail.claim(viewer, mails, targets, this::reload);
    }

    private void reload() {
        mail.reload(viewer, this);
    }
}
