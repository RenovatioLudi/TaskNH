package gtnhqol.tasknh.fabric;

import com.mojang.blaze3d.platform.InputConstants;
import gtnhqol.tasknh.TaskNH;
import gtnhqol.tasknh.client.TaskClient;
import gtnhqol.tasknh.client.map.XaeroMap;
import gtnhqol.tasknh.client.map.XaeroMinimap;
import gtnhqol.tasknh.net.Net;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
//#if <=1.21.1
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
//#else
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.resources.Identifier;
//#endif
//#if <=1.20.1
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.network.FriendlyByteBuf;
//#endif
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;

/** The Fabric client entry point: the key, the HUD and the client end of the channel. */
public final class FabricClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        TaskClient.init(FabricLoader.getInstance().getConfigDir());
        int unbound = InputConstants.UNKNOWN.getValue();
        // Navigator's Action Key, for the map waypoint of a hovered task marker
        boolean maps = FabricLoader.getInstance().isModLoaded("journeymap")
                || FabricLoader.getInstance().isModLoaded("xaerominimap")
                || FabricLoader.getInstance().isModLoaded("xaeroworldmap");
        //#if <=1.21.1
        TaskClient.openKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(TaskNH.KEY_OPEN,
                InputConstants.Type.KEYSYM, unbound, TaskNH.CATEGORY));
        if (maps) {
            TaskClient.actionKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(TaskNH.KEY_ACTION,
                    InputConstants.Type.KEYSYM, InputConstants.KEY_DELETE, TaskNH.CATEGORY));
        }
        //#else
        KeyMapping.Category category =
                KeyMapping.Category.register(Identifier.fromNamespaceAndPath(TaskNH.MODID, "main"));
        //#endif
        //#if 26.1.2 26.2
        TaskClient.openKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(TaskNH.KEY_OPEN,
                InputConstants.Type.KEYSYM, unbound, category));
        if (maps) {
            TaskClient.actionKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(TaskNH.KEY_ACTION,
                    InputConstants.Type.KEYSYM, InputConstants.KEY_DELETE, category));
        }
        //#elif >=26.3
        TaskClient.openKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(TaskNH.KEY_OPEN,
                InputConstants.Type.KEYBOARD, unbound, category));
        if (maps) {
            TaskClient.actionKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(TaskNH.KEY_ACTION,
                    InputConstants.Type.KEYBOARD, InputConstants.KEY_DELETE, category));
        }
        //#endif

        //#if >=1.21.1
        Net.toServer = data -> ClientPlayNetworking.send(new Net.Msg(data));
        Net.serverHasMod = () -> ClientPlayNetworking.canSend(Net.Msg.TYPE);
        ClientPlayNetworking.registerGlobalReceiver(Net.Msg.TYPE,
                (payload, context) -> TaskClient.receive(payload.data()));
        //#else
        Net.toServer = data -> {
            FriendlyByteBuf buf = PacketByteBufs.create();
            buf.writeByteArray(data);
            ClientPlayNetworking.send(Net.CHANNEL, buf);
        };
        Net.serverHasMod = () -> ClientPlayNetworking.canSend(Net.CHANNEL);
        ClientPlayNetworking.registerGlobalReceiver(Net.CHANNEL, (mc, handler, buf, sender) -> {
            byte[] data = buf.readByteArray(); // read now: the buffer is released after this call
            mc.execute(() -> TaskClient.receive(data));
        });
        //#endif

        // 1.20.1 and 1.21.1 draw the HUD from fabric/mixin/HudBelowChatMixin
        //#if 26.1.2 26.2 26.3
        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT,
                Identifier.fromNamespaceAndPath(TaskNH.MODID, "hud"), (g, delta) -> TaskClient.hud(g));
        //#elif >=26.4
        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT,
                Identifier.fromNamespaceAndPath(TaskNH.MODID, "hud"), g -> TaskClient.hud(g));
        //#endif

        if (FabricLoader.getInstance().isModLoaded("xaerominimap")) XaeroMinimap.init();
        if (FabricLoader.getInstance().isModLoaded("xaeroworldmap")) XaeroMap.init();
        if (maps) {
            ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
                //#if <=1.21.1
                ScreenEvents.afterRender(screen).register((shown, g, mouseX, mouseY, delta) ->
                        TaskClient.screenRendered(shown, g));
                //#elif <=26.3
                ScreenEvents.afterExtract(screen).register((shown, g, mouseX, mouseY, delta) ->
                        TaskClient.screenRendered(shown, g));
                //#else
                ScreenEvents.afterExtract(screen).register(TaskClient::screenRendered);
                //#endif
                //#if <=1.21.1
                ScreenMouseEvents.allowMouseClick(screen).register((shown, mouseX, mouseY, button) ->
                        !TaskClient.screenClicked(shown, mouseX, mouseY, button));
                //#else
                ScreenMouseEvents.allowMouseClick(screen).register((shown, event) ->
                        !TaskClient.screenClicked(shown, event.x(), event.y(), event.button()));
                //#endif
                //#if <=1.21.1
                ScreenKeyboardEvents.allowKeyPress(screen).register((shown, key, scancode, modifiers) ->
                        !TaskClient.screenKey(shown, key));
                //#else
                ScreenKeyboardEvents.allowKeyPress(screen).register((shown, event) ->
                        !TaskClient.screenKey(shown, event.key()));
                //#endif
            });
        }

        ClientTickEvents.END_CLIENT_TICK.register(mc -> TaskClient.tick());
        ClientPlayConnectionEvents.JOIN.register((handler, sender, mc) -> mc.execute(TaskClient::joined));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, mc) -> mc.execute(TaskClient::disconnect));
    }
}
