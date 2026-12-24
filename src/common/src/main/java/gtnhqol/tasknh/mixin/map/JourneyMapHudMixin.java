package gtnhqol.tasknh.mixin.map;

import gtnhqol.tasknh.client.TaskClient;
//#if <=1.21.1
import net.minecraft.client.gui.GuiGraphics;
//#else
import net.minecraft.client.gui.GuiGraphicsExtractor;
//#endif
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Lets the pinned tasks be drawn right after JourneyMap's minimap; GTNH shows them over it. */
@Pseudo
@Mixin(targets = "journeymap.client.event.handlers.HudOverlayHandler", remap = false)
public class JourneyMapHudMixin {

    //#if <=1.21.1
    @Inject(method = "onRenderOverlay", at = @At("RETURN"), remap = false)
    private void tasknh$afterMinimap(GuiGraphics g, CallbackInfo ci) {
    //#else
    @Inject(method = "onRenderOverlay", at = @At("RETURN"), remap = false)
    private void tasknh$afterMinimap(GuiGraphicsExtractor g, CallbackInfo ci) {
    //#endif
        TaskClient.afterMinimap(g);
    }
}
