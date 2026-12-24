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
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.EventPriority;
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
        hudBelowChat(modBus);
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

    //#if >26.3
    /**
     * NeoForge renamed its GUI layers to HUD layers during the 26.4 betas. The same jar has to load on builds from
     * before and after, so the event, the layer names and the layer type are looked up by whichever name is there.
     */
    private static void hudBelowChat(IEventBus modBus) {
        try {
            Class<? extends Event> event = renamed("event.Register%sLayersEvent").asSubclass(Event.class);
            Object chat = renamed("gui.Vanilla%sLayers").getField("CHAT").get(null);
            Method register = null;
            for (Method method : event.getMethods()) {
                if (method.getName().equals("registerBelow") && method.getParameterCount() == 3) register = method;
            }
            if (register == null) throw new NoSuchMethodException(event.getName() + ".registerBelow");
            Method below = register;
            InvocationHandler draw = (proxy, method, args) -> {
                if (method.getDeclaringClass() == Object.class) {
                    return switch (method.getName()) {
                        case "equals" -> proxy == args[0];
                        case "hashCode" -> System.identityHashCode(proxy);
                        default -> TaskNH.MODID + " hud";
                    };
                }
                if (method.isDefault()) return InvocationHandler.invokeDefault(proxy, method, args);
                TaskClient.hud((GuiGraphicsExtractor) args[0]);
                return null;
            };
            Object layer = Proxy.newProxyInstance(NeoForgeClient.class.getClassLoader(),
                    new Class<?>[] {register.getParameterTypes()[2]}, draw);
            Identifier id = Identifier.fromNamespaceAndPath(TaskNH.MODID, "hud");
            modBus.addListener(EventPriority.NORMAL, false, event, e -> {
                try {
                    below.invoke(e, chat, id, layer);
                } catch (ReflectiveOperationException ex) {
                    throw new IllegalStateException("tasknh: could not add the HUD layer", ex);
                }
            });
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("tasknh: NeoForge's HUD layers are not as expected", e);
        }
    }

    /** The class under its newer "Hud" name, else under the older "Gui" one. {@code %s} stands for that word. */
    private static Class<?> renamed(String name) throws ClassNotFoundException {
        String full = "net.neoforged.neoforge.client." + name;
        try {
            return Class.forName(String.format(full, "Hud"));
        } catch (ClassNotFoundException e) {
            return Class.forName(String.format(full, "Gui"));
        }
    }
    //#endif
}
