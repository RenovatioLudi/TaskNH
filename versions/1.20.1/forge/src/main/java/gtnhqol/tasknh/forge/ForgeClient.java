package gtnhqol.tasknh.forge;

import com.mojang.blaze3d.platform.InputConstants;
import gtnhqol.tasknh.TaskNH;
import gtnhqol.tasknh.client.TaskClient;
import gtnhqol.tasknh.client.map.XaeroMap;
import gtnhqol.tasknh.client.map.XaeroMinimap;
import gtnhqol.tasknh.net.Net;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.loading.FMLPaths;

/** The client half of the entry point; only {@link ForgeEntry} calls it, and only on the client. */
final class ForgeClient {

    private ForgeClient() {
    }

    static void init(IEventBus modBus) {
        TaskClient.init(FMLPaths.CONFIGDIR.get());
        TaskClient.openKey = new KeyMapping(TaskNH.KEY_OPEN, KeyConflictContext.IN_GAME,
                InputConstants.Type.KEYSYM, InputConstants.UNKNOWN.getValue(), TaskNH.CATEGORY);
        // Navigator's Action Key, for the map waypoint of a hovered task marker
        boolean maps = ModList.get().isLoaded("journeymap") || ModList.get().isLoaded("xaerominimap")
                || ModList.get().isLoaded("xaeroworldmap");
        if (maps) {
            TaskClient.actionKey = new KeyMapping(TaskNH.KEY_ACTION, KeyConflictContext.GUI,
                    InputConstants.Type.KEYSYM, InputConstants.KEY_DELETE, TaskNH.CATEGORY);
        }
        modBus.addListener((RegisterKeyMappingsEvent e) -> {
            e.register(TaskClient.openKey);
            if (TaskClient.actionKey != null) e.register(TaskClient.actionKey);
        });
        modBus.addListener((RegisterGuiOverlaysEvent e) -> e.registerBelow(VanillaGuiOverlay.CHAT_PANEL.id(), "hud",
                (gui, g, partialTick, width, height) -> {
                    // GUI depth is tested and the chat sits at our depth: move back so chat covers the item icons too
                    g.pose().pushPose();
                    g.pose().translate(0, 0, -250);
                    TaskClient.hud(g);
                    g.pose().popPose();
                }));

        Net.toServer = ForgeNet::sendToServer;
        Net.serverHasMod = ForgeNet::serverHasChannel;

        if (ModList.get().isLoaded("xaerominimap")) XaeroMinimap.init();
        if (ModList.get().isLoaded("xaeroworldmap")) XaeroMap.init();
        if (maps) {
            MinecraftForge.EVENT_BUS.addListener((ScreenEvent.Render.Post e) ->
                    TaskClient.screenRendered(e.getScreen(), e.getGuiGraphics()));
            MinecraftForge.EVENT_BUS.addListener((ScreenEvent.KeyPressed.Pre e) -> {
                if (TaskClient.screenKey(e.getScreen(), e.getKeyCode())) e.setCanceled(true);
            });
            MinecraftForge.EVENT_BUS.addListener((ScreenEvent.MouseButtonPressed.Pre e) -> {
                if (TaskClient.screenClicked(e.getScreen(), e.getMouseX(), e.getMouseY(), e.getButton())) {
                    e.setCanceled(true);
                }
            });
        }

        MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent e) -> {
            if (e.phase == TickEvent.Phase.END) TaskClient.tick();
        });
        MinecraftForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingIn e) -> TaskClient.joined());
        MinecraftForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> TaskClient.disconnect());
    }
}
