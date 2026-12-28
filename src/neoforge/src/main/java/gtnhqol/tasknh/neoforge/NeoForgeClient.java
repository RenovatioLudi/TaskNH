package gtnhqol.tasknh.neoforge;

import com.mojang.blaze3d.platform.InputConstants;
import gtnhqol.tasknh.TaskNH;
import gtnhqol.tasknh.client.TaskClient;
import gtnhqol.tasknh.client.map.XaeroMap;
import gtnhqol.tasknh.client.map.XaeroMinimap;
import gtnhqol.tasknh.net.Net;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
//#if <=1.21.1
import net.minecraft.resources.ResourceLocation;
//#else
import net.minecraft.resources.Identifier;
//#endif
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
//#if <=26.3
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
//#else
import net.neoforged.neoforge.client.event.RegisterHudLayersEvent;
//#endif
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
//#if >=26.1.2
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
//#else
import net.neoforged.neoforge.network.PacketDistributor;
//#endif
//#if <=26.3
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
//#else
import net.neoforged.neoforge.client.gui.VanillaHudLayers;
//#endif
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.common.NeoForge;

/** The NeoForge client entry point: the key, the HUD and the client end of the channel. */
@Mod(value = TaskNH.MODID, dist = Dist.CLIENT)
public final class NeoForgeClient {

    //#if <=1.21.1
    private static final String CATEGORY = TaskNH.CATEGORY;
    //#else
    private static final KeyMapping.Category CATEGORY =
            new KeyMapping.Category(Identifier.fromNamespaceAndPath(TaskNH.MODID, "main"));
    //#endif

    public NeoForgeClient(IEventBus modBus) {
        TaskClient.init(FMLPaths.CONFIGDIR.get());
        //#if <=26.2
        TaskClient.openKey = new KeyMapping(TaskNH.KEY_OPEN, KeyConflictContext.IN_GAME,
                InputConstants.Type.KEYSYM, InputConstants.UNKNOWN.getValue(), CATEGORY);
        //#else
        TaskClient.openKey = new KeyMapping(TaskNH.KEY_OPEN, KeyConflictContext.IN_GAME,
                InputConstants.Type.KEYBOARD, InputConstants.UNKNOWN.getValue(), CATEGORY);
        //#endif

        // Navigator's Action Key, for the map waypoint of a hovered task marker
        boolean maps = ModList.get().isLoaded("journeymap") || ModList.get().isLoaded("xaerominimap")
                || ModList.get().isLoaded("xaeroworldmap");
        if (maps) {
            //#if <=26.2
            TaskClient.actionKey = new KeyMapping(TaskNH.KEY_ACTION, KeyConflictContext.GUI,
                    InputConstants.Type.KEYSYM, InputConstants.KEY_DELETE, CATEGORY);
            //#else
            TaskClient.actionKey = new KeyMapping(TaskNH.KEY_ACTION, KeyConflictContext.GUI,
                    InputConstants.Type.KEYBOARD, InputConstants.KEY_DELETE, CATEGORY);
            //#endif
        }

        //#if <=1.21.1
        modBus.addListener((RegisterKeyMappingsEvent e) -> {
            e.register(TaskClient.openKey);
            if (TaskClient.actionKey != null) e.register(TaskClient.actionKey);
        });
        //#else
        modBus.addListener((RegisterKeyMappingsEvent e) -> {
            e.registerCategory(CATEGORY);
            e.register(TaskClient.openKey);
            if (TaskClient.actionKey != null) e.register(TaskClient.actionKey);
        });
        //#endif

        //#if >=26.1.2
        Net.toServer = data -> ClientPacketDistributor.sendToServer(new Net.Msg(data));
        //#else
        Net.toServer = data -> PacketDistributor.sendToServer(new Net.Msg(data));
        //#endif
        Net.serverHasMod = () -> {
            var connection = Minecraft.getInstance().getConnection();
            //#if >=26.1.2
            return connection != null && connection.hasChannel(Net.Msg.TYPE);
            //#else
            return connection != null && connection.hasChannel(Net.Msg.TYPE.id());
            //#endif
        };

        //#if <=1.21.1
        modBus.addListener((RegisterGuiLayersEvent e) -> e.registerBelow(VanillaGuiLayers.CHAT,
                ResourceLocation.fromNamespaceAndPath(TaskNH.MODID, "hud"), (g, delta) -> TaskClient.hud(g)));
        //#elif <=26.3
        modBus.addListener((RegisterGuiLayersEvent e) -> e.registerBelow(VanillaGuiLayers.CHAT,
                Identifier.fromNamespaceAndPath(TaskNH.MODID, "hud"), (g, delta) -> TaskClient.hud(g)));
        //#else
        modBus.addListener((RegisterHudLayersEvent e) -> e.registerBelow(VanillaHudLayers.CHAT,
                Identifier.fromNamespaceAndPath(TaskNH.MODID, "hud"), g -> TaskClient.hud(g)));
        //#endif

        if (ModList.get().isLoaded("xaerominimap")) XaeroMinimap.init();
        if (ModList.get().isLoaded("xaeroworldmap")) XaeroMap.init();
        if (maps) {
            NeoForge.EVENT_BUS.addListener((ScreenEvent.Render.Post e) ->
                    TaskClient.screenRendered(e.getScreen(), e.getGuiGraphics()));
            //#if <=1.21.1
            NeoForge.EVENT_BUS.addListener((ScreenEvent.KeyPressed.Pre e) -> {
                if (TaskClient.screenKey(e.getScreen(), e.getKeyCode())) e.setCanceled(true);
            });
            //#else
            NeoForge.EVENT_BUS.addListener((ScreenEvent.KeyPressed.Pre e) -> {
                if (TaskClient.screenKey(e.getScreen(), e.getKeyEvent().key())) e.setCanceled(true);
            });
            //#endif
            NeoForge.EVENT_BUS.addListener((ScreenEvent.MouseButtonPressed.Pre e) -> {
                if (TaskClient.screenClicked(e.getScreen(), e.getMouseX(), e.getMouseY(), e.getButton())) {
                    e.setCanceled(true);
                }
            });
        }

        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> TaskClient.tick());
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingIn e) -> TaskClient.joined());
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> TaskClient.disconnect());
    }
}
