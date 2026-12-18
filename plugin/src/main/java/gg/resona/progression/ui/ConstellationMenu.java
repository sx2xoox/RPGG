package gg.resona.progression.ui;

import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.profile.PlayerSession;
import gg.resona.progression.Progression;
import gg.resona.progression.paragon.BoardDef;
import gg.resona.progression.paragon.Keystone;
import gg.resona.progression.paragon.NodeDef;
import gg.resona.progression.paragon.NodeKind;
import gg.resona.progression.paragon.ParagonService;
import gg.resona.stat.Stat;
import gg.resona.ui.menu.Button;
import gg.resona.ui.menu.ClickContext;
import gg.resona.ui.screen.Art;
import gg.resona.ui.screen.ConfirmScreen;
import gg.resona.ui.screen.Screen;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Constellation board (공명 성좌): a 9×5 viewport over the board grid, panned with the arrow buttons (shift: to the
 * edge). Left click spends a point on a node, right click refunds one rank for gold. The bottom row switches boards,
 * shows the board summary and resets the board.
 */
public final class ConstellationMenu extends ProgressionMenu {

    private static final int VIEW_W = 9;
    private static final int VIEW_H = 5;

    private int boardIndex;
    private int ox;
    private int oy;

    public ConstellationMenu(Player viewer, Progression pg, @Nullable String board, @Nullable Runnable back) {
        super(viewer, pg, "menu.bg.constellation", back);
        List<BoardDef> boards = pg.paragon().boards();
        for (int i = 0; i < boards.size(); i++) if (boards.get(i).id().equals(board)) boardIndex = i;
        center();
    }

    private @Nullable BoardDef board() {
        List<BoardDef> boards = pg.paragon().boards();
        if (boards.isEmpty()) return null;
        boardIndex = Math.floorMod(boardIndex, boards.size());
        return boards.get(boardIndex);
    }

    private void center() {
        BoardDef b = board();
        if (b == null) return;
        NodeDef start = b.start();
        ox = start == null ? 0 : start.x() - VIEW_W / 2;
        oy = start == null ? 0 : start.y() - VIEW_H / 2;
        clampView(b);
    }

    private void clampView(BoardDef b) {
        ox = Math.clamp(ox, 0, Math.max(0, b.width() - VIEW_W));
        oy = Math.clamp(oy, 0, Math.max(0, b.height() - VIEW_H));
    }

    @Override
    protected Component heading() {
        BoardDef b = board();
        return Messages.get("progression.paragon.menu.title", Text.ph("board", b == null ? Component.empty() : Text.mm(b.name())));
    }

    @Override
    protected void render(PlayerSession s) {
        BoardDef b = board();
        backButton();
        if (b == null) {
            set(22, Button.display(Ui.icon("gui/info", Material.PAPER, Messages.item("progression.paragon.menu.no_boards"), List.of())));
            return;
        }
        clampView(b);
        ParagonService ps = pg.paragon();
        Map<String, Integer> alloc = ps.allocation(s, b.id());
        boolean unlocked = ps.unlocked(s, b);
        int points = ps.points(s);
        for (int vy = 0; vy < VIEW_H; vy++) {
            for (int vx = 0; vx < VIEW_W; vx++) {
                NodeDef n = b.at(ox + vx, oy + vy);
                if (n == null) continue;
                int rank = n.kind() == NodeKind.START ? 1 : alloc.getOrDefault(n.id(), 0);
                boolean reachable = unlocked && (n.kind() == NodeKind.START || rank > 0 || b.graph().touchesLit(alloc, n.id()));
                Button btn = node(s, b, n, rank, reachable, unlocked, points);
                links(btn.icon(), b, n, alloc, unlocked && points > 0);
                set(vy, vx, btn);
            }
        }
        navigation(s, b, unlocked, points);
    }

    /** Grid steps N, E, S, W: the order of {@code custom_model_data.strings[1..4]} the node models read. */
    private static final int[][] DIRS = {{0, -1}, {1, 0}, {0, 1}, {-1, 0}};

    /**
     * Marks which links the node draws (docs/modules/progression.md 7.3): strings[1..4] = N, E, S, W, each
     * {@code lit} (both ends lit), {@code open} (one end lit, the other can take a point now), {@code dim} (any
     * other link) or empty (no neighbour). Index 0 stays empty: it is the {@code dim} UI-state slot of other icons.
     * Links to neighbours outside the 9×5 view are drawn too, so a path visibly continues past the edge.
     */
    private static void links(org.bukkit.inventory.ItemStack icon, BoardDef b, NodeDef n, Map<String, Integer> alloc, boolean canSpend) {
        if (icon == null || icon.getType() != Material.PAPER) return; // vanilla fallback icon: no pack model to read it
        List<String> strings = new ArrayList<>(5);
        strings.add("");
        boolean litHere = lit(n, alloc);
        boolean any = false;
        for (int[] d : DIRS) {
            NodeDef m = b.at(n.x() + d[0], n.y() + d[1]);
            String state = "";
            if (m != null) {
                any = true;
                boolean litThere = lit(m, alloc);
                state = litHere && litThere ? "lit" : (litHere || litThere) && canSpend ? "open" : "dim";
            }
            strings.add(state);
        }
        if (!any) return;
        icon.setData(io.papermc.paper.datacomponent.DataComponentTypes.CUSTOM_MODEL_DATA,
                io.papermc.paper.datacomponent.item.CustomModelData.customModelData().addStrings(strings).build());
    }

    private static boolean lit(NodeDef n, Map<String, Integer> alloc) {
        return n.kind() == NodeKind.START || alloc.getOrDefault(n.id(), 0) > 0;
    }

    private Button node(PlayerSession s, BoardDef b, NodeDef n, int rank, boolean reachable, boolean unlocked, int points) {
        String state = n.kind() == NodeKind.START ? "lit" : rank > 0 ? "lit" : reachable && points > 0 ? "open" : "dim";
        String model = "gui/constellation/" + n.kind().id() + "_" + state;
        List<Component> lore = new ArrayList<>();
        lore.add(Messages.item("progression.paragon.node.kind." + n.kind().id()));
        if (n.allocatable()) lore.add(Messages.item("progression.paragon.node.rank", Text.ph("rank", rank), Text.ph("max", n.ranks())));
        if (!n.stats().isEmpty()) {
            lore.add(Component.empty());
            lore.add(Messages.item(n.ranks() > 1 ? "progression.paragon.node.per_rank" : "progression.paragon.node.bonus"));
            lore.addAll(Ui.stats(n.stats(), 1));
            if (n.ranks() > 1 && rank > 0) {
                lore.add(Messages.item("progression.paragon.node.current"));
                lore.addAll(Ui.stats(n.stats(), rank));
            }
        }
        if (n.keystone() != null) {
            lore.add(Component.empty());
            for (Component c : keystoneText(n)) lore.add(c);
        }
        if (!n.description().isEmpty()) {
            lore.add(Component.empty());
            lore.addAll(Ui.content(n.description(), "muted"));
        }
        lore.add(Component.empty());
        if (n.kind() == NodeKind.START) {
            lore.add(Messages.item("progression.paragon.node.start"));
        } else if (!unlocked) {
            lore.add(Messages.item("progression.paragon.node.board_locked", Text.ph("level", b.unlock())));
        } else {
            if (rank < n.ranks()) {
                lore.add(Messages.item(reachable ? (points > 0 ? "progression.paragon.node.hint_allocate" : "progression.paragon.node.hint_no_points")
                        : "progression.paragon.node.hint_unreachable"));
            }
            if (rank > 0) {
                lore.add(Messages.item("progression.paragon.node.hint_refund", Text.ph("cost", Formats.integer(pg.paragon().refundCost(s)))));
            }
        }
        Component name = nodeName(n, rank);
        Material fallback = fallback(n.kind(), state);
        return Button.silent(Ui.icon(model, fallback, name, lore, n.kind() == NodeKind.KEYSTONE && rank > 0),
                ctx -> clickNode(ctx, b, n));
    }

    private Component nodeName(NodeDef n, int rank) {
        String palette = switch (n.kind()) {
            case START -> "primary";
            case NORMAL -> "text";
            case MAGIC -> "info";
            case RARE -> "rare";
            case KEYSTONE -> "legendary";
        };
        String label;
        if (n.name() != null) label = n.name();
        else if (n.kind() == NodeKind.START) label = Messages.raw("progression.paragon.node.start_name");
        else {
            Stat main = n.stats().keySet().stream().findFirst().orElse(null);
            label = main == null ? Messages.raw("progression.paragon.node.kind_name." + n.kind().id())
                    : Text.plain(Messages.get(main.langKey()));
        }
        String mark = rank > 0 || n.kind() == NodeKind.START ? "★ " : "☆ ";
        return Text.item("<c:" + palette + ">" + mark + Text.escape(Text.plain(Text.mm(label))) + "</c:" + palette + ">");
    }

    private static Material fallback(NodeKind kind, String state) {
        if (state.equals("dim")) return kind == NodeKind.KEYSTONE ? Material.ECHO_SHARD : Material.GRAY_DYE;
        boolean lit = state.equals("lit");
        return switch (kind) {
            case START -> Material.BEACON;
            case NORMAL -> lit ? Material.GLOWSTONE_DUST : Material.SUGAR;
            case MAGIC -> lit ? Material.PRISMARINE_CRYSTALS : Material.PRISMARINE_SHARD;
            case RARE -> lit ? Material.GOLD_INGOT : Material.RAW_GOLD;
            case KEYSTONE -> lit ? Material.NETHER_STAR : Material.AMETHYST_SHARD;
        };
    }

    /** Effect lines of a keystone with its parameters filled in. */
    public static List<Component> keystoneText(NodeDef n) {
        Keystone k = n.keystone();
        List<TagResolver> r = new ArrayList<>();
        for (Keystone.Param p : k.params()) {
            double v = n.param(p.name());
            String shown = switch (p.name()) {
                case "armor_per_percent", "stacks" -> Formats.integer(v);
                case "seconds" -> Formats.integer(v);
                default -> Formats.percent(v);
            };
            r.add(Text.ph(p.name(), shown));
        }
        return Ui.lines("progression.keystone." + k.id(), r.toArray(TagResolver[]::new));
    }

    private void clickNode(ClickContext ctx, BoardDef b, NodeDef n) {
        PlayerSession s = pg.ctx().session(viewer);
        if (s == null || n.kind() == NodeKind.START) return;
        ParagonService.Result r;
        if (ctx.right()) r = pg.paragon().refund(s, b.id(), n.id());
        else if (ctx.left()) r = pg.paragon().allocate(s, b.id(), n.id());
        else return;
        if (r == ParagonService.Result.OK) {
            viewer.playSound(viewer.getLocation(), ctx.right() ? Sound.BLOCK_AMETHYST_BLOCK_BREAK : Sound.BLOCK_AMETHYST_BLOCK_CHIME,
                    0.8f, ctx.right() ? 0.8f : 1.2f + 0.1f * Math.min(4, n.ranks()));
        } else {
            deny();
            Messages.send(viewer, "progression.paragon.result." + r.id(),
                    Text.ph("cost", Formats.integer(pg.paragon().refundCost(s))), Text.ph("level", b.unlock()));
        }
        refresh();
    }

    private void navigation(PlayerSession s, BoardDef b, boolean unlocked, int points) {
        int count = pg.paragon().boards().size();
        if (count > 1) {
            set(46, Button.of(Ui.icon("gui/arrow_prev", Material.ARROW, Messages.item("progression.paragon.menu.prev_board"),
                    List.of(Messages.item("progression.paragon.menu.board_hint", Text.ph("board", Text.mm(other(-1).name()))))), ctx -> {
                boardIndex--;
                center();
                refreshTitle();
            }));
            set(52, Button.of(Ui.icon("gui/arrow_next", Material.ARROW, Messages.item("progression.paragon.menu.next_board"),
                    List.of(Messages.item("progression.paragon.menu.board_hint", Text.ph("board", Text.mm(other(1).name()))))), ctx -> {
                boardIndex++;
                center();
                refreshTitle();
            }));
        }
        set(47, pan("gui/arrow_prev", "left", ox > 0, ctx -> ox = ctx.shift() ? 0 : ox - 1));
        set(48, pan("gui/arrow_up", "up", oy > 0, ctx -> oy = ctx.shift() ? 0 : oy - 1));
        set(50, pan("gui/arrow_down", "down", oy < b.height() - VIEW_H, ctx -> oy = ctx.shift() ? b.height() : oy + 1));
        set(51, pan("gui/arrow_next", "right", ox < b.width() - VIEW_W, ctx -> ox = ctx.shift() ? b.width() : ox + 1));
        set(49, Button.display(Ui.icon(b.icon(), Material.LODESTONE, Text.item("<c:primary>" + Text.escape(Text.plain(Text.mm(b.name()))) + "</c:primary>"),
                summary(s, b, unlocked, points), true)));
        int spent = pg.paragon().spentOn(s, b.id());
        if (spent > 0) {
            long cost = pg.paragon().resetCost(s, b.id());
            set(53, Button.of(Ui.icon("gui/cancel", Material.TNT_MINECART, Messages.item("progression.paragon.menu.reset"),
                    Ui.lines("progression.paragon.menu.reset_lore", Text.ph("points", spent), Text.ph("cost", Formats.integer(cost)))),
                    ctx -> confirmReset(b, spent, cost)));
        } else {
            // the 53 seat explains itself on hover instead of standing empty (ART §17.1)
            set(53, Button.display(Art.blank(Messages.item("progression.paragon.menu.reset_none"),
                    List.of(Messages.item("progression.paragon.menu.reset_none_lore")))));
        }
    }

    private BoardDef other(int delta) {
        List<BoardDef> boards = pg.paragon().boards();
        return boards.get(Math.floorMod(boardIndex + delta, boards.size()));
    }

    private Button pan(String model, String dir, boolean enabled, java.util.function.Consumer<ClickContext> move) {
        Component name = Messages.item("progression.paragon.menu.pan." + dir);
        List<Component> lore = List.of(Messages.item("progression.paragon.menu.pan_hint"));
        if (!enabled) return Button.display(Ui.icon("gui/slot_locked", Material.GRAY_STAINED_GLASS_PANE, name, List.of()));
        return Button.of(Ui.icon(model, Material.ARROW, name, lore), ctx -> {
            move.accept(ctx);
            BoardDef b = board();
            if (b != null) clampView(b);
            refresh();
        });
    }

    private List<Component> summary(PlayerSession s, BoardDef b, boolean unlocked, int points) {
        ParagonService ps = pg.paragon();
        List<Component> lore = new ArrayList<>();
        if (!b.description().isEmpty()) {
            lore.addAll(Ui.content(b.description(), "muted"));
            lore.add(Component.empty());
        }
        if (!unlocked) {
            lore.add(Messages.item("progression.paragon.menu.locked", Text.ph("level", b.unlock()), Text.ph("paragon", ps.paragon(s))));
        }
        lore.add(Messages.item("progression.paragon.menu.points", Text.ph("points", points), Text.ph("paragon", ps.paragon(s))));
        lore.add(Messages.item("progression.paragon.menu.spent_here", Text.ph("spent", ps.spentOn(s, b.id())), Text.ph("capacity", b.capacity())));
        NodeDef ks = b.keystone();
        if (ks != null) {
            boolean lit = ps.rank(s, b.id(), ks.id()) > 0;
            lore.add(Messages.item(lit ? "progression.paragon.menu.keystone_lit" : "progression.paragon.menu.keystone_dark",
                    Text.ph("name", Text.mm(ks.name() == null ? "" : ks.name()))));
        }
        Map<gg.resona.stat.Stat, Double> board = new java.util.EnumMap<>(gg.resona.stat.Stat.class);
        for (Map.Entry<String, Integer> e : ps.allocation(s, b.id()).entrySet()) {
            NodeDef n = b.node(e.getKey());
            if (n == null) continue;
            for (Map.Entry<gg.resona.stat.Stat, Double> st : n.stats().entrySet()) board.merge(st.getKey(), st.getValue() * Math.min(e.getValue(), n.ranks()), Double::sum);
        }
        if (!board.isEmpty()) {
            lore.add(Component.empty());
            lore.add(Messages.item("progression.paragon.menu.board_stats"));
            lore.addAll(Ui.stats(board, 1));
        }
        lore.add(Component.empty());
        lore.addAll(Ui.lines("progression.paragon.menu.help"));
        return lore;
    }

    private void refreshTitle() {
        click();
        open();
    }

    private void confirmReset(BoardDef b, int spent, long cost) {
        Runnable reopen = reopen();
        ConfirmScreen.builder(viewer)
                .frame(Screen.Frame.INVENTORY)
                .title(Messages.get("progression.paragon.reset.title"))
                .heading(Text.mm(b.name()))
                .body(Messages.get("progression.paragon.reset.body", Text.ph("points", spent), Text.ph("cost", Formats.integer(cost))))
                .confirm(Messages.get("progression.paragon.reset.confirm"), Art.Style.DANGER, p -> {
                    PlayerSession s = pg.ctx().session(p);
                    if (s != null) {
                        ParagonService.Result r = pg.paragon().reset(s, b.id());
                        Messages.send(p, r == ParagonService.Result.OK ? "progression.paragon.reset.done" : "progression.paragon.result." + r.id(),
                                Text.ph("board", Text.mm(b.name())), Text.ph("cost", Formats.integer(cost)), Text.ph("level", b.unlock()));
                    }
                    reopen.run();
                })
                .cancel(Messages.get("progression.ui.cancel"), p -> reopen.run())
                .build().show();
    }
}
