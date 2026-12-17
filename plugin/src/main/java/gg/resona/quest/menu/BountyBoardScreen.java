package gg.resona.quest.menu;

import gg.resona.core.economy.Currency;
import gg.resona.core.economy.WalletService;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.profile.PlayerSession;
import gg.resona.quest.data.ActiveQuest;
import gg.resona.quest.data.BountyBoard;
import gg.resona.quest.model.QuestDef;
import gg.resona.quest.model.QuestType;
import gg.resona.quest.runtime.Boards;
import gg.resona.quest.runtime.QuestEngine;
import gg.resona.quest.runtime.QuestText;
import gg.resona.ui.screen.Art;
import gg.resona.ui.screen.Canvas;
import gg.resona.ui.screen.Grid;
import gg.resona.ui.screen.Screen;
import gg.resona.ui.screen.text.TextLayout;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The bounty board (의뢰 게시판): three daily or three weekly offers, one bar each (click: take it, or hand it in
 * when finished), a bar for a finished bounty left from the last period, the reset countdown and the daily reroll.
 * Bottom bar: back, daily tab (col 6), weekly tab (col 8).
 */
public final class BountyBoardScreen extends Screen {

    /** Opens boards with the services they need. */
    public record Factory(QuestEngine engine, QuestText text, QuestScenes scenes) {
        public void open(Player p, QuestType kind, @Nullable Runnable back) {
            PlayerSession s = engine.session(p);
            if (s == null) {
                p.sendMessage(Messages.get("quest.msg.no_character"));
                return;
            }
            new BountyBoardScreen(p, this, kind, back).show();
        }
    }

    private static final int OFFER_ROWS = 3;
    private static final int INFO_ROW = 3;
    private static final int REROLL_ROW = 4;
    private static final int NAV_ROW = 5;
    private static final int DAILY_COL = 6;
    private static final int WEEKLY_COL = 8;
    private static final int LABEL_X = Grid.slotX(1) + 3;
    private static final int VALUE_RIGHT = Grid.slotX(9) - 4;

    private final Factory f;
    private final QuestType kind;
    private final @Nullable Runnable back;
    private final List<QuestDef> offers;
    private final @Nullable QuestDef carried;

    private BountyBoardScreen(Player viewer, Factory f, QuestType kind, @Nullable Runnable back) {
        super(viewer, Frame.INVENTORY);
        this.f = f;
        this.kind = kind;
        this.back = back;
        PlayerSession s = f.engine().session(viewer);
        this.offers = s == null ? List.of() : f.engine().boards().offers(s, kind);
        List<QuestDef> old = s == null ? List.of() : f.engine().boards().carried(s);
        QuestDef ready = null;
        for (QuestDef d : old) if (s != null && f.engine().ready(s, d.id())) ready = d;
        this.carried = ready;
    }

    private @Nullable PlayerSession session() {
        return f.engine().session(viewer);
    }

    private Component heading() {
        return Messages.get(kind == QuestType.WEEKLY_BOUNTY ? "quest.board.title_weekly" : "quest.board.title_daily");
    }

    private Component status(PlayerSession s, QuestDef d) {
        Boards.Offer o = f.engine().boards().offer(s, d);
        return switch (o) {
            case OPEN -> Messages.get("quest.board.status.open");
            case DONE -> Messages.get("quest.board.status.done");
            case READY -> Messages.get("quest.board.status.ready");
            case ACTIVE -> {
                ActiveQuest a = f.engine().active(s, d.id());
                int pct = a == null ? 0 : (int) Math.floor(gg.resona.quest.logic.Progression.fraction(d, a) * 100);
                yield Messages.get("quest.board.status.active", Text.ph("percent", pct));
            }
        };
    }

    @Override
    protected void compose(Canvas c) {
        header(c, heading(), null);
        PlayerSession s = session();
        if (s == null) return;
        for (int r = 0; r < OFFER_ROWS; r++) {
            c.glyph(Art.option(r), Art.OPTION_X);
            if (r >= offers.size()) {
                c.text(fonts.body(), Grid.rowTop(r), LABEL_X, fit(Messages.get("quest.board.empty"), VALUE_RIGHT - LABEL_X), Canvas.Align.LEFT);
                continue;
            }
            QuestDef d = offers.get(r);
            bar(c, r, f.text().plainTitle(d), status(s, d));
        }
        c.glyph(Art.option(INFO_ROW), Art.OPTION_X);
        long now = System.currentTimeMillis();
        if (carried != null) {
            bar(c, INFO_ROW, Messages.get("quest.board.carried", Text.ph("title", f.text().plainTitle(carried))),
                    Messages.get("quest.board.status.ready"));
        } else {
            long left = f.engine().boards().nextReset(kind, now) - now;
            WalletService w = f.engine().deps().wallet();
            long tokens = w == null ? 0 : w.balance(s, Currency.BOUNTY_TOKEN);
            bar(c, INFO_ROW, Messages.get("quest.board.reset_in", Text.ph("time", Formats.duration(left / 1000))),
                    Messages.get("quest.board.tokens", Text.ph("amount", Formats.integer(tokens))));
        }
        c.glyph(Art.option(REROLL_ROW), Art.OPTION_X);
        if (kind == QuestType.DAILY_BOUNTY) {
            boolean can = f.engine().boards().canReroll(s);
            Component value = can ? Messages.get("quest.board.reroll_cost", Text.ph("amount", Formats.integer(f.engine().config().rerollCost(s.level()))))
                    : Messages.get("quest.board.reroll_used");
            bar(c, REROLL_ROW, Messages.get(can ? "quest.board.reroll" : "quest.board.reroll_off"), value);
        } else {
            bar(c, REROLL_ROW, Messages.get("quest.board.weekly_note"), null);
        }
        c.glyph(Art.navbar(NAV_ROW), Art.OPTION_X);
        c.glyph(Art.seat(NAV_ROW, false), Grid.slotX(0));
        c.text(fonts.body(), Grid.rowTop(NAV_ROW), Grid.slotX(1) + 4, Messages.get(back != null ? "ui.screen.back" : "ui.screen.close"),
                Canvas.Align.LEFT, Grid.slotX(DAILY_COL) - Grid.slotX(1) - 8);
        c.glyph(Art.seat(NAV_ROW, kind == QuestType.DAILY_BOUNTY), Grid.slotX(DAILY_COL));
        c.glyph(Art.seat(NAV_ROW, kind == QuestType.WEEKLY_BOUNTY), Grid.slotX(WEEKLY_COL));
    }

    private void bar(Canvas c, int row, Component label, @Nullable Component value) {
        int valueW = 0;
        if (value != null) {
            TextLayout.Line v = fit(value, 64);
            valueW = v.width() + 6;
            c.text(fonts.body(), Grid.rowTop(row), VALUE_RIGHT, v, Canvas.Align.RIGHT);
        }
        c.text(fonts.body(), Grid.rowTop(row), LABEL_X, fit(label, VALUE_RIGHT - LABEL_X - valueW), Canvas.Align.LEFT);
    }

    @Override
    protected void render() {
        PlayerSession s = session();
        if (s == null) return;
        for (int r = 0; r < Math.min(OFFER_ROWS, offers.size()); r++) {
            QuestDef d = offers.get(r);
            List<Component> lore = lore(s, d);
            Component name = f.text().name(d);
            Boards.Offer o = f.engine().boards().offer(s, d);
            var icon = QuestUi.questIcon(d, name, lore, o == Boards.Offer.READY);
            if (o == Boards.Offer.OPEN || o == Boards.Offer.READY) {
                set(Grid.slot(r, 0), action(icon, ctx -> pick(d)));
                spanRow(action(Art.blank(name, lore), ctx -> pick(d)), r, 1, 8);
            } else {
                set(Grid.slot(r, 0), gg.resona.ui.menu.Button.display(icon));
                spanRow(gg.resona.ui.menu.Button.display(Art.blank(name, lore)), r, 1, 8);
            }
        }
        if (carried != null) {
            List<Component> lore = lore(s, carried);
            Component name = f.text().name(carried);
            set(Grid.slot(INFO_ROW, 0), action(QuestUi.questIcon(carried, name, lore, true), ctx -> pick(carried)));
            spanRow(action(Art.blank(name, lore), ctx -> pick(carried)), INFO_ROW, 1, 8);
        } else {
            var schedule = f.engine().config().schedule();
            List<Component> lore = QuestUi.lines("quest.board.reset_lore",
                    Text.ph("time", String.format(java.util.Locale.ROOT, "%02d:%02d", schedule.time().getHour(), schedule.time().getMinute())),
                    Text.ph("day", Messages.get("quest.board.day." + schedule.weeklyDay().name().toLowerCase(java.util.Locale.ROOT))));
            Component name = Messages.get("quest.board.reset_name");
            set(Grid.slot(INFO_ROW, 0), gg.resona.ui.menu.Button.display(QuestUi.icon("currency/bounty_token_medium", Material.NAME_TAG, name, lore)));
            spanRow(gg.resona.ui.menu.Button.display(Art.blank(name, lore)), INFO_ROW, 1, 8);
        }
        if (kind == QuestType.DAILY_BOUNTY && f.engine().boards().canReroll(s)) {
            Component name = Messages.get("quest.board.reroll");
            List<Component> lore = QuestUi.lines("quest.board.reroll_lore",
                    Text.ph("amount", Formats.integer(f.engine().config().rerollCost(s.level()))));
            set(Grid.slot(REROLL_ROW, 0), action(QuestUi.icon(QuestUi.REROLL, Material.COMPASS, name, lore), ctx -> reroll()));
            spanRow(action(Art.blank(name, lore), ctx -> reroll()), REROLL_ROW, 1, 8);
        }
        Component backName = Messages.get(back != null ? "ui.screen.back" : "ui.screen.close");
        set(Grid.slot(NAV_ROW, 0), action(Art.icon(back != null ? "gui/back" : "gui/close", backName, List.of()), ctx -> leave()));
        spanRow(action(Art.blank(backName, List.of()), ctx -> leave()), NAV_ROW, 1, DAILY_COL - 1);
        set(Grid.slot(NAV_ROW, DAILY_COL), tab(QuestType.DAILY_BOUNTY, QuestUi.DAILY, Material.PAPER, "quest.board.tab_daily"));
        set(Grid.slot(NAV_ROW, WEEKLY_COL), tab(QuestType.WEEKLY_BOUNTY, QuestUi.WEEKLY, Material.MAP, "quest.board.tab_weekly"));
    }

    private gg.resona.ui.menu.Button tab(QuestType k, String model, Material carrier, String key) {
        var icon = QuestUi.icon(model, carrier, Messages.get(key), List.of(), k == kind);
        if (k == kind) return gg.resona.ui.menu.Button.display(icon);
        return action(icon, ctx -> f.open(viewer, k, back));
    }

    private List<Component> lore(PlayerSession s, QuestDef d) {
        List<Component> lore = new ArrayList<>();
        if (!d.summary().isBlank()) lore.addAll(QuestText.wrapLore(List.of(d.summary()), "quest.lore.text", 170));
        lore.add(Component.empty());
        lore.addAll(f.text().objectives(d, f.engine().active(s, d.id())));
        List<Component> rewards = f.text().rewards(s, d, f.engine().active(s, d.id()), true);
        if (!rewards.isEmpty()) {
            lore.add(Component.empty());
            lore.add(Messages.get("quest.lore.rewards"));
            lore.addAll(rewards);
        }
        lore.add(Component.empty());
        lore.add(switch (f.engine().boards().offer(s, d)) {
            case OPEN -> Messages.get("quest.board.hint.accept");
            case READY -> Messages.get("quest.board.hint.claim");
            case ACTIVE -> Messages.get("quest.board.hint.active");
            case DONE -> Messages.get("quest.board.hint.done");
        });
        return lore;
    }

    private void pick(QuestDef d) {
        PlayerSession s = session();
        if (s == null) return;
        Boards.Offer o = f.engine().boards().offer(s, d);
        if (o == Boards.Offer.OPEN) {
            QuestEngine.AcceptResult r = f.engine().accept(s, d, false);
            if (!r.ok()) viewer.sendMessage(f.text().accept(r, d));
            sound(org.bukkit.Sound.UI_BUTTON_CLICK, 1.2f);
        } else if (o == Boards.Offer.READY) {
            if (!d.rewards().choice().isEmpty()) {
                f.scenes().chooseReward(viewer, d, f.engine().config().boardNpc());
                return;
            }
            QuestEngine.TurnInResult r = f.engine().turnIn(s, d.id(), null, null);
            if (!r.ok()) viewer.sendMessage(f.text().turnIn(r, d));
        }
        f.open(viewer, kind, back);
    }

    private void reroll() {
        PlayerSession s = session();
        if (s == null) return;
        Boards.RerollResult r = f.engine().boards().reroll(s, kind);
        viewer.sendMessage(Messages.get("quest.board.reroll_result." + r.name().toLowerCase(java.util.Locale.ROOT),
                Text.ph("amount", Formats.integer(f.engine().config().rerollCost(s.level())))));
        if (r == Boards.RerollResult.OK) sound(org.bukkit.Sound.ITEM_BOOK_PAGE_TURN, 1.0f);
        f.open(viewer, kind, back);
    }

    private void leave() {
        if (back != null) back.run();
        else closeQuietly();
    }

    @Override
    protected void onEscape() {
        if (back != null) back.run();
    }

    /** Board data for admin output. */
    public static String describe(BountyBoard b) {
        return "period=" + b.period + " offers=" + b.offers + " taken=" + b.taken + " done=" + b.done + " rerolls=" + b.rerolls;
    }
}
