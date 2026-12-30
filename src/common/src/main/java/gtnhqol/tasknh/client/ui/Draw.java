package gtnhqol.tasknh.client.ui;

import gtnhqol.tasknh.TaskNH;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
//#if <=1.21.1
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
//#elif <=26.3
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
//#else
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.resources.Identifier;
//#endif

/** The drawing calls, spelled once for every version. Colours are ARGB. */
public final class Draw {

    //#if <=1.21.1
    private final GuiGraphics g;
    //#else
    private final GuiGraphicsExtractor g;
    //#endif
    public final Font font = Minecraft.getInstance().font;

    //#if <=1.21.1
    public Draw(GuiGraphics g) {
    //#else
    public Draw(GuiGraphicsExtractor g) {
    //#endif
        this.g = g;
    }

    //#if <=1.20.1
    public static ResourceLocation texturePath(String name) {
        return new ResourceLocation(TaskNH.MODID, "textures/" + name + ".png");
    }
    //#elif <=1.21.1
    public static ResourceLocation texturePath(String name) {
        return ResourceLocation.fromNamespaceAndPath(TaskNH.MODID, "textures/" + name + ".png");
    }
    //#else
    public static Identifier texturePath(String name) {
        return Identifier.fromNamespaceAndPath(TaskNH.MODID, "textures/" + name + ".png");
    }
    //#endif

    public void fill(int x, int y, int w, int h, int argb) {
        g.fill(x, y, x + w, y + h, argb);
    }

    public void gradient(int x, int y, int w, int h, int top, int bottom) {
        g.fillGradient(x, y, x + w, y + h, top, bottom);
    }

    /** A 1 px frame just inside the rectangle. */
    public void frame(int x, int y, int w, int h, int argb) {
        fill(x, y, w, 1, argb);
        fill(x, y + h - 1, w, 1, argb);
        fill(x, y + 1, 1, h - 2, argb);
        fill(x + w - 1, y + 1, 1, h - 2, argb);
    }

    /** The part (u, v, uw, vh) of a texW by texH texture, stretched to w by h and multiplied by the colour. */
    //#if <=1.21.1
    public void texture(ResourceLocation tex, int x, int y, int w, int h, int u, int v, int uw, int vh, int texW,
            int texH, int argb) {
        g.flush();
        RenderSystem.enableBlend();
        g.setColor((argb >> 16 & 255) / 255f, (argb >> 8 & 255) / 255f, (argb & 255) / 255f, (argb >>> 24) / 255f);
        g.blit(tex, x, y, w, h, u, v, uw, vh, texW, texH);
        g.setColor(1f, 1f, 1f, 1f);
    }
    //#elif <=26.3
    public void texture(Identifier tex, int x, int y, int w, int h, int u, int v, int uw, int vh, int texW,
            int texH, int argb) {
        g.blit(RenderPipelines.GUI_TEXTURED, tex, x, y, u, v, w, h, uw, vh, texW, texH, argb);
    }
    //#else
    public void texture(Identifier tex, int x, int y, int w, int h, int u, int v, int uw, int vh, int texW,
            int texH, int argb) {
        g.blit(GuiPipeline.TEXTURED, tex, x, y, u, v, w, h, uw, vh, texW, texH, argb);
    }
    //#endif

    public void text(String text, int x, int y, int argb, boolean shadow) {
        //#if <=1.21.1
        g.drawString(font, text, x, y, argb, shadow);
        //#else
        g.text(font, text, x, y, argb, shadow);
        //#endif
    }

    public void text(FormattedCharSequence text, int x, int y, int argb, boolean shadow) {
        //#if <=1.21.1
        g.drawString(font, text, x, y, argb, shadow);
        //#else
        g.text(font, text, x, y, argb, shadow);
        //#endif
    }

    public void item(ItemStack stack, int x, int y) {
        //#if <=1.21.1
        g.renderItem(stack, x, y);
        //#else
        g.item(stack, x, y);
        //#endif
    }

    /** The stack size text and durability bar, with {@code count} in place of the stack size when not null. */
    public void decorations(ItemStack stack, int x, int y, String count) {
        //#if <=1.21.1
        g.renderItemDecorations(font, stack, x, y, count);
        //#else
        g.itemDecorations(font, stack, x, y, count);
        //#endif
    }

    /** A player's face and hat layer, {@code size} wide. */
    public void head(String name, UUID id, int x, int y, int size) {
        Minecraft mc = Minecraft.getInstance();
        PlayerInfo info = mc.getConnection() == null ? null
                : id != null ? mc.getConnection().getPlayerInfo(id) : mc.getConnection().getPlayerInfo(name);
        //#if <=1.20.1
        ResourceLocation skin = info != null ? info.getSkinLocation() : Skins.of(name);
        //#elif <=1.21.1
        ResourceLocation skin = info != null ? info.getSkin().texture() : Skins.of(name);
        //#else
        Identifier skin = info != null ? info.getSkin().body().texturePath() : Skins.of(name);
        //#endif
        texture(skin, x, y, size, size, 8, 8, 8, 8, 64, 64, 0xFFFFFFFF);
        texture(skin, x, y, size, size, 40, 8, 8, 8, 64, 64, 0xFFFFFFFF);
    }

    public void scissor(int x, int y, int w, int h) {
        g.enableScissor(x, y, x + w, y + h);
    }

    public void unscissor() {
        g.disableScissor();
    }

    public void push() {
        //#if <=1.21.1
        g.pose().pushPose();
        //#else
        g.pose().pushMatrix();
        //#endif
    }

    public void pop() {
        //#if <=1.21.1
        g.pose().popPose();
        //#else
        g.pose().popMatrix();
        //#endif
    }

    public void translate(float x, float y) {
        //#if <=1.21.1
        g.pose().translate(x, y, 0);
        //#else
        g.pose().translate(x, y);
        //#endif
    }

    public void scale(float s) {
        //#if <=1.21.1
        g.pose().scale(s, s, 1);
        //#else
        g.pose().scale(s, s);
        //#endif
    }

    /** Raises what follows above items drawn so far (drag blocks, menus). */
    public void raise() {
        //#if <=1.21.1
        g.pose().translate(0, 0, 250);
        //#else
        g.nextStratum();
        //#endif
    }

    /**
     * ModularUI2's tooltip, which GTNH's TaskNH shows on its window: lines stay whole unless they do not fit beside
     * the mouse, the text has no shadow. Values from RichTooltip and GuiDraw.drawTooltipBackground.
     */
    public void windowTooltip(List<Component> lines, int mouseX, int mouseY) {
        int screenW = g.guiWidth();
        int screenH = g.guiHeight();
        List<FormattedCharSequence> text = wrap(lines, screenW);
        int w = Math.min(widest(text), screenW - 14);
        int x = mouseX + 12;
        if (x + w + 8 > screenW) {
            int room = screenW - 8 - x;
            if (screenW - mouseX < mouseX) {
                x = Math.max(8, x - 24 - w);
                room = mouseX - 20;
            }
            text = wrap(lines, room);
            w = widest(text);
        }
        int h = text.size() * 10 - 1;
        int y = Math.max(8, Math.min(mouseY - 12, screenH - 8 - h));
        push();
        raise();
        raise();
        int back = 0xF0100010;
        int top = 0x505000FF;
        int bottom = 0x5028007F;
        fill(x - 3, y - 4, w + 6, 1, back);
        fill(x - 3, y + h + 3, w + 6, 1, back);
        fill(x - 3, y - 3, w + 6, h + 6, back);
        fill(x - 4, y - 3, 1, h + 6, back);
        fill(x + w + 3, y - 3, 1, h + 6, back);
        gradient(x - 3, y - 2, 1, h + 4, top, bottom);
        gradient(x + w + 2, y - 2, 1, h + 4, top, bottom);
        fill(x - 3, y - 3, w + 6, 1, top);
        fill(x - 3, y + h + 2, w + 6, 1, bottom);
        for (int i = 0; i < text.size(); i++) text(text.get(i), x, y + i * 10, 0xFFFFFFFF, false);
        pop();
    }

    private List<FormattedCharSequence> wrap(List<Component> lines, int width) {
        List<FormattedCharSequence> wrapped = new ArrayList<>();
        for (Component line : lines) wrapped.addAll(font.split(line, width));
        return wrapped;
    }

    private int widest(List<FormattedCharSequence> lines) {
        int width = 0;
        for (FormattedCharSequence line : lines) width = Math.max(width, font.width(line));
        return width - 1;
    }

    /** A vanilla tooltip at the mouse, for the map screens. Lines are not wrapped, as in 1.7.10. */
    public void tooltip(List<Component> lines, int mouseX, int mouseY) {
        List<FormattedCharSequence> text = new ArrayList<>();
        for (Component line : lines) text.add(line.getVisualOrderText());
        //#if <=1.21.1
        g.renderTooltip(font, text, mouseX, mouseY);
        //#else
        g.setTooltipForNextFrame(font, text, mouseX, mouseY);
        //#endif
    }
}
