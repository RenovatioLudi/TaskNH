package gtnhqol.tasknh.client.map;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import gtnhqol.tasknh.client.ClientTasks;
import gtnhqol.tasknh.client.TaskClient;
import gtnhqol.tasknh.client.ui.Draw;
import gtnhqol.tasknh.data.Task;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import xaero.map.WorldMap;
import xaero.map.element.MapElementRenderHandler;
import xaero.map.element.render.ElementReader;
import xaero.map.element.render.ElementRenderInfo;
import xaero.map.element.render.ElementRenderLocation;
import xaero.map.element.render.ElementRenderProvider;
import xaero.map.element.render.ElementRenderer;
import xaero.map.graphics.renderer.multitexture.MultiTextureRenderTypeRendererProvider;
import xaero.map.gui.GuiMap;
//#if <=1.21.1
import net.minecraft.client.gui.GuiGraphics;
//#else
import xaero.map.element.MapElementGraphics;
//#endif
//#if <=26.1.2
import net.minecraft.client.renderer.MultiBufferSource;
//#else
import xaero.lib.client.graphics.XaeroBufferProvider;
//#endif

/**
 * Task markers on Xaero's World Map: the "Tasks" button where Navigator puts its Xaero buttons, the marker, title,
 * tooltip, click and Action Key. Loaded only when Xaero's World Map is installed.
 */
public final class XaeroMap implements TaskClient.MapScreen {

    /** What the renderer keeps between its calls. */
    private static final class Context {
        ResourceKey<Level> dimension;
        Iterator<XaeroDraw.Marker> next;
        UUID hovered;
    }

    private final Context context = new Context();
    private MapElementRenderHandler added;
    private UUID hovered;

    public static void init() {
        XaeroMap map = new XaeroMap();
        TaskClient.MAP_SCREENS.add(map);
        TaskClient.TICK.add(map::tick);
    }

    private void tick() {
        if (WorldMap.mapElementRenderHandler != null && added != WorldMap.mapElementRenderHandler) {
            added = WorldMap.mapElementRenderHandler;
            added.add(new Markers(context));
        }
    }

    @Override
    public boolean key(Screen screen, int key) {
        if (!(screen instanceof GuiMap) || hovered == null || !MapTasks.isActionKey(key)) return false;
        Task task = ClientTasks.get(hovered);
        if (task != null) XaeroWaypoint.toggle(task);
        return true;
    }

    /** Navigator's button: 20 by 20 at the middle of the left edge, its 16 by 16 icon green while on. */
    private static boolean overButton(Screen screen, double mouseX, double mouseY) {
        int y = screen.height / 2 - 10;
        return mouseX >= 0 && mouseX < 20 && mouseY >= y && mouseY < y + 20;
    }

    @Override
    public void render(Screen screen, Draw d, int mouseX, int mouseY) {
        if (!(screen instanceof GuiMap)) return;
        boolean over = overButton(screen, mouseX, mouseY);
        int tint = MapTasks.active ? (over ? 0xFF80E680 : 0xFF96FC96) : (over ? 0xFFE6E6E6 : 0xFFFCFCFC);
        d.raise();
        d.texture(Draw.texturePath("navigator/task_icon"), 2, screen.height / 2 - 8 - (over ? 1 : 0), 16, 16, 0, 0,
                96, 96, 96, 96, tint);
        // the renderer marked it while this frame's map was drawn
        hovered = context.hovered;
        context.hovered = null;
        Task task = hovered == null ? null : ClientTasks.get(hovered);
        if (task != null) {
            MapTasks.drawTooltip(d, task, mouseX, mouseY);
        } else if (over) {
            d.tooltip(List.of(Component.translatable("tasknh.map.button")), mouseX, mouseY);
        }
    }

    @Override
    public boolean click(Screen screen, double mouseX, double mouseY, int button) {
        if (!(screen instanceof GuiMap) || button != InputConstants.MOUSE_BUTTON_LEFT) return false;
        if (overButton(screen, mouseX, mouseY)) {
            MapTasks.active = !MapTasks.active;
            return true;
        }
        if (hovered == null || ClientTasks.get(hovered) == null) return false;
        TaskClient.openTask(hovered);
        return true;
    }

    private static final class Markers extends ElementRenderer<XaeroDraw.Marker, Context, Markers> {

        private Markers(Context context) {
            super(context, new Provider(), new Reader());
        }

        @Override
        public boolean shouldRender(ElementRenderLocation location, boolean shadow) {
            return MapTasks.active;
        }

        @Override
        public boolean shouldBeDimScaled() {
            // the coordinates are already in the dimension the map shows
            return false;
        }

        @Override
        public int getOrder() {
            return 200;
        }

        //#if <=26.1.2
        @Override
        public void preRender(ElementRenderInfo info, MultiBufferSource.BufferSource buffers,
                MultiTextureRenderTypeRendererProvider types, boolean shadow) {
            context.dimension = info.mapDimension;
        }

        @Override
        public void postRender(ElementRenderInfo info, MultiBufferSource.BufferSource buffers,
                MultiTextureRenderTypeRendererProvider types, boolean shadow) {
        }
        //#else
        @Override
        public void preRender(ElementRenderInfo info, XaeroBufferProvider buffers,
                MultiTextureRenderTypeRendererProvider types, boolean shadow) {
            context.dimension = info.mapDimension;
        }

        @Override
        public void postRender(ElementRenderInfo info, XaeroBufferProvider buffers,
                MultiTextureRenderTypeRendererProvider types, boolean shadow) {
        }
        //#endif

        //#if <=1.21.1
        @Override
        public void renderElementShadow(XaeroDraw.Marker marker, boolean isHovered, float optionalScale,
                double partialX, double partialY, ElementRenderInfo info, GuiGraphics g,
                MultiBufferSource.BufferSource buffers, MultiTextureRenderTypeRendererProvider types) {
        }

        @Override
        public boolean renderElement(XaeroDraw.Marker marker, boolean isHovered, double depth, float optionalScale,
                double partialX, double partialY, ElementRenderInfo info, GuiGraphics g,
                MultiBufferSource.BufferSource buffers, MultiTextureRenderTypeRendererProvider types) {
        //#elif <=26.1.2
        @Override
        public void renderElementShadow(XaeroDraw.Marker marker, boolean isHovered, float optionalScale,
                double partialX, double partialY, ElementRenderInfo info, MapElementGraphics g,
                MultiBufferSource.BufferSource buffers, MultiTextureRenderTypeRendererProvider types) {
        }

        @Override
        public boolean renderElement(XaeroDraw.Marker marker, boolean isHovered, double depth, float optionalScale,
                double partialX, double partialY, ElementRenderInfo info, MapElementGraphics g,
                MultiBufferSource.BufferSource buffers, MultiTextureRenderTypeRendererProvider types) {
        //#else
        @Override
        public void renderElementShadow(XaeroDraw.Marker marker, boolean isHovered, float optionalScale,
                double partialX, double partialY, ElementRenderInfo info, MapElementGraphics g,
                XaeroBufferProvider buffers, MultiTextureRenderTypeRendererProvider types) {
        }

        @Override
        public boolean renderElement(XaeroDraw.Marker marker, boolean isHovered, double depth, float optionalScale,
                double partialX, double partialY, ElementRenderInfo info, MapElementGraphics g,
                XaeroBufferProvider buffers, MultiTextureRenderTypeRendererProvider types) {
        //#endif
            if (isHovered) context.hovered = marker.id();
            PoseStack pose = g.pose();
            pose.pushPose();
            pose.translate(partialX, partialY, 0);
            pose.scale(optionalScale, optionalScale, 1);
            g.fill(-8, -8, 8, 8, XaeroDraw.fill(marker.status()));
            int border = 0xB4FFFFFF;
            g.fill(-8, -7, -7, 7, border);
            g.fill(7, -7, 8, 7, border);
            g.fill(-8, -8, 8, -7, border);
            g.fill(-8, 7, 8, 8, border);
            // Navigator's labels: black at alpha 180 behind text at font scale 1.2
            pose.scale(1.2f, 1.2f, 1);
            var font = Minecraft.getInstance().font;
            String letter = XaeroDraw.letter(marker.status());
            int width = font.width(letter);
            int x = (int) Math.floor(-width / 2.0);
            int y = (int) Math.floor((-8 + (16 - 9 * 1.2) / 2) / 1.2);
            g.fill(x - 2, y - 2, x + width, y + 9, 0xB4000000);
            g.drawString(font, letter, x, y, 0xFFFFFFFF, true);
            // Navigator's zoom step 2 starts above 2 pixels a block
            if (info.scale > 2) {
                width = font.width(marker.title());
                x = (int) Math.floor(-width / 2.0);
                y = (int) Math.floor((-8 - 9 * 1.2 - 5) / 1.2);
                g.fill(x - 2, y - 2, x + width, y + 9, 0xB4000000);
                g.drawString(font, marker.title(), x, y, 0xFF000000 | MapTasks.color(marker.status()), true);
            }
            pose.popPose();
            return true;
        }
    }

    private static final class Provider extends ElementRenderProvider<XaeroDraw.Marker, Context> {

        /** Xaero knows the hovered element by identity, so an unchanged marker has to stay the same object. */
        private final Map<UUID, XaeroDraw.Marker> kept = new HashMap<>();

        @Override
        public void begin(ElementRenderLocation location, Context context) {
            List<XaeroDraw.Marker> markers = new ArrayList<>();
            var level = Minecraft.getInstance().level;
            ResourceKey<Level> dimension = context.dimension != null || level == null ? context.dimension
                    : level.dimension();
            if (MapTasks.active) {
                for (Task task : MapTasks.shown()) {
                    if (!MapTasks.dimension(task).equals(dimension)) continue;
                    XaeroDraw.Marker now = new XaeroDraw.Marker(task.id, task.location.x, task.location.y,
                            task.location.z, task.status, task.title);
                    markers.add(kept.merge(task.id, now, (old, fresh) -> old.equals(fresh) ? old : fresh));
                }
            }
            context.next = markers.iterator();
        }

        @Override
        public boolean hasNext(ElementRenderLocation location, Context context) {
            return context.next.hasNext();
        }

        @Override
        public XaeroDraw.Marker getNext(ElementRenderLocation location, Context context) {
            return context.next.next();
        }

        @Override
        public void end(ElementRenderLocation location, Context context) {
        }
    }

    private static final class Reader extends ElementReader<XaeroDraw.Marker, Context, Markers> {

        @Override
        public boolean isHidden(XaeroDraw.Marker marker, Context context) {
            return false;
        }

        /** Xaero's hover test only runs for elements that say they take the mouse. */
        @Override
        public boolean isInteractable(ElementRenderLocation location, XaeroDraw.Marker marker) {
            return true;
        }

        @Override
        public double getRenderX(XaeroDraw.Marker marker, Context context, float partial) {
            return marker.x() + 0.5;
        }

        @Override
        public double getRenderZ(XaeroDraw.Marker marker, Context context, float partial) {
            return marker.z() + 0.5;
        }

        @Override
        public int getInteractionBoxLeft(XaeroDraw.Marker marker, Context context, float partial) {
            return -8;
        }

        @Override
        public int getInteractionBoxRight(XaeroDraw.Marker marker, Context context, float partial) {
            return 8;
        }

        @Override
        public int getInteractionBoxTop(XaeroDraw.Marker marker, Context context, float partial) {
            return -8;
        }

        @Override
        public int getInteractionBoxBottom(XaeroDraw.Marker marker, Context context, float partial) {
            return 8;
        }

        @Override
        public int getRenderBoxLeft(XaeroDraw.Marker marker, Context context, float partial) {
            return -200;
        }

        @Override
        public int getRenderBoxRight(XaeroDraw.Marker marker, Context context, float partial) {
            return 200;
        }

        @Override
        public int getRenderBoxTop(XaeroDraw.Marker marker, Context context, float partial) {
            return -32;
        }

        @Override
        public int getRenderBoxBottom(XaeroDraw.Marker marker, Context context, float partial) {
            return 8;
        }

        @Override
        public int getLeftSideLength(XaeroDraw.Marker marker, Minecraft mc) {
            return 9;
        }

        @Override
        public String getMenuName(XaeroDraw.Marker marker) {
            return marker.title();
        }

        @Override
        public String getFilterName(XaeroDraw.Marker marker) {
            return marker.title();
        }

        @Override
        public int getMenuTextFillLeftPadding(XaeroDraw.Marker marker) {
            return 0;
        }

        @Override
        public int getRightClickTitleBackgroundColor(XaeroDraw.Marker marker) {
            return XaeroDraw.fill(marker.status());
        }

        @Override
        public boolean shouldScaleBoxWithOptionalScale() {
            return true;
        }
    }
}
