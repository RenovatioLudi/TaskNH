package gtnhqol.tasknh;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import org.spongepowered.asm.service.MixinService;

/** Adds the FTB mixins only where the FTB mods they change are installed. FTB has nothing after 26.1.2. */
public final class FtbMixinPlugin implements IMixinConfigPlugin {

    @Override
    public List<String> getMixins() {
        List<String> mixins = new ArrayList<>();
        // 1.20.1 and 1.21.1 keep ClientUtils in util.client, 26.1.2 in client.util
        if (installed("dev.ftb.mods.ftblibrary.util.client.ClientUtils")
                || installed("dev.ftb.mods.ftblibrary.client.util.ClientUtils")) {
            add(mixins, "ClientUtilsMixin");
        }
        if (installed("dev.ftb.mods.ftbquests.client.gui.ContextMenuBuilder")) {
            add(mixins, "ContextMenuBuilderMixin");
            add(mixins, "QuestButtonMixin");
        }
        return mixins;
    }

    private static boolean installed(String name) {
        try {
            MixinService.getService().getBytecodeProvider().getClassNode(name);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** The versions FTB never reached are built without these classes. */
    private static void add(List<String> mixins, String name) {
        if (FtbMixinPlugin.class.getResource("/gtnhqol/tasknh/mixin/ftb/" + name + ".class") != null) mixins.add(name);
    }

    @Override
    public void onLoad(String mixinPackage) {
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        return true;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }
}
