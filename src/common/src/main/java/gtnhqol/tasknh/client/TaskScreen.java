package gtnhqol.tasknh.client;

import com.mojang.blaze3d.platform.InputConstants;
import gtnhqol.tasknh.client.ui.Draw;
import gtnhqol.tasknh.client.ui.Host;
import gtnhqol.tasknh.client.ui.ScrollPane;
import gtnhqol.tasknh.client.ui.Slot;
import gtnhqol.tasknh.client.ui.Style;
import gtnhqol.tasknh.client.ui.TextField;
import gtnhqol.tasknh.client.ui.Widget;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
//#if <=1.21.1
import net.minecraft.client.gui.GuiGraphics;
//#else
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
//#endif

/**
 * TaskNH's window (gui/TaskNHGui.java): 380 wide, the list page or the detail page. It is a container screen with an
 * empty menu, so NEI and JEI put their panels beside it.
 */
public final class TaskScreen extends AbstractContainerScreen<BoardMenu> implements Host {

    static final int WINDOW_W = 380;
    static final int PADDING = 6;

    /** A window asked for and not shown yet; opened on the next client tick. */
    private static ScreenData pending;

    ScreenData data;
    private Widget root;
    /** The row menu, drawn over everything. */
    private Widget menu;
    /** The page's scrolling list, or null. */
    ScrollPane pane;
    private ListPage list;
    private Widget hoveredWidget;
    private TextField focusedField;
    /** A text field the recipe viewer and the game's text input see while one of ours has the keyboard. */
    private EditBox textInput;
    private boolean selecting;
    private boolean rebuild;
    private String refocus;
    /** The server changed the tasks: rebuild once nothing is held. */
    private boolean stale;
    /** The next rebuild comes from the server, so the field being typed in keeps its text and the keyboard. */
    private boolean keepTyping;
    /** The task the window was last built for. */
    private UUID builtFor;
    /** The text field whose scrollbar is being dragged. */
    private TextField barField;
    private int ticks;

    private TaskScreen(ScreenData data) {
        //#if <=1.21.1
        super(new BoardMenu(), Minecraft.getInstance().player.getInventory(), Component.literal("TaskNH"));
        imageWidth = WINDOW_W;
        //#else
        super(new BoardMenu(), Minecraft.getInstance().player.getInventory(), Component.literal("TaskNH"), WINDOW_W,
                windowHeight(Minecraft.getInstance().getWindow().getGuiScaledHeight()));
        //#endif
        this.data = data;
    }

    private static int windowHeight(int screenHeight) {
        return Math.min(580, (int) (screenHeight * 0.9));
    }

    // ---- opening ----

    static void open(ScreenData data) {
        pending = data;
    }

    /** Shows a window asked for since the last tick. */
    static void tickPending() {
        ScreenData data = pending;
        if (data == null) return;
        pending = null;
        TaskScreen shown = current();
        if (shown != null) {
            shown.data = data;
            shown.rebuild();
        } else {
            leaveContainer();
            setScreen(new TaskScreen(data));
        }
    }

    /**
     * The window can open over a chest or the inventory (the FTB sidebar button). Swapping screens alone would leave
     * that container open on the server, which then ignores clicks in the player's own inventory.
     */
    private static void leaveContainer() {
        Minecraft mc = Minecraft.getInstance();
        //#if <=26.1.2
        Screen screen = mc.screen;
        //#else
        Screen screen = mc.gui.screen();
        //#endif
        if (screen instanceof AbstractContainerScreen<?> && mc.player != null) mc.player.closeContainer();
    }

    static TaskScreen current() {
        //#if <=26.1.2
        Screen screen = Minecraft.getInstance().screen;
        //#else
        Screen screen = Minecraft.getInstance().gui.screen();
        //#endif
        return screen instanceof TaskScreen tasks ? tasks : null;
    }

    static void setScreen(Screen screen) {
        //#if <=26.1.2
        Minecraft.getInstance().setScreen(screen);
        //#else
        Minecraft.getInstance().gui.setScreen(screen);
        //#endif
    }

    /** The team's tasks or members changed: show them. */
    static void synced() {
        TaskScreen shown = current();
        if (shown != null) shown.stale = true;
    }

    // ---- building ----

    @Override
    protected void init() {
        super.init();
        //#if <=1.21.1
        imageHeight = windowHeight(height);
        //#endif
        leftPos = (width - WINDOW_W) / 2;
        topPos = (height - windowHeight(height)) / 2;
        build();
    }

    /** Lays the window out again before it is next drawn. */
    void rebuild() {
        rebuild = true;
    }

    /** Rebuilds, then gives the field named {@code key} the focus again. */
    void rebuild(String key) {
        rebuild = true;
        refocus = key;
    }

    private void build() {
        rebuild = false;
        TextField typing = keepTyping && focusedField != null && focusedField.key != null ? focusedField : null;
        keepTyping = false;
        if (typing == null) setFocusedField(null);
        // what is typed in the two add fields stays for as long as the same task is shown
        List<TextField> drafts = new ArrayList<>();
        if (root != null && builtFor != null && builtFor.equals(data.selected)) {
            for (String key : new String[] {"addSubtask", "addChecklist"}) {
                TextField draft = find(root, key);
                if (draft != null) drafts.add(draft);
            }
        }
        builtFor = data.selected;
        menu = null;
        pane = null;
        list = null;
        hoveredWidget = null;
        selecting = false;
        barField = null;
        root = new Widget(0, 0, width, height);
        int windowH = windowHeight(height);
        if (data.createMode || data.selected != null) {
            DetailPage.build(this, root, leftPos, topPos, windowH);
        } else {
            list = new ListPage(this, root, leftPos, topPos, windowH);
        }
        for (TextField draft : drafts) {
            TextField field = find(root, draft.key);
            if (field != null) field.resume(draft);
        }
        if (typing != null) {
            TextField field = find(root, typing.key);
            if (field != null) field.resume(typing);
            focusedField = field;
            if (field == null) setFocused(null);
        }
        if (refocus != null) {
            TextField field = find(root, refocus);
            refocus = null;
            if (field != null) {
                setFocusedField(field);
                if (field.selectOnOpen) field.selectAll();
            }
        }
    }

    private static TextField find(Widget at, String key) {
        if (at instanceof TextField field && key.equals(field.key)) return field;
        for (Widget child : at.children) {
            TextField found = find(child, key);
            if (found != null) return found;
        }
        return null;
    }

    /** Rebuilds for a change from the server, unless that would drop what the player is holding. */
    private void refresh() {
        if (stale && !rebuild && menu == null && barField == null && (list == null || !list.dragging())
                && (pane == null || !pane.dragging())) {
            keepTyping = true;
            rebuild = true;
        }
        if (rebuild) {
            stale = false;
            build();
        }
    }

    private void prepare(int mouseX, int mouseY) {
        refresh();
        if (list != null) list.frame(mouseX, mouseY);
        if (list != null && list.dragging()) {
            hoveredWidget = null;
        } else if (menu != null && menu.contains(mouseX, mouseY)) {
            hoveredWidget = menu.hit(mouseX, mouseY);
        } else {
            hoveredWidget = root.hit(mouseX, mouseY);
        }
    }

    // ---- drawing ----

    /**
     * FTB Library adds its buttons to the top left of every container screen, which at small window sizes is on top of
     * this window's tabs. No sidebar sits over the window in GTNH, so they are taken off this one.
     */
    private void removeSidebar() {
        for (GuiEventListener child : List.copyOf(children())) {
            if (child.getClass().getName().startsWith("dev.ftb.mods.ftblibrary.sidebar.")) removeWidget(child);
        }
    }

    private void content(Draw d, int mouseX, int mouseY) {
        removeSidebar();
        prepare(mouseX, mouseY);
        Style.panel(d, leftPos, topPos, WINDOW_W, windowHeight(height));
        root.draw(d, this);
    }

    private void overlay(Draw d, int mouseX, int mouseY) {
        if (list != null && list.dragging()) {
            list.drawDrag(d, mouseX, mouseY, topPos);
            return;
        }
        if (menu != null) {
            d.push();
            d.raise();
            menu.draw(d, this);
            d.pop();
        }
        for (Widget at = hoveredWidget; at != null; at = at.parent) {
            if (at.tooltip == null) continue;
            List<Component> lines = at.tooltip.get();
            if (!lines.isEmpty()) d.windowTooltip(lines, mouseX, mouseY);
            break;
        }
    }

    //#if <=1.20.1
    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        super.render(g, mouseX, mouseY, partialTick);
        overlay(new Draw(g), mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        content(new Draw(g), mouseX, mouseY);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
    }
    //#elif <=1.21.1
    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // vanilla's own call, not the same fill by hand: NEI draws its panels from it on Fabric
        renderTransparentBackground(g);
        content(new Draw(g), mouseX, mouseY);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        overlay(new Draw(g), mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
    }
    //#elif <=26.3
    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        extractTransparentBackground(g);
        content(new Draw(g), mouseX, mouseY);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(g, mouseX, mouseY, partialTick);
        overlay(new Draw(g), mouseX, mouseY);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
    }
    //#else
    @Override
    public void extractBackground(GuiGraphicsExtractor g) {
        extractTransparentBackground(g);
        content(new Draw(g), g.mouseX(), g.mouseY());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        super.extractRenderState(g);
        overlay(new Draw(g), g.mouseX(), g.mouseY());
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g) {
    }
    //#endif

    @Override
    protected void containerTick() {
        ticks++;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        setScreen(null);
    }

    @Override
    public void removed() {
        setFocusedField(null);
        super.removed();
    }

    // ---- focus ----

    private void setFocusedField(TextField field) {
        TextField old = focusedField;
        if (old == field) return;
        focusedField = field;
        if (field != null && old == null) {
            if (textInput == null) textInput = new EditBox(font, 0, 0, 0, 0, Component.empty());
            setFocused(textInput);
        } else if (field == null) {
            setFocused(null);
        }
        if (old != null) old.commit();
    }

    @Override
    public void focus(TextField field) {
        setFocusedField(field);
    }

    @Override
    public TextField focused() {
        return focusedField;
    }

    @Override
    public Widget hovered() {
        return hoveredWidget;
    }

    @Override
    public int ticks() {
        return ticks;
    }

    @Override
    public void clickSound() {
        //#if <=26.3
        SimpleSoundInstance click = SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f);
        //#else
        SimpleSoundInstance click = SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK);
        //#endif
        Minecraft.getInstance().getSoundManager().play(click);
    }

    void openMenu(Widget widget) {
        menu = widget;
    }

    void closeMenu() {
        menu = null;
    }

    // ---- mouse ----

    //#if <=1.21.1
    private static int buttonIndex(int button) {
        return button;
    }
    //#else
    private static int buttonIndex(int button) {
        if (button == InputConstants.MOUSE_BUTTON_LEFT) return 0;
        if (button == InputConstants.MOUSE_BUTTON_RIGHT) return 1;
        if (button == InputConstants.MOUSE_BUTTON_MIDDLE) return 2;
        return 3;
    }
    //#endif

    private boolean pressed(double mx, double my, int button) {
        refresh();
        if (menu != null) {
            if (menu.contains(mx, my)) {
                menu.dispatch(this, button, mx, my);
                return true;
            }
            menu = null;
        }
        // ModularUI2 passes no press on while a block is held, and a left or right one cancels the drag
        if (list != null && list.dragging()) {
            if (button <= 1) list.drop();
            return true;
        }
        boolean taken = root.dispatch(this, button, mx, my);
        if (list != null && !taken && button == 0) list.press(mx, my);
        // ModularUI drops the focus, which commits the field, when anything else is pressed
        if (root.hit(mx, my) instanceof TextField field) {
            if (field.holdingBar()) barField = field;
            selecting = button == 0 && barField == null;
        } else {
            setFocusedField(null);
        }
        return taken || root.contains(mx, my) && mx >= leftPos && mx < leftPos + WINDOW_W;
    }

    private void dragged(double mx, double my) {
        if (selecting && focusedField != null) focusedField.drag(mx);
        if (barField != null) barField.dragBar(mx);
        if (pane != null) pane.drag(my);
    }

    private void released(double mx, double my, int button) {
        selecting = false;
        if (barField != null) barField.releaseBar();
        barField = null;
        if (pane != null) pane.release();
        if (list != null && button == 0) list.release(mx, my);
    }

    //#if <=1.21.1
    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        return pressed(mx, my, buttonIndex(button));
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        dragged(mx, my);
        return true;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        released(mx, my, buttonIndex(button));
        return true;
    }
    //#else
    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        return pressed(event.x(), event.y(), buttonIndex(event.button()));
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        dragged(event.x(), event.y());
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        released(event.x(), event.y(), buttonIndex(event.button()));
        return true;
    }
    //#endif

    private boolean wheel(double mx, double my, double amount) {
        // a field with more text than fits scrolls its text, not the page
        if (menu == null && root.hit(mx, my) instanceof TextField field && field.wheel(amount)) return true;
        if (menu != null && menu.contains(mx, my)) return true;
        if (pane == null || !pane.contains(mx, my)) return false;
        // the menu stays open: ModularUI closes it on a press only
        pane.scroll(amount);
        return true;
    }

    //#if <=1.20.1
    @Override
    public boolean mouseScrolled(double mx, double my, double amount) {
        return wheel(mx, my, amount);
    }
    //#else
    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        return wheel(mx, my, dy);
    }
    //#endif

    // ---- keys ----

    private boolean key(int key, boolean control, boolean shift) {
        TextField field = focusedField;
        if (field == null) return false;
        if (key == InputConstants.KEY_ESCAPE) {
            setFocusedField(null);
        } else if (key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER) {
            if (field.onEnter != null) {
                field.onEnter.run();
            } else {
                setFocusedField(null);
            }
        } else {
            field.key(key, control, shift);
        }
        return true;
    }

    /**
     * NEI Rewrite's recipe and uses keys over an item slot. From 1.5.0 NEI asks JEI's handler (TaskJeiPlugin) itself and
     * takes the key first. Older ones only look at their panels and at real container slots, so for them the keys are
     * looked up by name and handled here.
     */
    private boolean neiLookup(Predicate<KeyMapping> pressed) {
        if (!(hoveredWidget instanceof Slot slot) || slot.stack().isEmpty()) return false;
        for (KeyMapping mapping : minecraft.options.keyMappings) {
            boolean recipe = mapping.getName().equals("key.notenoughitems.recipe");
            if ((recipe || mapping.getName().equals("key.notenoughitems.usage")) && pressed.test(mapping)) {
                (recipe ? Slot.recipes : Slot.uses).test(slot.stack());
                return true;
            }
        }
        return false;
    }

    /**
     * The inventory key lets go of a dragged block, else closes the row menu, else the window. Escape always closes
     * the window (ModularUI2 ClientScreenHandler.keyTyped).
     */
    private void closeTop(boolean escape) {
        if (!escape && list != null && list.dragging()) {
            list.drop();
        } else if (!escape && menu != null) {
            menu = null;
        } else {
            onClose();
        }
    }

    //#if <=1.21.1
    @Override
    public boolean keyPressed(int key, int scancode, int modifiers) {
        if (key(key, Screen.hasControlDown(), Screen.hasShiftDown())) return true;
        if (neiLookup(mapping -> mapping.matches(key, scancode))) return true;
        if (key == InputConstants.KEY_ESCAPE || minecraft.options.keyInventory.matches(key, scancode)) {
            closeTop(key == InputConstants.KEY_ESCAPE);
            return true;
        }
        return super.keyPressed(key, scancode, modifiers);
    }

    @Override
    public boolean charTyped(char c, int modifiers) {
        if (focusedField == null) return false;
        focusedField.insert(String.valueOf(c));
        return true;
    }
    //#else
    @Override
    public boolean keyPressed(KeyEvent event) {
        // select all, copy, paste and cut as vanilla matches them: by the keyboard layout, with Cmd on macOS
        int shortcut = event.isSelectAll() ? InputConstants.KEY_A : event.isCopy() ? InputConstants.KEY_C
                : event.isPaste() ? InputConstants.KEY_V : event.isCut() ? InputConstants.KEY_X : -1;
        if (shortcut >= 0 ? key(shortcut, true, false)
                : key(event.key(), minecraft.hasControlDown(), minecraft.hasShiftDown())) return true;
        if (neiLookup(mapping -> mapping.matches(event))) return true;
        if (event.key() == InputConstants.KEY_ESCAPE || minecraft.options.keyInventory.matches(event)) {
            closeTop(event.key() == InputConstants.KEY_ESCAPE);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (focusedField == null) return false;
        focusedField.insert(event.codepointAsString());
        return true;
    }
    //#endif

    // ---- for the recipe viewer ----

    /** The item slots that can be seen, which are the drop targets for items dragged out of the viewer. */
    public List<Slot> slots() {
        List<Slot> result = new ArrayList<>();
        collect(root, result);
        return result;
    }

    private void collect(Widget at, List<Slot> result) {
        if (at instanceof Slot slot
                && (pane == null || slot.y + slot.h > pane.y && slot.y < pane.y + pane.h)) {
            result.add(slot);
        }
        for (Widget child : at.children) collect(child, result);
    }

    /** The slot under the mouse that holds an item, for the viewer's recipe and usage keys, or null. */
    public Slot itemSlotAt(double mx, double my) {
        if (root == null) return null;
        Widget at = root.hit(mx, my);
        return at instanceof Slot slot && !slot.stack().isEmpty() ? slot : null;
    }
}
