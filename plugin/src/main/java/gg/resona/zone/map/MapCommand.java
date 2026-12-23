package gg.resona.zone.map;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import gg.resona.core.service.CommandRegistry;
import gg.resona.core.text.Messages;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

/** {@code /지도} opens the world map; {@code /지도 안내 <pin>} is what a click on the map runs. */
public final class MapCommand {

    private final WorldMapService maps;

    public MapCommand(WorldMapService maps) {
        this.maps = maps;
    }

    public void register(CommandRegistry registry) {
        registry.register(Commands.literal(WorldMapService.COMMAND)
                .executes(ctx -> {
                    Player p = player(ctx);
                    return p != null && maps.open(p) ? Command.SINGLE_SUCCESS : 0;
                })
                .then(Commands.literal("안내").then(Commands.argument("장소", StringArgumentType.greedyString())
                        .executes(ctx -> {
                            Player p = player(ctx);
                            return p != null && maps.guide(p, StringArgumentType.getString(ctx, "장소")) ? Command.SINGLE_SUCCESS : 0;
                        })))
                .build(), "월드맵 열기", "map", "월드맵");
    }

    private static @Nullable Player player(CommandContext<CommandSourceStack> ctx) {
        if (ctx.getSource().getExecutor() instanceof Player p) return p;
        Messages.send(ctx.getSource().getSender(), "hud.cmd.players_only");
        return null;
    }
}
