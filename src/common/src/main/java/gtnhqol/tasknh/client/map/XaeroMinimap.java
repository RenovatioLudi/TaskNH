package gtnhqol.tasknh.client.map;

import com.mojang.blaze3d.vertex.PoseStack;
import gtnhqol.tasknh.client.TaskClient;
import gtnhqol.tasknh.data.Task;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import xaero.common.HudMod;
import xaero.common.graphics.renderer.multitexture.MultiTextureRenderTypeRendererProvider;
import xaero.hud.minimap.element.render.MinimapElementReader;
import xaero.hud.minimap.element.render.MinimapElementRenderInfo;
import xaero.hud.minimap.element.render.MinimapElementRenderLocation;
import xaero.hud.minimap.element.render.MinimapElementRenderProvider;
import xaero.hud.minimap.element.render.MinimapElementRenderer;
import xaero.hud.minimap.element.render.over.MinimapElementOverMapRendererHandler;
//#if <=1.21.1
import net.minecraft.client.gui.GuiGraphics;
//#else
import xaero.hud.minimap.element.render.MinimapElementGraphics;
//#endif
//#if <=26.1.2
import net.minecraft.client.renderer.MultiBufferSource;
//#else
import xaero.lib.client.graphics.XaeroBufferProvider;
//#endif

/** Task markers on Xaero's Minimap while the "Tasks" button is on. Loaded only when Xaero's Minimap is installed. */
public final class XaeroMinimap {

    /** What the renderer keeps between its calls. */
    private static final class Context {
        ResourceKey<Level> dimension;
        Iterator<XaeroDraw.Marker> next;
    }

    private static MinimapElementOverMapRendererHandler added;

    private XaeroMinimap() {
    }

    public static void init() {
        XaeroWaypoint.minimap = true;
        TaskClient.TICK.add(XaeroMinimap::tick);
    }

    private static void tick() {
        if (HudMod.INSTANCE == null || HudMod.INSTANCE.getMinimap() == null) return;
        MinimapElementOverMapRendererHandler handler = HudMod.INSTANCE.getMinimap().getOverMapRendererHandler();
        if (handler != null && handler != added) {
            added = handler;
            handler.add(new Markers(new Context()));
        }
    }

    private static final class Markers extends MinimapElementRenderer<XaeroDraw.Marker, Context> {

        private Markers(Context context) {
            super(new Reader(), new Provider(), context);
        }

        @Override
        public boolean shouldRender(MinimapElementRenderLocation location) {
            return MapTasks.active;
        }

        //#if <=26.1.2
        @Override
        public void preRender(MinimapElementRenderInfo info, MultiBufferSource.BufferSource buffers,
                MultiTextureRenderTypeRendererProvider types) {
            context.dimension = info.mapDimension;
        }

        @Override
        public void postRender(MinimapElementRenderInfo info, MultiBufferSource.BufferSource buffers,
                MultiTextureRenderTypeRendererProvider types) {
        }
        //#else
        @Override
        public void preRender(MinimapElementRenderInfo info, XaeroBufferProvider buffers,
                MultiTextureRenderTypeRendererProvider types) {
            context.dimension = info.mapDimension;
        }

        @Override
        public void postRender(MinimapElementRenderInfo info, XaeroBufferProvider buffers,
                MultiTextureRenderTypeRendererProvider types) {
        }
        //#endif

        //#if <=1.21.1
        @Override
        public boolean renderElement(XaeroDraw.Marker marker, boolean highlighted, boolean outOfBounds, double depth,
                float optionalScale, double partialX, double partialY, MinimapElementRenderInfo info, GuiGraphics g,
                MultiBufferSource.BufferSource buffers) {
        //#elif <=26.1.2
        @Override
        public boolean renderElement(XaeroDraw.Marker marker, boolean highlighted, boolean outOfBounds, double depth,
                float optionalScale, double partialX, double partialY, MinimapElementRenderInfo info,
                MinimapElementGraphics g, MultiBufferSource.BufferSource buffers) {
        //#else
        @Override
        public boolean renderElement(XaeroDraw.Marker marker, boolean highlighted, boolean outOfBounds, double depth,
                float optionalScale, double partialX, double partialY, MinimapElementRenderInfo info,
                MinimapElementGraphics g, XaeroBufferProvider buffers) {
        //#endif
            if (outOfBounds) return false;
            PoseStack pose = g.pose();
            pose.pushPose();
            pose.translate(partialX, partialY, 0);
            // the minimap draws in GUI units; the world map's marker is 16 screen pixels, and so is this one
            float pixel = optionalScale / (float) Minecraft.getInstance().getWindow().getGuiScale();
            pose.scale(pixel, pixel, 1);
            g.fill(-8, -8, 8, 8, XaeroDraw.fill(marker.status()));
            int border = 0xB4FFFFFF;
            g.fill(-8, -7, -7, 7, border);
            g.fill(7, -7, 8, 7, border);
            g.fill(-8, -8, 8, -7, border);
            g.fill(-8, 7, 8, 8, border);
            pose.scale(1.2f, 1.2f, 1);
            var font = Minecraft.getInstance().font;
            String letter = XaeroDraw.letter(marker.status());
            int width = font.width(letter);
            int x = (int) Math.floor(-width / 2.0);
            int y = (int) Math.floor((-8 + (16 - 9 * 1.2) / 2) / 1.2);
            g.fill(x - 2, y - 2, x + width, y + 9, 0xB4000000);
            g.drawString(font, letter, x, y, 0xFFFFFFFF, true);
            pose.popPose();
            return true;
        }
    }

    private static final class Provider extends MinimapElementRenderProvider<XaeroDraw.Marker, Context> {

        @Override
        public void begin(MinimapElementRenderLocation location, Context context) {
            List<XaeroDraw.Marker> markers = new ArrayList<>();
            var level = Minecraft.getInstance().level;
            ResourceKey<Level> dimension = context.dimension != null || level == null ? context.dimension
                    : level.dimension();
            if (MapTasks.active) {
                for (Task task : MapTasks.shown()) {
                    if (!MapTasks.dimension(task).equals(dimension)) continue;
                    markers.add(new XaeroDraw.Marker(task.id, task.location.x, task.location.y, task.location.z,
                            task.status, task.title));
                }
            }
            context.next = markers.iterator();
        }

        @Override
        public boolean hasNext(MinimapElementRenderLocation location, Context context) {
            return context.next.hasNext();
        }

        @Override
        public XaeroDraw.Marker getNext(MinimapElementRenderLocation location, Context context) {
            return context.next.next();
        }

        @Override
        public void end(MinimapElementRenderLocation location, Context context) {
        }
    }

    private static final class Reader extends MinimapElementReader<XaeroDraw.Marker, Context> {

        @Override
        public boolean isHidden(XaeroDraw.Marker marker, Context context) {
            return false;
        }

        @Override
        public double getRenderX(XaeroDraw.Marker marker, Context context, float partial) {
            return marker.x() + 0.5;
        }

        @Override
        public double getRenderY(XaeroDraw.Marker marker, Context context, float partial) {
            return marker.y();
        }

        @Override
        public double getRenderZ(XaeroDraw.Marker marker, Context context, float partial) {
            return marker.z() + 0.5;
        }

        @Override
        public double getCoordinateScale(XaeroDraw.Marker marker, Context context, MinimapElementRenderInfo info) {
            // the task is in the dimension the minimap shows, so no nether scaling applies
            return info.backgroundCoordinateScale;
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
            return -8;
        }

        @Override
        public int getRenderBoxRight(XaeroDraw.Marker marker, Context context, float partial) {
            return 8;
        }

        @Override
        public int getRenderBoxTop(XaeroDraw.Marker marker, Context context, float partial) {
            return -8;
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
