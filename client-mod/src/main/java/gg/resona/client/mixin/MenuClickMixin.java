package gg.resona.client.mixin;

import gg.resona.client.ResonaClient;
import it.unimi.dsi.fastutil.ints.Int2ObjectMaps;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.network.HashedStack;
import net.minecraft.network.protocol.game.ServerboundContainerClickPacket;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Vanilla moves a clicked item at once and lets the server put it back, so a menu button hung on the cursor for the
 * length of a round trip. In the server's menus the click is only reported.
 */
@Mixin(MultiPlayerGameMode.class)
abstract class MenuClickMixin {

    @Shadow
    @Final
    private ClientPacketListener connection;

    @Inject(method = "handleContainerInput", at = @At("HEAD"), cancellable = true)
    private void resona$report(int container, int slot, int button, ContainerInput input, Player player, CallbackInfo ci) {
        var menu = player.containerMenu;
        if (menu.containerId != container || !ResonaClient.isMenu(menu)) return;
        ci.cancel();
        // a drag moves items only, and menus have none to move
        if (input == ContainerInput.QUICK_CRAFT) return;
        connection.send(new ServerboundContainerClickPacket(container, menu.getStateId(), (short) slot, (byte) button, input,
                Int2ObjectMaps.emptyMap(), HashedStack.create(menu.getCarried(), connection.decoratedHashOpsGenenerator())));
    }
}
