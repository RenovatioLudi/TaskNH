package gtnhqol.tasknh.client;

import com.mojang.blaze3d.platform.InputConstants;
import gtnhqol.tasknh.client.ui.Colors;
import gtnhqol.tasknh.client.ui.Draw;
import gtnhqol.tasknh.data.Task;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
//#if <=1.21.1
import net.minecraft.client.gui.GuiGraphics;
//#else
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
//#endif

/** Where the HUD goes and how much it shows (hud/HudSettingsScreen.java). Opened from the list's gear button. */
public final class HudSettingsScreen extends Screen {

    private static final int HANDLE_SIZE = 10;
    private static final int PANEL_W = 500;
    private static final int PANEL_H = 24;
    private static final int PANEL_PADDING = 6;
    private static final int SNAP_DISTANCE = 5;

    private boolean dragging;
    /** Fixed for the length of a drag so the handle does not jump. */
    private boolean handleBelow;
    private int dragOffsetX;
    private int dragOffsetY;
    private int dragAnchorX;
    private int dragAnchorY;
    private double guideX = Double.NaN;
    private double guideY = Double.NaN;

    public HudSettingsScreen() {
        super(Component.translatable("tasknh.gui.hud_settings.tooltip"));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    //#if <=1.20.1
    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        draw(new Draw(g));
    }
    //#elif <=1.21.1
    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        draw(new Draw(g));
    }
    //#elif <=26.3
    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        draw(new Draw(g));
    }
    //#else
    @Override
    public void extractBackground(GuiGraphicsExtractor g) {
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        draw(new Draw(g));
    }
    //#endif

    private void draw(Draw d) {
        // the list first, then everything of this screen over it, both above a map mod's minimap behind the screen
        d.push();
        d.raise();
        if (!TaskClient.guiHidden()) Hud.render(d);
        d.raise();
        d.fill(0, 0, width, height, Colors.OVERLAY);
        String hint = I18n.get("tasknh.hud.settings.hint");
        d.text(hint, (width - font.width(hint)) / 2, 6, Colors.GRAY, true);

        List<Task> shown = Hud.shown();
        Hud.Box pos = Hud.position(width, height, shown);
        double[] box = visibleBox();
        if (shown.isEmpty()) {
            d.fill(pos.x() - (int) Math.round(box[0]), pos.y() - (int) Math.round(box[0]),
                    (int) Math.round(box[1]), (int) Math.round(box[2]), Colors.HUD);
        }
        if (!dragging) updateHandleSide(pos);
        int[] handle = handleRect(pos);
        d.fill(handle[0], handle[1], handle[2], handle[3], Colors.HANDLE);
        // the all_directions icon of ModularUI2's icons.png
        d.texture(Draw.texturePath("gui/icons"), handle[0], handle[1], HANDLE_SIZE, HANDLE_SIZE, 144, 32, 16, 16,
                256, 256, 0xFFFFFFFF);

        if (!Double.isNaN(guideX)) d.fill(Math.min((int) guideX, width - 1), 0, 1, height, Colors.GREEN);
        if (!Double.isNaN(guideY)) d.fill(0, Math.min((int) guideY, height - 1), width, 1, Colors.GREEN);

        panel(d, -1, -1);
        d.pop();
    }

    /** The handle goes above the list, or below it when the list sits too close to the top edge. */
    private void updateHandleSide(Hud.Box pos) {
        handleBelow = pos.y() - (int) Math.round(visibleBox()[0]) < HANDLE_SIZE;
    }

    private int[] handleRect(Hud.Box pos) {
        double[] box = visibleBox();
        int left = pos.x() - (int) Math.round(box[0]);
        int top = pos.y() - (int) Math.round(box[0]);
        int y = handleBelow ? top + (int) Math.round(box[2]) : top - HANDLE_SIZE;
        return new int[] {left, y, (int) Math.round(box[1]), HANDLE_SIZE};
    }

    /**
     * Draws the control panel, or with a click position (and {@code d} null) applies the control under it. One walk for
     * both, so they cannot disagree.
     */
    private void panel(Draw d, int clickX, int clickY) {
        Pins.Hud cfg = ClientTasks.pins.hud();
        int px = (width - PANEL_W) / 2;
        int py = height - PANEL_H - PANEL_PADDING;
        boolean click = d == null;
        if (click && (clickY < py - 4 || clickY > py + PANEL_H + 4)) return;
        if (!click) d.fill(px - 4, py - 4, PANEL_W + 8, PANEL_H + 8, Colors.PANEL);

        int cx = px;
        for (int option = 0; option < 4; option++) {
            String key = new String[] {"scale", "checklist", "subtasks", "tasks"}[option];
            String name = I18n.get("tasknh.hud.settings." + key);
            if (!click) d.text(name, cx, py + 7, Colors.GRAY, true);
            cx += font.width(name) + 4;
            if (!click) {
                d.fill(cx, py + 2, 14, 20, Colors.BUTTON);
                d.text("-", cx + 4, py + 7, Colors.WHITE, true);
            } else if (clickX >= cx && clickX <= cx + 14) {
                step(option, -1);
                return;
            }
            cx += 16;
            String value = value(cfg, option);
            if (!click) d.text(value, cx, py + 7, Colors.WHITE, true);
            cx += font.width(value) + 4;
            if (!click) {
                d.fill(cx, py + 2, 14, 20, Colors.BUTTON);
                d.text("+", cx + 3, py + 7, Colors.WHITE, true);
            } else if (clickX >= cx && clickX <= cx + 14) {
                step(option, 1);
                return;
            }
            cx += 20;
        }

        for (int toggle = 0; toggle < 3; toggle++) {
            boolean on = toggle == 0 ? cfg.showBackground : cfg.hudVisible;
            String label = switch (toggle) {
                case 0 -> I18n.get("tasknh.hud.settings.bg", onOff(on));
                case 1 -> I18n.get("tasknh.hud.settings.hud", onOff(on));
                default -> I18n.get("tasknh.hud.settings.reset");
            };
            int w = font.width(label);
            if (!click) {
                d.fill(cx, py + 2, w + 8, 20, toggle == 2 ? Colors.BACKGROUND_DANGER : Colors.BUTTON);
                d.text(label, cx + 4, py + 7, toggle == 2 ? Colors.WHITE : on ? Colors.GREEN : Colors.GRAY, true);
            } else if (clickX >= cx && clickX <= cx + w + 8) {
                if (toggle == 0) cfg.showBackground = !cfg.showBackground;
                else if (toggle == 1) cfg.hudVisible = !cfg.hudVisible;
                else ClientTasks.pins.resetHud();
                return;
            }
            cx += w + 12;
        }
    }

    private static String onOff(boolean on) {
        return I18n.get(on ? "tasknh.hud.on" : "tasknh.hud.off");
    }

    private static String value(Pins.Hud cfg, int option) {
        return switch (option) {
            case 0 -> String.format(Locale.getDefault(), "%.2fx", cfg.scale);
            case 1 -> String.valueOf(cfg.maxChecklistShown);
            case 2 -> String.valueOf(cfg.maxSubtaskRowsShown);
            default -> String.valueOf(cfg.maxPinnedTasks);
        };
    }

    private static void step(int option, int direction) {
        Pins.Hud cfg = ClientTasks.pins.hud();
        switch (option) {
            case 0 -> cfg.scale = Math.max(0.5, Math.min(2.0, cfg.scale + 0.25 * direction));
            case 1 -> cfg.maxChecklistShown = Pins.clampLimit(cfg.maxChecklistShown + direction);
            case 2 -> cfg.maxSubtaskRowsShown = Pins.clampLimit(cfg.maxSubtaskRowsShown + direction);
            default -> cfg.maxPinnedTasks = Pins.clampLimit(cfg.maxPinnedTasks + direction);
        }
    }

    /** Padding, width and height of the box the player sees, in screen pixels. */
    private double[] visibleBox() {
        List<Task> shown = Hud.shown();
        double s = ClientTasks.pins.hud().scale;
        Hud.Box box = Hud.position(width, height, shown);
        return new double[] {Hud.PADDING * s, (box.width() + Hud.PADDING * 2) * s,
                (box.height() + Hud.PADDING * 2) * s};
    }

    /** Keeps the box on screen, snaps it if asked, returns the text start and sets guide[0] to the snap line or NaN. */
    private static int fitAxis(int start, double padBefore, double size, int screen, boolean snap, double[] guide) {
        double low = Math.max(0, Math.min(start - padBefore, screen - size));
        guide[0] = Double.NaN;
        if (snap) {
            if (low < SNAP_DISTANCE) {
                low = 0;
                guide[0] = 0;
            } else if (screen - size - low < SNAP_DISTANCE) {
                low = screen - size;
                guide[0] = screen;
            } else if (Math.abs(low + (size - screen) / 2.0) < SNAP_DISTANCE) {
                low = (screen - size) / 2;
                guide[0] = screen / 2.0;
            }
        }
        return (int) Math.round(low + padBefore);
    }

    /** Moves the list by whole pixels, kept on screen. */
    private void nudge(int dx, int dy) {
        Pins.Hud cfg = ClientTasks.pins.hud();
        Hud.Box pos = Hud.position(width, height, Hud.shown());
        double[] box = visibleBox();
        double[] unused = new double[1];
        int x = fitAxis(pos.x() + dx, box[0], box[1], width, false, unused);
        int y = fitAxis(pos.y() + dy, box[0], box[2], height, false, unused);
        cfg.offsetX = x - (pos.x() - cfg.offsetX);
        cfg.offsetY = y - (pos.y() - cfg.offsetY);
    }

    private boolean press(int mouseX, int mouseY, int button) {
        if (button != leftButton()) return false;
        Hud.Box pos = Hud.position(width, height, Hud.shown());
        updateHandleSide(pos);
        int[] handle = handleRect(pos);
        if (mouseX >= handle[0] && mouseX <= handle[0] + handle[2]
                && mouseY >= handle[1] && mouseY <= handle[1] + handle[3]) {
            dragging = true;
            dragOffsetX = mouseX - pos.x();
            dragOffsetY = mouseY - pos.y();
            dragAnchorX = pos.x() - ClientTasks.pins.hud().offsetX;
            dragAnchorY = pos.y() - ClientTasks.pins.hud().offsetY;
            return true;
        }
        panel(null, mouseX, mouseY);
        return true;
    }

    private boolean drag(int mouseX, int mouseY) {
        if (!dragging) return false;
        double[] box = visibleBox();
        boolean snap = !shiftDown();
        double[] guide = new double[1];
        int x = fitAxis(mouseX - dragOffsetX, box[0], box[1], width, snap, guide);
        guideX = guide[0];
        int y = fitAxis(mouseY - dragOffsetY, box[0], box[2], height, snap, guide);
        guideY = guide[0];
        ClientTasks.pins.hud().offsetX = x - dragAnchorX;
        ClientTasks.pins.hud().offsetY = y - dragAnchorY;
        return true;
    }

    /** Re-anchors to the quadrant the list's centre was dropped in. */
    private boolean release() {
        if (!dragging) return false;
        dragging = false;
        guideX = Double.NaN;
        guideY = Double.NaN;
        Pins.Hud cfg = ClientTasks.pins.hud();
        Hud.Box pos = Hud.position(width, height, Hud.shown());
        boolean left = pos.x() + pos.width() / 2 < width / 2;
        boolean top = pos.y() + pos.height() / 2 < height / 2;
        Pins.Anchor anchor = top ? left ? Pins.Anchor.TOP_LEFT : Pins.Anchor.TOP_RIGHT
                : left ? Pins.Anchor.BOTTOM_LEFT : Pins.Anchor.BOTTOM_RIGHT;
        cfg.anchor = anchor;
        cfg.offsetX = pos.x() - Hud.anchorX(anchor, width, Hud.scaled(pos.width()));
        cfg.offsetY = pos.y() - Hud.anchorY(anchor, height, Hud.scaled(pos.height()));
        ClientTasks.pins.save();
        return true;
    }

    private boolean key(int key) {
        if (key == InputConstants.KEY_LEFT) nudge(-1, 0);
        else if (key == InputConstants.KEY_RIGHT) nudge(1, 0);
        else if (key == InputConstants.KEY_UP) nudge(0, -1);
        else if (key == InputConstants.KEY_DOWN) nudge(0, 1);
        else return false;
        return true;
    }

    private static int leftButton() {
        //#if <=1.21.1
        return 0;
        //#else
        return InputConstants.MOUSE_BUTTON_LEFT;
        //#endif
    }

    private boolean shiftDown() {
        //#if <=1.21.1
        return hasShiftDown();
        //#else
        return minecraft.hasShiftDown();
        //#endif
    }

    //#if <=1.21.1
    @Override
    public boolean mouseClicked(double x, double y, int button) {
        return press((int) x, (int) y, button) || super.mouseClicked(x, y, button);
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        return drag((int) x, (int) y) || super.mouseDragged(x, y, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        return release() || super.mouseReleased(x, y, button);
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        return key(key) || super.keyPressed(key, scan, modifiers);
    }
    //#else
    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        return press((int) event.x(), (int) event.y(), event.button()) || super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        return drag((int) event.x(), (int) event.y()) || super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        return release() || super.mouseReleased(event);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        return key(event.key()) || super.keyPressed(event);
    }
    //#endif

    @Override
    public void removed() {
        ClientTasks.pins.save();
    }
}
