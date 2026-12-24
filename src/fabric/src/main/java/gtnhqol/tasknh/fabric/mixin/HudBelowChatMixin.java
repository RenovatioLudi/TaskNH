package gtnhqol.tasknh.fabric.mixin;

import gtnhqol.tasknh.client.TaskClient;
//#if 1.21.1
import net.minecraft.client.DeltaTracker;
//#endif
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Draws the pinned tasks just before the chat, so chat covers them as it does in GTNH (hud/HudRenderer.java:57). Fabric
 * API has no layer to attach to on these versions, only a callback after everything.
 * <p>These versions test GUI depth, and the chat's background sits at the depth we draw at, so the HUD is moved back
 * far enough that its text and item icons (150 in front of their position) stay behind the chat.
 */
@Mixin(Gui.class)
abstract class HudBelowChatMixin {

    //#if 1.21.1
    @Inject(method = "renderChat", at = @At("HEAD"))
    private void tasknh$hud(GuiGraphics g, DeltaTracker delta, CallbackInfo ci) {
        g.pose().pushPose();
        g.pose().translate(0, 0, -250);
        TaskClient.hud(g);
        g.pose().popPose();
    }
    //#else
    @Inject(method = "render", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/gui/components/ChatComponent;render(Lnet/minecraft/client/gui/GuiGraphics;III)V"))
    private void tasknh$hud(GuiGraphics g, float partialTick, CallbackInfo ci) {
        g.pose().pushPose();
        g.pose().translate(0, 0, -250);
        TaskClient.hud(g);
        g.pose().popPose();
    }
    //#endif
}
