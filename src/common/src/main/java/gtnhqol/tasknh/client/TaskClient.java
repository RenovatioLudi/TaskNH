package gtnhqol.tasknh.client;

import com.google.gson.JsonObject;
import gtnhqol.tasknh.TaskNH;
import gtnhqol.tasknh.client.ui.Draw;
import gtnhqol.tasknh.net.Net;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
//#if <=1.21.1
import net.minecraft.client.gui.GuiGraphics;
//#else
import net.minecraft.client.gui.GuiGraphicsExtractor;
//#endif

/** The client side the loader modules hook up: the key, ticks, the server's messages and the HUD. */
public final class TaskClient {

    /** A map mod's hooks into its full screen map. */
    public interface MapScreen {
        default void render(Screen screen, Draw d, int mouseX, int mouseY) {
        }

        /** Whether the click was for us, so the screen must not get it. */
        default boolean click(Screen screen, double mouseX, double mouseY, int button) {
            return false;
        }

        /** Whether the key press was for us. */
        default boolean key(Screen screen, int key) {
            return false;
        }
    }

    /** Filled by the map integrations; the loader modules pass screen events on when a map mod is installed. */
    public static final List<MapScreen> MAP_SCREENS = new ArrayList<>();

    /** Set by the loader module before key registration. */
    public static KeyMapping openKey;
    /** Navigator's Action Key, registered only when a map mod is installed. */
    public static KeyMapping actionKey;
    /** What the map integrations do at the end of every client tick. */
    public static final List<Runnable> TICK = new ArrayList<>();
    private static boolean greeted;
    /** The connection we greeted. */
    private static Object greetedOn;

    private TaskClient() {
    }

    public static void init(Path configDir) {
        ClientTasks.pins = new Pins(configDir);
    }

    /** At the end of every client tick. */
    public static void tick() {
        TICK.forEach(Runnable::run);
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.getConnection() == null) return;
        // a disconnect task can be dropped while the client leaves, and a proxy can move us without one
        if (greeted && mc.getConnection() != greetedOn) disconnect();
        // the server waits for this before it sends anything, which it could not before the channels were agreed
        if (!greeted && Net.serverHasMod.getAsBoolean()) {
            greeted = true;
            greetedOn = mc.getConnection();
            Net.send(Net.message("hello"));
        }
        while (openKey != null && openKey.consumeClick()) {
            openWindow();
        }
        TaskScreen.tickPending();
    }

    /** After a screen was drawn. */
    //#if <=1.21.1
    public static void screenRendered(Screen screen, GuiGraphics g) {
    //#else
    public static void screenRendered(Screen screen, GuiGraphicsExtractor g) {
    //#endif
        if (MAP_SCREENS.isEmpty()) return;
        // 26.4's screen events leave the mouse out
        Minecraft mc = Minecraft.getInstance();
        //#if <=26.3
        int mouseX = (int) (mc.mouseHandler.xpos() * mc.getWindow().getGuiScaledWidth() / mc.getWindow().getScreenWidth());
        int mouseY = (int) (mc.mouseHandler.ypos() * mc.getWindow().getGuiScaledHeight()
                / mc.getWindow().getScreenHeight());
        //#else
        int mouseX = (int) mc.mouseHandler.getScaledXPos(mc.getWindow());
        int mouseY = (int) mc.mouseHandler.getScaledYPos(mc.getWindow());
        //#endif
        Draw d = new Draw(g);
        for (MapScreen map : MAP_SCREENS) map.render(screen, d, mouseX, mouseY);
    }

    /** Before a screen gets a mouse press; true keeps it from the screen. */
    public static boolean screenClicked(Screen screen, double mouseX, double mouseY, int button) {
        for (MapScreen map : MAP_SCREENS) {
            if (map.click(screen, mouseX, mouseY, button)) return true;
        }
        return false;
    }

    /** A key pressed while a screen is open; true keeps it from the screen. */
    public static boolean screenKey(Screen screen, int key) {
        for (MapScreen map : MAP_SCREENS) {
            if (map.key(screen, key)) return true;
        }
        return false;
    }

    /** Whether the server has TaskNH and knows we are here, without which there is no board. */
    public static boolean ready() {
        return greeted;
    }

    /** The task window, as the key and the sidebar button open it. */
    public static void openWindow() {
        if (greeted) TaskScreen.open(new ScreenData());
    }

    /** The window on one task, for a click on its map marker. */
    public static void openTask(UUID id) {
        ScreenData screen = new ScreenData();
        screen.selectTask(id);
        TaskScreen.open(screen);
    }

    /** Joining a server, or being moved to another one by a proxy: greet it afresh. */
    public static void joined() {
        disconnect();
    }

    /** Leaving a server or world. */
    public static void disconnect() {
        greeted = false;
        greetedOn = null;
        TaskScreen.open(null);
        ClientTasks.clear();
    }

    /** A message from the server, on the client thread. */
    public static void receive(byte[] data) {
        JsonObject message = Net.decode(data);
        if (message == null || Minecraft.getInstance().level == null) return;
        try {
            switch (message.get("t").getAsString()) {
                case "world" -> ClientTasks.setWorld(UUID.fromString(message.get("id").getAsString()));
                case "sync" -> {
                    // our own edit comes back unchanged, and rebuilding for it would make the window jump
                    if (ClientTasks.sync(message.getAsJsonArray("tasks"),
                            message.has("ack") ? message.get("ack").getAsLong() : 0)) {
                        TaskScreen.synced();
                    }
                }
                case "members" -> {
                    ClientTasks.members(message.getAsJsonArray("members"));
                    TaskScreen.synced();
                }
                case "open" -> {
                    ScreenData screen = new ScreenData();
                    if (message.has("task")) screen.selectTask(UUID.fromString(message.get("task").getAsString()));
                    TaskScreen.open(screen);
                }
                default -> TaskNH.LOGGER.warn("tasknh: unknown message {}", message.get("t"));
            }
        } catch (RuntimeException e) {
            TaskNH.LOGGER.warn("tasknh: could not handle a message", e);
        }
    }

    private static boolean showHud() {
        Minecraft mc = Minecraft.getInstance();
        //#if <=26.1.2
        Screen screen = mc.screen;
        //#else
        Screen screen = mc.gui.screen();
        //#endif
        // the settings screen draws the list itself: JourneyMap draws its minimap behind screens, after this layer
        return !guiHidden() && screen == null;
    }

    /** F1. */
    static boolean guiHidden() {
        Minecraft mc = Minecraft.getInstance();
        //#if <=26.1.2
        boolean hidden = mc.options.hideGui;
        //#else
        boolean hidden = mc.gui.hud.isHidden();
        //#endif
        return hidden;
    }

    /** The graphics of the frame whose HUD layer ran last; there is a new one every frame. */
    private static Object layerFrame;
    private static boolean mapDrawsLast;
    private static boolean leftForMap;

    /**
     * The HUD's own layer, under the chat. When JourneyMap drew its minimap later than this in the last frame (its
     * default), a HUD anchored at the top is left for {@link #afterMinimap} so it stays over the map, as in GTNH.
     */
    //#if <=1.21.1
    public static void hud(GuiGraphics g) {
    //#else
    public static void hud(GuiGraphicsExtractor g) {
    //#endif
        layerFrame = g;
        leftForMap = mapDrawsLast && ClientTasks.hudAtTop();
        mapDrawsLast = false;
        if (!leftForMap && showHud()) Hud.render(new Draw(g));
        //#if <=1.21.1
        g.flush(); // text is batched: draw it now, so it is under what the chat draws after it
        //#endif
    }

    //#if <=1.21.1
    public static void afterMinimap(GuiGraphics g) {
    //#else
    public static void afterMinimap(GuiGraphicsExtractor g) {
    //#endif
        if (g != layerFrame) return;
        mapDrawsLast = true;
        if (leftForMap && showHud()) {
            // above the map's own labels too, as GTNH's HUD is
            Draw d = new Draw(g);
            d.push();
            d.raise();
            Hud.render(d);
            d.pop();
        }
        leftForMap = false;
    }
}
