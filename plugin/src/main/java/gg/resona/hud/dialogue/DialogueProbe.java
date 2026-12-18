package gg.resona.hud.dialogue;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import gg.resona.ResonaPlugin;
import gg.resona.core.service.CommandRegistry;
import gg.resona.core.text.Glyphs;
import gg.resona.core.text.Palette;
import gg.resona.hud.HudService;
import gg.resona.hud.layout.HudLine;
import gg.resona.ui.screen.text.FontMetrics;
import gg.resona.ui.screen.text.Span;
import gg.resona.ui.screen.text.TextLayout;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.entity.LookAnchor;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerAnimationEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerKickEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Logger;

/**
 * THROWAWAY prototype of the HUD dialogue (docs/modules/hud_dialogue.md §2): draws a dialogue box on the action-bar
 * line with the prototype font {@code resona:dlgproto} (only in resourcepack/build/dialogue_proto_pack.zip, made by
 * tools/client/scripts/dialogue_proto/gen_proto_pack.py) and logs every input it sees as {@code [dlgproto] ...}.
 * Admin only: {@code /rpgdlgproto <player> open <full|text|long|type|noportrait|locked> | close | lock <attr|walk|none>
 * | park <on|off> | resend <ticks> | face <on|off> | pos}. The RUNTIME track replaces this class; remove it then.
 */
public final class DialogueProbe implements Listener {

    private static final Key FONT = Key.key("resona", "dlgproto");
    private static final NamespacedKey MOVE_KEY = new NamespacedKey("resona", "dialogue_lock_move");
    private static final NamespacedKey JUMP_KEY = new NamespacedKey("resona", "dialogue_lock_jump");
    private static final NamespacedKey WALK_KEY = new NamespacedKey("resona", "dialogue_walk_speed");
    private static final NamespacedKey SLOT_KEY = new NamespacedKey("resona", "dialogue_held_slot");

    // prototype glyphs (U+E000.., widths = advances); must match gen_proto_pack.py
    private static Glyphs.Glyph g(int cp, int width) {
        return new Glyphs.Glyph("dlgproto." + Integer.toHexString(cp), FONT, new String(Character.toChars(cp)), width);
    }

    private static final Glyphs.Glyph BOX_L = g(0xE000, 171), BOX_R = g(0xE001, 171), PFRAME = g(0xE002, 57),
            TAB = g(0xE006, 110), ARROW0 = g(0xE007, 10), ARROW1 = g(0xE008, 10), KEY_F = g(0xE009, 10),
            KEY_SHIFT = g(0xE00A, 26), KEY_WHEEL = g(0xE00B, 10), KEY_14 = g(0xE00C, 18), CBOX_BOTTOM = g(0xE00D, 165);
    private static final Map<String, Glyphs.Glyph> PORTRAITS = Map.of("brita", g(0xE003, 49), "mira", g(0xE004, 49), "garon", g(0xE005, 49));

    private static Glyphs.Glyph cboxTop(int n) {
        return g(0xE00E + n - 1, 165);
    }

    private static Glyphs.Glyph crow(int k, char st) {
        return g(0xE012 + 3 * k + (st == 'n' ? 0 : st == 's' ? 1 : 2), 165);
    }

    private static Key body(int b) {
        return Key.key("resona", "dlgproto/t" + b);
    }

    private static final Key NAME_FONT = Key.key("resona", "dlgproto/h118");
    private static final int[] LINE_B = {101, 88, 75};
    private static final int HINT_B = 54;
    private static final int[] CHOICE_B = {131, 145, 159, 173};
    private static final int TEXT_X = -100, TEXT_W = 258;

    enum State { TYPING, WAITING, CHOOSING }

    private record Choice(String label, boolean locked) {
    }

    private static final class Session {
        final UUID player;
        String speaker = "브리타";
        String place = "길섶 신전 앞";
        String portrait = "brita";
        List<List<TextLayout.Line>> pages = List.of();
        int page;
        int shown;          // code points revealed on the current page
        int total;          // code points on the current page
        List<Choice> choices = List.of();
        int selected;
        State state = State.TYPING;
        int origSlot = -1;
        int parkSlot = -1;
        long ticks;
        long lastSend;
        long lastInputTick = -100;
        UUID npc;
        Component lastLine;

        Session(UUID player) {
            this.player = player;
        }
    }

    private static final class Options {
        String lock = "attr";
        boolean park = true;
        int resend = 1;
        boolean face = true;
        int cps = 2;        // code points per tick while typing
    }

    private final ResonaPlugin plugin;
    private final Logger log;
    private final Map<UUID, Session> sessions = new HashMap<>();
    private final Map<UUID, Options> options = new HashMap<>();
    private final FontMetrics.Face face = FontMetrics.bundled().body();
    private final FontMetrics.Face heading = FontMetrics.bundled().heading();
    private final HudLine line = new HudLine();
    private BukkitTask task;

    public DialogueProbe(ResonaPlugin plugin) {
        this.plugin = plugin;
        this.log = plugin.getLogger();
    }

    public void register(CommandRegistry registry) {
        Bukkit.getPluginManager().registerEvents(this, plugin);
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 1, 1);
        registry.register(Commands.literal("rpgdlgproto")
                .requires(src -> src.getSender().hasPermission("resona.admin"))
                .then(Commands.argument("args", StringArgumentType.greedyString()).executes(this::command))
                .build(), "HUD 대화 시제품(검증용)");
    }

    public void shutdown() {
        if (task != null) task.cancel();
        for (UUID id : new ArrayList<>(sessions.keySet())) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) close(p, "shutdown");
        }
        HandlerList.unregisterAll(this);
    }

    // ------------------------------------------------------------------ command

    private int command(CommandContext<CommandSourceStack> ctx) {
        String[] a = StringArgumentType.getString(ctx, "args").trim().split("\\s+");
        Player p = a.length > 0 ? Bukkit.getPlayerExact(a[0]) : null;
        if (p == null || a.length < 2) {
            ctx.getSource().getSender().sendMessage("usage: /rpgdlgproto <player> open|close|lock|park|resend|face|pos ...");
            return 0;
        }
        Options o = options.computeIfAbsent(p.getUniqueId(), k -> new Options());
        switch (a[1]) {
            case "open" -> open(p, a.length > 2 ? a[2] : "full", o);
            case "close" -> close(p, "command");
            case "lock" -> {
                o.lock = a.length > 2 ? a[2] : "attr";
                Session s = sessions.get(p.getUniqueId());
                if (s != null) {
                    unlock(p);
                    lock(p, o);
                }
            }
            case "park" -> o.park = a.length > 2 && a[2].equals("on");
            case "resend" -> o.resend = a.length > 2 ? Math.max(1, Integer.parseInt(a[2])) : 1;
            case "face" -> o.face = a.length > 2 && a[2].equals("on");
            case "cps" -> o.cps = a.length > 2 ? Math.max(1, Integer.parseInt(a[2])) : 2;
            case "pos" -> {
                Location l = p.getLocation();
                AttributeInstance sp = p.getAttribute(Attribute.MOVEMENT_SPEED);
                log.info(String.format("[dlgproto] pos %s x=%.3f y=%.3f z=%.3f yaw=%.1f pitch=%.1f speed=%.4f walk=%.3f slot=%d",
                        p.getName(), l.getX(), l.getY(), l.getZ(), l.getYaw(), l.getPitch(), sp == null ? -1 : sp.getValue(),
                        p.getWalkSpeed(), p.getInventory().getHeldItemSlot()));
            }
            default -> ctx.getSource().getSender().sendMessage("unknown action " + a[1]);
        }
        return Command.SINGLE_SUCCESS;
    }

    // ------------------------------------------------------------------ open / close

    private void open(Player p, String scenario, Options o) {
        if (sessions.containsKey(p.getUniqueId())) close(p, "reopen");
        Session s = new Session(p.getUniqueId());
        String text = "북쪽 길이 막힌 지 두 달이여. 밀가루 한 포대에 3골드 20. 항구에선 그 두 배를 받는다더구먼.";
        List<Choice> choices = List.of(new Choice("마을은 어디 있어?", false), new Choice("그 매듭 끈은 뭐야?", false),
                new Choice("곳간 들쥐", false), new Choice("또 올게.", false));
        switch (scenario) {
            case "text" -> choices = List.of();
            case "long" -> {
                text = "갈대피리 마을은 저 북쪽 언덕 너머여. 바람이 불면 갈대가 피리 소리를 내서 그렇게 불러. 지금은 길목에 도적들이 앉아 "
                        + "있어서 내가 신전까지 나와 있는 거고. 마을 사람들은 내가 기도하러 나온 줄 알어. 기도는 무슨. 지나가는 공명자 하나 "
                        + "붙잡으려고 나온 거여.";
                choices = List.of();
            }
            case "noportrait" -> s.portrait = "none";
            case "locked" -> choices = List.of(new Choice("마을은 어디 있어?", false), new Choice("멈춘 물레", true),
                    new Choice("또 올게.", false));
            case "two" -> choices = List.of(new Choice("마을은 어디 있어?", false), new Choice("또 올게.", false));
            default -> {
            }
        }
        List<Span> spans = List.of(Span.of(text, Palette.TEXT));
        List<TextLayout.Line> lines = TextLayout.wrap(spans, face, TEXT_W);
        s.pages = TextLayout.paginate(lines, 3);
        s.choices = choices;
        s.page = 0;
        startPage(s, scenario.equals("type") || scenario.equals("long") || scenario.equals("text"));
        sessions.put(p.getUniqueId(), s);
        HudService hud = plugin.services().find(HudService.class).orElse(null);
        if (hud != null) hud.suppress(p, "dialogue_probe", true);
        // hotbar: park on a slot whose neighbours are not keys 1-4 (wheel = +/-1, keys 1-4 always arrive as changes)
        s.origSlot = p.getInventory().getHeldItemSlot();
        p.getPersistentDataContainer().set(SLOT_KEY, PersistentDataType.INTEGER, s.origSlot);
        if (o.park && (s.origSlot < 5 || s.origSlot > 7)) {
            s.parkSlot = 6;
            p.getInventory().setHeldItemSlot(6);
        } else {
            s.parkSlot = s.origSlot;
        }
        lock(p, o);
        if (o.face) {
            Entity npc = nearestNpc(p);
            if (npc != null) {
                s.npc = npc.getUniqueId();
                Location l = npc.getLocation();
                p.lookAt(l.getX(), l.getY() + 0.9, l.getZ(), LookAnchor.EYES);
            }
        }
        log.info("[dlgproto] open " + p.getName() + " scenario=" + scenario + " lock=" + o.lock + " park=" + s.parkSlot
                + " orig=" + s.origSlot + " pages=" + s.pages.size() + " choices=" + s.choices.size());
        send(p, s);
    }

    private void startPage(Session s, boolean type) {
        int n = 0;
        for (TextLayout.Line l : s.pages.get(s.page)) n += l.plain().codePointCount(0, l.plain().length());
        s.total = n;
        s.shown = type ? 0 : n;
        boolean last = s.page == s.pages.size() - 1;
        s.state = s.shown < s.total ? State.TYPING : (last && !s.choices.isEmpty() ? State.CHOOSING : State.WAITING);
        s.selected = 0;
    }

    private void close(Player p, String why) {
        Session s = sessions.remove(p.getUniqueId());
        if (s == null) return;
        unlock(p);
        if (s.parkSlot != s.origSlot && s.origSlot >= 0) p.getInventory().setHeldItemSlot(s.origSlot);
        p.getPersistentDataContainer().remove(SLOT_KEY);
        p.sendActionBar(Component.empty());
        HudService hud = plugin.services().find(HudService.class).orElse(null);
        if (hud != null) hud.suppress(p, "dialogue_probe", false);
        log.info("[dlgproto] close " + p.getName() + " reason=" + why);
    }

    private static Entity nearestNpc(Player p) {
        Entity best = null;
        double bd = 64;
        for (Entity e : p.getNearbyEntities(8, 4, 8)) {
            if (!(e instanceof Mannequin)) continue;
            double d = e.getLocation().distanceSquared(p.getLocation());
            if (d < bd) {
                bd = d;
                best = e;
            }
        }
        return best;
    }

    // ------------------------------------------------------------------ movement lock

    private void lock(Player p, Options o) {
        switch (o.lock) {
            case "attr" -> {
                modifier(p, Attribute.MOVEMENT_SPEED, MOVE_KEY);
                modifier(p, Attribute.JUMP_STRENGTH, JUMP_KEY);
            }
            case "walk" -> {
                p.getPersistentDataContainer().set(WALK_KEY, PersistentDataType.FLOAT, p.getWalkSpeed());
                p.setWalkSpeed(0f);
                modifier(p, Attribute.JUMP_STRENGTH, JUMP_KEY);
            }
            default -> {
            }
        }
    }

    private static void modifier(Player p, Attribute a, NamespacedKey key) {
        AttributeInstance inst = p.getAttribute(a);
        if (inst == null) return;
        inst.removeModifier(key);
        inst.addTransientModifier(new AttributeModifier(key, -1, AttributeModifier.Operation.MULTIPLY_SCALAR_1, EquipmentSlotGroup.ANY));
    }

    /** Removes every lock this probe can apply (also used on join: no leftovers after a crash). */
    private static void unlock(Player p) {
        for (Attribute a : new Attribute[]{Attribute.MOVEMENT_SPEED, Attribute.JUMP_STRENGTH}) {
            AttributeInstance inst = p.getAttribute(a);
            if (inst != null) {
                inst.removeModifier(MOVE_KEY);
                inst.removeModifier(JUMP_KEY);
            }
        }
        Float walk = p.getPersistentDataContainer().get(WALK_KEY, PersistentDataType.FLOAT);
        if (walk != null) {
            p.setWalkSpeed(walk <= 0 ? 0.2f : walk);
            p.getPersistentDataContainer().remove(WALK_KEY);
        }
    }

    // ------------------------------------------------------------------ tick / render

    private void tick() {
        for (Session s : new ArrayList<>(sessions.values())) {
            Player p = Bukkit.getPlayer(s.player);
            if (p == null) {
                sessions.remove(s.player);
                continue;
            }
            Options o = options.computeIfAbsent(s.player, k -> new Options());
            s.ticks++;
            boolean changed = false;
            if (s.state == State.TYPING) {
                s.shown = Math.min(s.total, s.shown + o.cps);
                changed = true;
                if (s.shown >= s.total) finishTyping(s);
            }
            boolean blink = s.state == State.WAITING && s.ticks % 8 == 0;
            if (changed || blink || s.ticks - s.lastSend >= o.resend) send(p, s);
        }
    }

    private void finishTyping(Session s) {
        s.shown = s.total;
        boolean last = s.page == s.pages.size() - 1;
        s.state = last && !s.choices.isEmpty() ? State.CHOOSING : State.WAITING;
    }

    private void send(Player p, Session s) {
        Component c = render(s);
        p.sendActionBar(c);
        s.lastSend = s.ticks;
        s.lastLine = c;
    }

    private Component render(Session s) {
        HudLine l = line;
        l.reset();
        l.glyph(-170, BOX_L);
        l.glyph(0, BOX_R);
        l.glyph(-164, PFRAME);
        Glyphs.Glyph portrait = PORTRAITS.get(s.portrait);
        if (portrait != null) l.glyph(-160, portrait);
        l.glyph(-104, TAB);
        List<Span> name = List.of(new Span(s.speaker, Palette.PRIMARY, false));
        int nw = TextLayout.width(name, heading);
        l.text(-96, NAME_FONT, name, nw);
        // text lines with the typewriter cut
        List<TextLayout.Line> page = s.pages.get(s.page);
        int left = s.shown;
        for (int i = 0; i < page.size() && i < LINE_B.length; i++) {
            TextLayout.Line ln = page.get(i);
            if (left <= 0) break;
            String plain = ln.plain();
            int n = plain.codePointCount(0, plain.length());
            String cut = left >= n ? plain : plain.substring(0, plain.offsetByCodePoints(0, left));
            left -= n;
            List<Span> sp = List.of(Span.of(cut, Palette.TEXT));
            l.text(TEXT_X, body(LINE_B[i]), sp, face.width(cut));
        }
        // continue arrow (bobbing) while waiting
        if (s.state == State.WAITING) l.glyph(151, (s.ticks / 8) % 2 == 0 ? ARROW0 : ARROW1);
        // key hints, right-aligned in the hint row
        List<Object[]> hints = new ArrayList<>();
        if (s.state == State.CHOOSING) {
            hints.add(new Object[]{KEY_WHEEL, "고르기"});
            hints.add(new Object[]{KEY_14, null});
            hints.add(new Object[]{KEY_F, "확인"});
        } else {
            hints.add(new Object[]{KEY_F, s.state == State.TYPING ? "넘기기" : "다음"});
        }
        hints.add(new Object[]{KEY_SHIFT, "떠나기"});
        int x = 160;
        for (int i = hints.size() - 1; i >= 0; i--) {
            Glyphs.Glyph key = (Glyphs.Glyph) hints.get(i)[0];
            String label = (String) hints.get(i)[1];
            if (label != null) {
                int w = face.width(label);
                x -= w;
                l.text(x, body(HINT_B), List.of(Span.of(label, Palette.MUTED)), w);
                x -= 3;
            }
            x -= key.width() - 1;
            l.glyph(x, key);
            x -= label == null ? 2 : 8;
        }
        // choice box
        if (s.state == State.CHOOSING && !s.choices.isEmpty()) {
            int n = Math.min(4, s.choices.size());
            l.glyph(6, CBOX_BOTTOM);
            for (int k = 0; k < n; k++) {
                int row = n - 1 - k;               // first choice on top
                Choice c = s.choices.get(k);
                char st = c.locked() ? 'd' : k == s.selected ? 's' : 'n';
                l.glyph(6, crow(row, st));
                String key = String.valueOf(k + 1);
                int kw = face.width(key);
                l.text(17 - kw / 2, body(CHOICE_B[row]), List.of(Span.of(key, c.locked() ? Palette.DIM : Palette.PRIMARY)), kw);
                TextColor col = c.locked() ? Palette.DIM : k == s.selected ? Palette.PRIMARY : Palette.TEXT;
                String label = c.locked() ? c.label() + " (잠김)" : c.label();
                l.text(26, body(CHOICE_B[row]), List.of(Span.of(label, col)), face.width(label));
            }
            l.glyph(6, cboxTop(n));
        }
        return l.build();
    }

    // ------------------------------------------------------------------ input

    private void input(Player p, Session s, String kind, String detail) {
        log.info("[dlgproto] in=" + kind + (detail.isEmpty() ? "" : " " + detail) + " state=" + s.state + " page=" + s.page
                + " sel=" + s.selected);
    }

    private boolean spam(Session s) {
        if (s.ticks - s.lastInputTick < 4) return true;
        s.lastInputTick = s.ticks;
        return false;
    }

    private void confirm(Player p, Session s) {
        if (spam(s)) {
            log.info("[dlgproto] ignored (spam guard)");
            return;
        }
        switch (s.state) {
            case TYPING -> finishTyping(s);
            case WAITING -> {
                if (s.page < s.pages.size() - 1) {
                    s.page++;
                    startPage(s, true);
                } else {
                    close(p, "end");
                    return;
                }
            }
            case CHOOSING -> {
                Choice c = s.choices.get(s.selected);
                if (c.locked()) {
                    log.info("[dlgproto] locked choice " + s.selected);
                    return;
                }
                log.info("[dlgproto] picked " + s.selected + " " + c.label());
                close(p, "picked");
                return;
            }
        }
        send(p, s);
    }

    private void select(Player p, Session s, int index) {
        if (s.state != State.CHOOSING) return;
        int n = Math.min(4, s.choices.size());
        if (n == 0) return;
        s.selected = Math.floorMod(index, n);
        send(p, s);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onHeld(PlayerItemHeldEvent e) {
        Session s = sessions.get(e.getPlayer().getUniqueId());
        if (s == null) return;
        e.setCancelled(true);
        int from = e.getPreviousSlot(), to = e.getNewSlot();
        int delta = Math.floorMod(to - from, 9);
        input(e.getPlayer(), s, "held", from + "->" + to);
        if (to <= 3 && to < Math.min(4, s.choices.size())) {
            if (s.state == State.CHOOSING && s.selected == to) confirm(e.getPlayer(), s);
            else select(e.getPlayer(), s, to);
        } else if (delta == 1 || delta == 2) {
            select(e.getPlayer(), s, s.selected + 1);
        } else if (delta == 8 || delta == 7) {
            select(e.getPlayer(), s, s.selected - 1);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onSwap(PlayerSwapHandItemsEvent e) {
        Session s = sessions.get(e.getPlayer().getUniqueId());
        if (s == null) return;
        e.setCancelled(true);
        input(e.getPlayer(), s, "swap", "main=" + e.getMainHandItem().getType() + " off=" + e.getOffHandItem().getType());
        confirm(e.getPlayer(), s);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onSneak(PlayerToggleSneakEvent e) {
        Session s = sessions.get(e.getPlayer().getUniqueId());
        if (s == null) return;
        input(e.getPlayer(), s, "sneak", "down=" + e.isSneaking());
        if (e.isSneaking()) close(e.getPlayer(), "sneak");
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onInteractEntity(PlayerInteractEntityEvent e) {
        Session s = sessions.get(e.getPlayer().getUniqueId());
        if (s == null) return;
        e.setCancelled(true);
        input(e.getPlayer(), s, "use_entity", "hand=" + e.getHand() + " target=" + e.getRightClicked().getType());
        if (e.getHand() == EquipmentSlot.HAND) confirm(e.getPlayer(), s);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onInteract(PlayerInteractEvent e) {
        Session s = sessions.get(e.getPlayer().getUniqueId());
        if (s == null) return;
        e.setUseInteractedBlock(org.bukkit.event.Event.Result.DENY);
        e.setUseItemInHand(org.bukkit.event.Event.Result.DENY);
        input(e.getPlayer(), s, "interact", e.getAction() + " hand=" + e.getHand() + " item=" + (e.getItem() == null ? "none" : e.getItem().getType()));
        if (e.getHand() != EquipmentSlot.HAND) return;
        Action a = e.getAction();
        if (a == Action.RIGHT_CLICK_AIR || a == Action.RIGHT_CLICK_BLOCK || a == Action.LEFT_CLICK_AIR || a == Action.LEFT_CLICK_BLOCK) {
            confirm(e.getPlayer(), s);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onAnimation(PlayerAnimationEvent e) {
        Session s = sessions.get(e.getPlayer().getUniqueId());
        if (s != null) input(e.getPlayer(), s, "swing", e.getAnimationType().name());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onAttack(PrePlayerAttackEntityEvent e) {
        Session s = sessions.get(e.getPlayer().getUniqueId());
        if (s == null) return;
        e.setCancelled(true);
        input(e.getPlayer(), s, "attack", e.getAttacked().getType().name());
        confirm(e.getPlayer(), s);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDrop(PlayerDropItemEvent e) {
        Session s = sessions.get(e.getPlayer().getUniqueId());
        if (s == null) return;
        e.setCancelled(true);
        input(e.getPlayer(), s, "drop", e.getItemDrop().getItemStack().getType().name());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent e) {
        if (e.getEntity() instanceof Player p && sessions.containsKey(p.getUniqueId())) close(p, "damage " + e.getCause());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent e) {
        Session s = sessions.get(e.getPlayer().getUniqueId());
        if (s == null) return;
        // lookAt is not a teleport event; anything that moves the player ends the talk
        if (e.getFrom().getWorld() != e.getTo().getWorld() || e.getFrom().distanceSquared(e.getTo()) > 0.01) close(e.getPlayer(), "teleport " + e.getCause());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onOpen(InventoryOpenEvent e) {
        if (e.getPlayer() instanceof Player p && sessions.containsKey(p.getUniqueId())) {
            input(p, sessions.get(p.getUniqueId()), "inventory_open", e.getInventory().getType().name());
            close(p, "inventory_open");
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onClick(InventoryClickEvent e) {
        if (e.getWhoClicked() instanceof Player p && sessions.containsKey(p.getUniqueId())) {
            e.setCancelled(true);
            input(p, sessions.get(p.getUniqueId()), "inventory_click", e.getClick() + " slot=" + e.getRawSlot());
        }
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        close(e.getPlayer(), "death");
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onKick(PlayerKickEvent e) {
        close(e.getPlayer(), "kick");
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onQuit(PlayerQuitEvent e) {
        close(e.getPlayer(), "quit");
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        unlock(p);
        Integer slot = p.getPersistentDataContainer().get(SLOT_KEY, PersistentDataType.INTEGER);
        if (slot != null) {
            p.getInventory().setHeldItemSlot(slot);
            p.getPersistentDataContainer().remove(SLOT_KEY);
        }
    }
}
