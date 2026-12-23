package gg.resona.admin;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import gg.resona.ResonaPlugin;
import gg.resona.core.debug.DebugFlags;
import gg.resona.core.perf.TaskTimings;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.profile.PlayerSession;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * {@code /rpgadmin} ({@code radmin}, permission {@code resona.admin}): reload, validate, status, profile, save-all, backup,
 * debug, perf, selfcheck.
 */
final class AdminCommand {

    private final ResonaPlugin plugin;
    private final AdminModule module;

    AdminCommand(ResonaPlugin plugin, AdminModule module) {
        this.plugin = plugin;
        this.module = module;
    }

    void register() {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("rpgadmin")
                .requires(src -> src.getSender().hasPermission(AdminModule.PERMISSION))
                .executes(ctx -> help(ctx.getSource().getSender()));
        root.then(Commands.literal("reload").executes(ctx -> reload(ctx.getSource().getSender())));
        // Categories are literals (English and Korean): Brigadier's unquoted word argument rejects Hangul.
        LiteralArgumentBuilder<CommandSourceStack> validate = Commands.literal("validate")
                .executes(ctx -> validate(ctx.getSource().getSender(), ValidationReport.Category.ALL, 1))
                .then(Commands.argument("page", IntegerArgumentType.integer(1))
                        .executes(ctx -> validate(ctx.getSource().getSender(), ValidationReport.Category.ALL,
                                IntegerArgumentType.getInteger(ctx, "page"))));
        for (ValidationReport.Category cat : ValidationReport.Category.values()) {
            for (String literal : new String[]{cat.id(), cat.korean()}) {
                validate.then(Commands.literal(literal)
                        .executes(ctx -> validate(ctx.getSource().getSender(), cat, 1))
                        .then(Commands.argument("page", IntegerArgumentType.integer(1))
                                .executes(ctx -> validate(ctx.getSource().getSender(), cat,
                                        IntegerArgumentType.getInteger(ctx, "page")))));
            }
        }
        root.then(validate);
        root.then(Commands.literal("status").executes(ctx -> status(ctx.getSource().getSender())));
        root.then(Commands.literal("profile").then(Commands.argument("player", StringArgumentType.word())
                .suggests((c, b) -> {
                    for (Player p : Bukkit.getOnlinePlayers()) b.suggest(p.getName());
                    return b.buildFuture();
                })
                .executes(ctx -> {
                    new ProfileInspector(plugin).inspect(ctx.getSource().getSender(), StringArgumentType.getString(ctx, "player"));
                    return 1;
                })));
        root.then(Commands.literal("save-all").executes(ctx -> saveAll(ctx.getSource().getSender())));
        root.then(Commands.literal("backup")
                .executes(ctx -> backup(ctx.getSource().getSender()))
                .then(Commands.literal("list").executes(ctx -> backupList(ctx.getSource().getSender()))));
        root.then(Commands.literal("debug")
                .executes(ctx -> debugList(ctx.getSource().getSender()))
                .then(Commands.argument("flag", StringArgumentType.word())
                        .suggests((c, b) -> {
                            for (String f : DebugFlags.all().keySet()) b.suggest(f);
                            return b.buildFuture();
                        })
                        .executes(ctx -> debugToggle(ctx.getSource().getSender(), StringArgumentType.getString(ctx, "flag")))));
        root.then(Commands.literal("perf")
                .executes(ctx -> perf(ctx.getSource().getSender()))
                .then(Commands.literal("reset").executes(ctx -> perfReset(ctx.getSource().getSender()))));
        root.then(Commands.literal("selfcheck").executes(ctx -> {
            CommandSender s = ctx.getSource().getSender();
            Messages.send(s, "admin.selfcheck.header");
            for (String line : StartupSelfCheck.lines(plugin, module.scan())) {
                Messages.send(s, "admin.selfcheck.line", Text.ph("line", line));
            }
            return 1;
        }));
        plugin.commands().register(root.build(), "RESONA 관리 명령", "radmin");
    }

    private int help(CommandSender s) {
        for (Component c : UiLines.lines("admin.help")) s.sendMessage(c);
        return 1;
    }

    // ------------------------------------------------------------------ reload

    private int reload(CommandSender s) {
        Messages.send(s, "admin.reload.start");
        long start = System.nanoTime();
        // reloadAll logs (and swallows) module reload exceptions; listen to the plugin logger meanwhile so the
        // report can name the modules that failed instead of claiming success.
        ReloadFailures failures = new ReloadFailures();
        plugin.getLogger().addHandler(failures);
        long errors;
        try {
            errors = plugin.reloadAll();
        } finally {
            plugin.getLogger().removeHandler(failures);
        }
        long ms = (System.nanoTime() - start) / 1_000_000;
        if (!failures.modules.isEmpty()) {
            Messages.send(s, "admin.reload.module_failed", Text.ph("modules", String.join(", ", failures.modules)));
        }
        ValidationReport.Summary sum = new ValidationReport(plugin, module.scan()).summary();
        int entries = plugin.content().counts().values().stream().mapToInt(Integer::intValue).sum();
        Messages.send(s, errors > 0 || !failures.modules.isEmpty() ? "admin.reload.done_errors" : "admin.reload.done", Text.ph("ms", ms),
                Text.ph("entries", entries), Text.ph("types", plugin.content().counts().size()),
                Text.ph("errors", errors), Text.ph("warnings", sum.contentWarnings()));
        if (errors > 0 || sum.contentWarnings() > 0) Messages.send(s, "admin.reload.hint");
        return 1;
    }

    // ------------------------------------------------------------------ validate

    private int validate(CommandSender s, ValidationReport.Category cat, int page) {
        ValidationReport report = new ValidationReport(plugin, module.scan());
        ValidationReport.Summary sum = report.summary();
        Messages.send(s, "admin.validate.header", Text.ph("category", cat.id()));
        Messages.send(s, "admin.validate.summary", Text.ph("errors", sum.contentErrors()), Text.ph("warnings", sum.contentWarnings()),
                Text.ph("glyphs", sum.missingGlyphs()), Text.ph("models", sum.missingModels()), Text.ph("lang", sum.missingLang()));
        if (!sum.scanReady()) Messages.send(s, "admin.validate.scan_running");
        List<Component> lines = report.lines(cat);
        if (lines.isEmpty()) {
            Messages.send(s, "admin.validate.clean");
            return 1;
        }
        ChatPager.Page<Component> p = ChatPager.page(lines, page, module.settings().pageSize());
        for (Component c : p.items()) s.sendMessage(c);
        s.sendMessage(nav("/rpgadmin validate " + cat.id() + " ", p));
        return 1;
    }

    private static Component nav(String base, ChatPager.Page<?> p) {
        Component prev = p.hasPrev()
                ? Messages.get("admin.page.prev").clickEvent(ClickEvent.runCommand(base + (p.page() - 1)))
                : Messages.get("admin.page.prev_off");
        Component next = p.hasNext()
                ? Messages.get("admin.page.next").clickEvent(ClickEvent.runCommand(base + (p.page() + 1)))
                : Messages.get("admin.page.next_off");
        return Messages.get("admin.page.nav", Text.ph("prev", prev), Text.ph("next", next), Text.ph("page", p.page()),
                Text.ph("pages", p.pages()), Text.ph("total", p.total()));
    }

    // ------------------------------------------------------------------ status / perf

    private int status(CommandSender s) {
        for (Component c : StatusReport.lines(plugin, module.watchdog())) s.sendMessage(c);
        return 1;
    }

    private int perf(CommandSender s) {
        Messages.send(s, "admin.perf.header");
        List<TaskTimings.Snapshot> snaps = TaskTimings.snapshots();
        if (snaps.isEmpty()) Messages.send(s, "admin.perf.no_tasks");
        for (TaskTimings.Snapshot t : snaps) {
            Messages.send(s, "admin.status.task", Text.ph("task", t.key()), Text.ph("avg", StatusReport.fmt(t.averageMicros())),
                    Text.ph("max", StatusReport.fmt(t.maxMicros())), Text.ph("budget", t.budgetNanos() / 1000),
                    Text.ph("over", t.overruns()));
        }
        PerfWatchdog w = module.watchdog();
        List<PerfWatchdog.SlowTick> slow = w == null ? List.of() : w.recent();
        if (slow.isEmpty()) {
            Messages.send(s, "admin.status.slow_none");
        } else {
            for (PerfWatchdog.SlowTick t : slow.subList(0, Math.min(8, slow.size()))) {
                Messages.send(s, "admin.perf.slow", Text.ph("tick", t.tick()), Text.ph("ms", StatusReport.fmt(t.millis())),
                        Text.ph("samples", t.samples().isEmpty() ? "-" : t.samples().toString()),
                        Text.ph("ago", gg.resona.core.util.Formats.duration((System.currentTimeMillis() - t.at()) / 1000)));
            }
        }
        return 1;
    }

    private int perfReset(CommandSender s) {
        TaskTimings.resetAll();
        if (module.watchdog() != null) module.watchdog().clear();
        Messages.send(s, "admin.perf.reset");
        return 1;
    }

    // ------------------------------------------------------------------ save-all

    /**
     * The combined save-all write: for every session BOTH the character document and the account document
     * must finish before the combined future completes (regression guard for b41fb4a, where save-all
     * reported success while the account write was still in flight).
     */
    static <T> CompletableFuture<Void> saveAllFutures(List<T> sessions,
                                                      java.util.function.Function<T, CompletableFuture<?>> characterSave,
                                                      java.util.function.Function<T, CompletableFuture<?>> accountSave) {
        List<CompletableFuture<?>> futures = new ArrayList<>();
        for (T session : sessions) {
            futures.add(characterSave.apply(session));
            futures.add(accountSave.apply(session));
        }
        return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new));
    }

    private int saveAll(CommandSender s) {
        long start = System.nanoTime();
        List<PlayerSession> sessions = List.copyOf(plugin.sessions().all());
        int count = sessions.size();
        Messages.send(s, "admin.save.start", Text.ph("count", count));
        saveAllFutures(sessions, plugin.profiles()::saveNow, plugin.profiles()::saveAccountNow)
                .whenComplete((v, err) -> plugin.sync(() -> {
                    long ms = (System.nanoTime() - start) / 1_000_000;
                    if (s instanceof Player p && !p.isOnline()) return;
                    if (err != null) Messages.send(s, "admin.save.failed", Text.ph("error", String.valueOf(err.getMessage())));
                    else Messages.send(s, "admin.save.done", Text.ph("count", count), Text.ph("ms", ms));
                }));
        return 1;
    }

    // ------------------------------------------------------------------ backup

    /** Writes every online character first, so the snapshot holds the state of this moment. */
    private int backup(CommandSender s) {
        if (!plugin.backups().supported()) {
            Messages.send(s, "admin.backup.mysql");
            return 0;
        }
        Messages.send(s, "admin.backup.start");
        saveAllFutures(List.copyOf(plugin.sessions().all()), plugin.profiles()::saveNow, plugin.profiles()::saveAccountNow)
                .thenCompose(v -> plugin.backups().create(gg.resona.data.DatabaseBackup.Kind.MANUAL))
                .whenComplete((e, err) -> plugin.sync(() -> {
                    if (s instanceof Player p && !p.isOnline()) return;
                    if (err != null) {
                        Throwable cause = err.getCause() == null ? err : err.getCause();
                        Messages.send(s, "admin.backup.failed", Text.ph("error", String.valueOf(cause.getMessage())));
                    } else {
                        Messages.send(s, "admin.backup.done", Text.ph("file", e.file().getFileName().toString()),
                                Text.ph("size", Math.max(1, e.size() / 1024)));
                    }
                }));
        return 1;
    }

    private int backupList(CommandSender s) {
        if (!plugin.backups().supported()) {
            Messages.send(s, "admin.backup.mysql");
            return 0;
        }
        plugin.backups().list().whenComplete((list, err) -> plugin.sync(() -> {
            if (s instanceof Player p && !p.isOnline()) return;
            if (err != null) {
                Messages.send(s, "admin.backup.failed", Text.ph("error", String.valueOf(err.getMessage())));
                return;
            }
            Messages.send(s, "admin.backup.header", Text.ph("count", list.size()));
            for (var e : list.subList(0, Math.min(10, list.size()))) {
                Messages.send(s, "admin.backup.line", Text.ph("file", e.file().getFileName().toString()),
                        Text.ph("size", Math.max(1, e.size() / 1024)));
            }
        }));
        return 1;
    }

    // ------------------------------------------------------------------ debug

    private static UUID id(CommandSender s) {
        return s instanceof Player p ? p.getUniqueId() : DebugFlags.CONSOLE;
    }

    private int debugList(CommandSender s) {
        Map<String, String> flags = DebugFlags.all();
        Messages.send(s, "admin.debug.header", Text.ph("count", flags.size()));
        UUID me = id(s);
        for (Map.Entry<String, String> e : flags.entrySet()) {
            boolean on = DebugFlags.subscribed(e.getKey(), me);
            Component line = Messages.get(on ? "admin.debug.flag_on" : "admin.debug.flag_off", Text.ph("flag", e.getKey()),
                    Text.ph("description", e.getValue()), Text.ph("subscribers", DebugFlags.subscribers(e.getKey()).size()))
                    .clickEvent(ClickEvent.runCommand("/rpgadmin debug " + e.getKey()));
            s.sendMessage(line);
        }
        return 1;
    }

    private int debugToggle(CommandSender s, String flag) {
        if (!DebugFlags.exists(flag)) {
            Messages.send(s, "admin.debug.unknown", Text.ph("flag", flag));
            return 0;
        }
        boolean on = DebugFlags.toggle(flag, id(s));
        Messages.send(s, on ? "admin.debug.enabled" : "admin.debug.disabled", Text.ph("flag", flag));
        return 1;
    }

    /** Collects the ids of modules whose {@code reload} threw during {@code reloadAll} (from its SEVERE log lines). */
    static final class ReloadFailures extends java.util.logging.Handler {
        private static final java.util.regex.Pattern MODULE = java.util.regex.Pattern.compile("^Module '([^']+)' failed to reload");
        final List<String> modules = new ArrayList<>();

        @Override
        public void publish(java.util.logging.LogRecord r) {
            if (r == null || r.getLevel() != java.util.logging.Level.SEVERE || r.getMessage() == null) return;
            java.util.regex.Matcher m = MODULE.matcher(r.getMessage());
            if (m.find() && !modules.contains(m.group(1))) modules.add(m.group(1));
        }

        @Override
        public void flush() {
        }

        @Override
        public void close() {
        }
    }

    /** Multi-line lang entries as separate chat lines. */
    private static final class UiLines {
        static List<Component> lines(String key) {
            List<Component> out = new ArrayList<>();
            for (String l : Messages.raw(key).split("<newline>")) out.add(Text.mm(l));
            return out;
        }
    }
}
