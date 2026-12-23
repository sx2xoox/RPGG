package gg.resona.client.mixin;

import gg.resona.client.MapView;
import gg.resona.client.ResonaClient;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.client.gui.screens.inventory.LecternScreen;
import net.minecraft.client.gui.screens.inventory.PageButton;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.joml.Vector2f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The server's world map is the only book it opens; see {@link MapView}. */
@Mixin(BookViewScreen.class)
abstract class BookScreenMixin extends Screen {

    @Shadow
    private PageButton forwardButton;
    @Shadow
    private PageButton backButton;

    private BookScreenMixin(Component title) {
        super(title);
    }

    @Unique
    private boolean resona$map() {
        return ResonaClient.linked() && !((Object) this instanceof LecternScreen);
    }

    @Inject(method = "extractRenderState", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;textRenderer(Lnet/minecraft/client/gui/GuiGraphicsExtractor$HoveredTextEffects;)Lnet/minecraft/client/gui/ActiveTextCollector;"))
    private void resona$place(GuiGraphicsExtractor g, CallbackInfo ci) {
        g.pose().pushMatrix();
        if (resona$map()) g.pose().mul(MapView.placed(minecraft.getWindow(), width));
    }

    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void resona$placed(GuiGraphicsExtractor g, CallbackInfo ci) {
        g.pose().popMatrix();
    }

    /** The panel no longer covers the book, so the book is not drawn. */
    @Inject(method = "extractBackground", cancellable = true, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blit(Lnet/minecraft/client/gui/GuiPipeline;Lnet/minecraft/resources/Identifier;IIFFIIII)V"))
    private void resona$noBook(GuiGraphicsExtractor g, CallbackInfo ci) {
        if (resona$map()) ci.cancel();
    }

    @Unique
    private Vector2f resona$mouse;

    @Inject(method = "mouseClicked", at = @At("HEAD"))
    private void resona$click(MouseButtonEvent e, boolean twice, org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> ci) {
        resona$mouse = new Vector2f((float) e.x(), (float) e.y());
        if (resona$map()) MapView.placed(minecraft.getWindow(), width).invert().transformPosition(resona$mouse);
    }

    @ModifyArg(method = "mouseClicked", index = 1, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/ActiveTextCollector$ClickableStyleFinder;<init>(Lnet/minecraft/client/gui/Font;II)V"))
    private int resona$clickX(int x) {
        return (int) Math.floor(resona$mouse.x);
    }

    @ModifyArg(method = "mouseClicked", index = 2, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/ActiveTextCollector$ClickableStyleFinder;<init>(Lnet/minecraft/client/gui/Font;II)V"))
    private int resona$clickY(int y) {
        return (int) Math.floor(resona$mouse.y);
    }

    /** No "Done" bar under the map: the map key and Escape close it, and the map takes the room. */
    @Inject(method = "createMenuControls", at = @At("HEAD"), cancellable = true)
    private void resona$noBar(CallbackInfo ci) {
        if (resona$map()) ci.cancel();
    }

    /** The unseen page corners of the book would turn pages where the map has none. */
    @Inject(method = "updateButtonVisibility", at = @At("TAIL"))
    private void resona$noCorners(CallbackInfo ci) {
        if (resona$map()) {
            forwardButton.setVisible(false);
            backButton.setVisible(false);
        }
    }
}
