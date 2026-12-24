package gtnhqol.tasknh.mixin.ftb;

//#if 26.1.2
import dev.ftb.mods.ftblibrary.client.gui.widget.ContextMenuItem;
//#else
import dev.ftb.mods.ftblibrary.ui.ContextMenuItem;
//#endif
import dev.ftb.mods.ftbquests.quest.QuestObjectBase;
import gtnhqol.tasknh.ftb.FtbTasks;
import java.util.List;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The right-click menu editors get on a quest. */
@Mixin(targets = "dev.ftb.mods.ftbquests.client.gui.ContextMenuBuilder", remap = false)
public abstract class ContextMenuBuilderMixin {

    @Shadow
    @Final
    private QuestObjectBase object;

    @Inject(method = "build", at = @At("RETURN"), cancellable = true)
    private void tasknh$add(CallbackInfoReturnable<List<ContextMenuItem>> cir) {
        cir.setReturnValue(FtbTasks.withEntry(cir.getReturnValue(), object));
    }
}
