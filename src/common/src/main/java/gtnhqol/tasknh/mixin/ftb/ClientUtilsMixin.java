package gtnhqol.tasknh.mixin.ftb;

import gtnhqol.tasknh.client.TaskClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The click of our sidebar button, "custom:tasknh:open_gui" as GTNH writes it. */
//#if 26.1.2
@Mixin(targets = "dev.ftb.mods.ftblibrary.client.util.ClientUtils", remap = false)
//#else
@Mixin(targets = "dev.ftb.mods.ftblibrary.util.client.ClientUtils", remap = false)
//#endif
public abstract class ClientUtilsMixin {

    @Inject(method = "handleClick(Ljava/lang/String;Ljava/lang/String;)Z", at = @At("HEAD"), cancellable = true)
    private static void tasknh$open(String scheme, String path, CallbackInfoReturnable<Boolean> cir) {
        if ("custom".equals(scheme) && "tasknh:open_gui".equals(path)) {
            TaskClient.openWindow();
            cir.setReturnValue(true);
        }
    }
}
