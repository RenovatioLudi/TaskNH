package gtnhqol.tasknh.client.map;

import com.mojang.blaze3d.platform.InputConstants;
import gtnhqol.tasknh.TaskNH;
import gtnhqol.tasknh.client.ClientTasks;
import gtnhqol.tasknh.client.TaskClient;
import gtnhqol.tasknh.client.ui.Draw;
import gtnhqol.tasknh.data.Task;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import journeymap.api.v2.client.IClientAPI;
import journeymap.api.v2.client.IClientPlugin;
import journeymap.api.v2.client.display.IOverlayListener;
import journeymap.api.v2.client.display.MarkerOverlay;
import journeymap.api.v2.client.event.DisplayUpdateEvent;
import journeymap.api.v2.client.event.FullscreenDisplayEvent;
import journeymap.api.v2.client.event.FullscreenMapEvent;
import journeymap.api.v2.client.event.FullscreenRenderEvent;
import journeymap.api.v2.client.fullscreen.IThemeButton;
import journeymap.api.v2.client.model.MapImage;
import journeymap.api.v2.client.model.TextProperties;
import journeymap.api.v2.client.util.UIState;
//#if 1.21.1 26.1.2
import journeymap.api.v2.client.display.Context;
//#else
import journeymap.api.v2.common.Context;
//#endif
import journeymap.api.v2.common.JourneyMapPlugin;
import journeymap.api.v2.common.event.ClientEventRegistry;
import journeymap.api.v2.common.event.FullscreenEventRegistry;
import journeymap.api.v2.common.waypoint.Waypoint;
import journeymap.api.v2.common.waypoint.WaypointFactory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/**
 * Task markers on JourneyMap, with the values Navigator 1.2.0 gives TaskNH's layer on JourneyMap 6. Loaded only by
 * JourneyMap itself (the annotation on NeoForge and Forge, the "journeymap" entrypoint on Fabric).
 */
@JourneyMapPlugin(apiVersion = IClientAPI.API_VERSION)
public final class JourneyMapTasks implements IClientPlugin {

    private record Marker(MarkerOverlay overlay, UUID task) {
    }

    private final List<Marker> markers = new ArrayList<>();
    private IClientAPI api;
    private long revision = -1;
    /** The toggle as the markers were last drawn: Xaero's button turns it too. */
    private boolean active;
    private UUID hovered;
    private Screen fullscreen;
    private int zoom = -1;
    private Waypoint waypoint;
    private UUID waypointTask;

    @Override
    public String getModId() {
        return TaskNH.MODID;
    }

    @Override
    public void initialize(IClientAPI api) {
        this.api = api;
        FullscreenEventRegistry.ADDON_BUTTON_DISPLAY_EVENT.subscribe(TaskNH.MODID, this::addButton);
        FullscreenEventRegistry.FULLSCREEN_RENDER_EVENT.subscribe(TaskNH.MODID, this::render);
        FullscreenEventRegistry.FULLSCREEN_MAP_CLICK_EVENT.subscribe(TaskNH.MODID, this::click);
        ClientEventRegistry.DISPLAY_UPDATE_EVENT.subscribe(TaskNH.MODID, this::displayChanged);
        TaskClient.TICK.add(this::tick);
        TaskClient.MAP_SCREENS.add(new TaskClient.MapScreen() {
            @Override
            public boolean key(Screen screen, int key) {
                if (screen != fullscreen || hovered == null || !MapTasks.isActionKey(key)) return false;
                toggleWaypoint(ClientTasks.get(hovered));
                return true;
            }
        });
    }

    private void addButton(FullscreenDisplayEvent.AddonButtonDisplayEvent event) {
        event.getThemeButtonDisplay().addThemeToggleButton(
                Component.translatable("tasknh.map.button").getString(),
                Draw.texturePath("navigator/task_icon"), MapTasks.active, button -> toggle(button));
    }

    private void toggle(IThemeButton button) {
        MapTasks.active = !MapTasks.active;
        button.setToggled(MapTasks.active);
        refresh();
    }

    private void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            // the temporary waypoint goes with the world
            waypoint = null;
            waypointTask = null;
        }
        if (revision != ClientTasks.revision() || active != MapTasks.active) refresh();
    }

    private void refresh() {
        revision = ClientTasks.revision();
        active = MapTasks.active;
        api.removeAll(TaskNH.MODID, journeymap.api.v2.client.display.DisplayType.Marker);
        markers.clear();
        hovered = null;
        zoom = -1;
        if (!MapTasks.active) return;
        for (Task task : MapTasks.shown()) {
            MarkerOverlay overlay = marker(task);
            try {
                api.show(overlay);
                markers.add(new Marker(overlay, task.id));
            } catch (Exception e) {
                TaskNH.LOGGER.warn("tasknh: JourneyMap would not show a task marker", e);
            }
        }
    }

    private MarkerOverlay marker(Task task) {
        MapImage image = new MapImage(
                Draw.texturePath("navigator/marker_" + task.status.name().toLowerCase(Locale.ROOT)), 16, 16)
                .setDisplayWidth(16).setDisplayHeight(16).centerAnchors().setBlur(false);
        BlockPos at = new BlockPos(task.location.x, task.location.y, task.location.z);
        MarkerOverlay overlay = new MarkerOverlay(TaskNH.MODID, at, image);
        overlay.setDimension(MapTasks.dimension(task)).setOverlayGroupName("tasks")
                .setActiveUIs(Context.UI.Fullscreen, Context.UI.Minimap).setDisplayOrder(100);
        overlay.setLabel(task.title);
        overlay.setTitle(null);
        // zoom step 2 of Navigator's scale, where JourneyMap's zoom is 512 * 2^step
        overlay.getTextProperties().setColor(MapTasks.color(task.status)).setScale(1.2f).setBackgroundOpacity(0.35f)
                .setOffsetY(18).setMinZoom(2048).setActiveUIs(Context.UI.Fullscreen);
        UUID id = task.id;
        overlay.setOverlayListener(new IOverlayListener() {
            @Override
            public void onMouseMove(UIState state, Point2D.Double mouse, BlockPos pos) {
                hovered = id;
            }

            @Override
            public void onMouseOut(UIState state, Point2D.Double mouse, BlockPos pos) {
                if (id.equals(hovered)) hovered = null;
            }

            @Override
            public void onDeactivate(UIState state) {
                if (id.equals(hovered)) hovered = null;
            }
        });
        return overlay;
    }

    /** Navigator's zoom scaling: 1 to 2 for the icon over zoom steps 3 to 5, 1 to 2.5 for the title over 2 to 5. */
    private void render(FullscreenRenderEvent event) {
        fullscreen = event.getFullscreen().getScreen();
        UIState state = event.getFullscreen().getUiState();
        if (state.zoom != zoom && state.blockSize > 0) {
            zoom = state.zoom;
            double step = Math.log(state.blockSize) / Math.log(2);
            scale(interpolate(step, 1, 2, 3, 5), interpolate(step, 1, 2.5, 2, 5));
        }
        Task task = hovered == null ? null : ClientTasks.get(hovered);
        if (task != null) {
            // on JourneyMap 5, which GTNH ships, Navigator hands these lines to JourneyMap's own vanilla tooltip
            new Draw(event.getGraphics()).tooltip(
                    List.of(Component.literal(task.title), Component.literal(MapTasks.tooltipStatus(task))),
                    event.getMouseX(), event.getMouseY());
        }
    }

    private static double interpolate(double step, double min, double max, double from, double to) {
        return min + (max - min) * Math.max(0, Math.min(1, (step - from) / (to - from)));
    }

    private void scale(double icon, double title) {
        for (Marker marker : markers) {
            MapImage image = marker.overlay().getIcon();
            TextProperties text = marker.overlay().getTextProperties();
            image.setDisplayWidth(16 * icon).setDisplayHeight(16 * icon).centerAnchors();
            text.setScale((float) (1.2 * title)).setOffsetY((int) Math.round(18 * icon));
            marker.overlay().flagForRerender();
        }
    }

    /** The minimap shows the markers at their own size again once the full map closes. */
    private void displayChanged(DisplayUpdateEvent event) {
        if (event.uiState.ui == Context.UI.Fullscreen && !event.uiState.active) {
            fullscreen = null;
            hovered = null;
            zoom = -1;
            scale(1, 1);
        }
    }

    private void click(FullscreenMapEvent.ClickEvent event) {
        if (event.getStage() != FullscreenMapEvent.Stage.PRE || event.getButton() != InputConstants.MOUSE_BUTTON_LEFT
                || hovered == null || ClientTasks.get(hovered) == null) {
            return;
        }
        event.cancel();
        TaskClient.openTask(hovered);
    }

    /** One waypoint at a time: the Action Key on the task that has it removes it. */
    private void toggleWaypoint(Task task) {
        if (task == null || task.location == null) return;
        boolean had = waypoint != null && task.id.equals(waypointTask);
        if (waypoint != null) api.removeWaypoint(TaskNH.MODID, waypoint);
        waypoint = null;
        waypointTask = null;
        if (had) return;
        waypoint = WaypointFactory.createWaypoint(TaskNH.MODID,
                new BlockPos(task.location.x, task.location.y, task.location.z), task.title,
                MapTasks.dimension(task), false);
        waypoint.setColor(MapTasks.color(task.status));
        api.addWaypoint(TaskNH.MODID, waypoint);
        waypointTask = task.id;
    }
}
