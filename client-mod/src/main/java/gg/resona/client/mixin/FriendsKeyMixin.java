package gg.resona.client.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import gg.resona.client.ResonaClient;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Vanilla opens its friends list before key bindings are looked at; on RESONA a key we use there is ours. */
@Mixin(Minecraft.class)
abstract class FriendsKeyMixin {

    @Inject(method = "handleGlobalKeyPress", cancellable = true,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;toggleFriendsScreen()Z"))
    private void resona$ours(InputConstants.Key key, boolean flag, CallbackInfoReturnable<Boolean> ci) {
        if (ResonaClient.uses(key)) ci.setReturnValue(false);
    }
}
