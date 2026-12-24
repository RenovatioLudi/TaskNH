package gtnhqol.tasknh.mixin.ftb;

//#if 26.1.2
import dev.ftb.mods.ftblibrary.client.gui.input.MouseButton;
//#else
import dev.ftb.mods.ftblibrary.ui.input.MouseButton;
//#endif
import dev.ftb.mods.ftbquests.client.gui.quests.QuestScreen;
import dev.ftb.mods.ftbquests.quest.Quest;
import gtnhqol.tasknh.ftb.FtbTasks;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A right click on a quest by a player who cannot edit, who otherwise gets no menu. */
@Mixin(targets = "dev.ftb.mods.ftbquests.client.gui.quests.QuestButton", remap = false)
public abstract class QuestButtonMixin {

    @Shadow
    @Final
    Quest quest;

    @Shadow
    @Final
    protected QuestScreen questScreen;

    @Inject(method = "onClicked", at = @At("HEAD"), cancellable = true)
    private void tasknh$menu(MouseButton button, CallbackInfo ci) {
        if (FtbTasks.openMenu(questScreen, quest, button)) ci.cancel();
    }
}
