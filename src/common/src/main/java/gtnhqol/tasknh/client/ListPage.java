package gtnhqol.tasknh.client;

import gtnhqol.tasknh.client.ui.Button;
import gtnhqol.tasknh.client.ui.Colors;
import gtnhqol.tasknh.client.ui.Draw;
import gtnhqol.tasknh.client.ui.Head;
import gtnhqol.tasknh.client.ui.Host;
import gtnhqol.tasknh.client.ui.Icon;
import gtnhqol.tasknh.client.ui.Label;
import gtnhqol.tasknh.client.ui.ScrollPane;
import gtnhqol.tasknh.client.ui.Style;
import gtnhqol.tasknh.client.ui.TextField;
import gtnhqol.tasknh.client.ui.Widget;
import gtnhqol.tasknh.data.Task;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * The list of one status tab (gui/widget/TaskListWidget.java, TaskRowWidget.java) and the dragging of its blocks
 * (gui/widget/TaskBlockItem.java).
 */
final class ListPage {

    private static final int W = TaskScreen.WINDOW_W - 2 * TaskScreen.PADDING;
    private static final int ROW_W = W - 4;
    private static final int ROW_H = 20;
    /** How far the mouse may travel and still click rather than drag. */
    private static final int CLICK_SLOP = 2;
    private static final Comparator<Task> ORDER = Comparator.comparingInt(t -> t.order);

    /** A root task with its subtasks, dragged as one. */
    private final class Block extends Widget {
        final Task task;
        final List<Task> subtasks;
        final Widget parentRow;
        final List<Widget> childRows = new ArrayList<>();
        final Pins.Fold fold;

        Block(Task task, List<Task> subtasks, Pins.Fold fold, Widget parentRow) {
            super(0, 0, ROW_W, 0);
            this.task = task;
            this.subtasks = subtasks;
            this.fold = fold;
            this.parentRow = add(parentRow);
        }

        /** Shows the rows the search and the fold button leave, stacked from the block's top. */
        void layout() {
            String query = query();
            boolean any = matches(task, query);
            for (Task child : subtasks) any |= matches(child, query);
            parentRow.visible = any;
            int at = y;
            if (any) {
                parentRow.moveBy(0, at - parentRow.y);
                at += ROW_H;
            }
            for (int i = 0; i < subtasks.size(); i++) {
                Task child = subtasks.get(i);
                Widget row = childRows.get(i);
                boolean folded = fold == Pins.Fold.HIDE_ALL
                        || fold == Pins.Fold.HIDE_DONE && child.status == Task.Status.DONE;
                row.visible = matches(child, query) && (!folded || !query.isEmpty());
                if (row.visible) {
                    row.moveBy(0, at - row.y);
                    at += ROW_H;
                }
            }
            h = at - y;
        }

        List<Task> visibleRows() {
            List<Task> rows = new ArrayList<>();
            if (parentRow.visible) rows.add(task);
            for (int i = 0; i < subtasks.size(); i++) {
                if (childRows.get(i).visible) rows.add(subtasks.get(i));
            }
            return rows;
        }

        @Override
        public void draw(Draw d, Host host) {
            // the dragged block is drawn under the mouse instead
            if (this == dragged) return;
            super.draw(d, host);
        }
    }

    private final TaskScreen screen;
    private final ScreenData data;
    private final ScrollPane pane;
    private final List<Block> blocks = new ArrayList<>();
    private final Font font = Minecraft.getInstance().font;

    private Block dragged;
    private Block zone;
    private int startX;
    private int startY;
    private long pressedAt;
    private int gripX;
    private int gripY;
    private int lastSwapY;
    private int mouseX;
    private int mouseY;

    ListPage(TaskScreen screen, Widget root, int px, int py, int windowH) {
        this.screen = screen;
        this.data = screen.data;
        int x = px + TaskScreen.PADDING;
        int y = py + TaskScreen.PADDING;
        int h = windowH - 2 * TaskScreen.PADDING;

        int tabW = W / 3;
        tab(root, x, y, tabW, Task.Status.OPEN, "tasknh.gui.tab.open");
        tab(root, x + tabW, y, tabW, Task.Status.IN_PROGRESS, "tasknh.gui.tab.in_progress");
        tab(root, x + 2 * tabW, y, W - 2 * tabW, Task.Status.DONE, "tasknh.gui.tab.done");

        int searchY = y + 30;
        Button search = root.add(new Button(x, searchY, 20, 20)).icon(Icon.SEARCH).left(() -> {
            // the field gives its text back first, or it would undo the clearing
            screen.focus(null);
            data.searchExpanded = !data.searchExpanded;
            if (!data.searchExpanded) data.searchQuery = "";
            screen.rebuild();
        });
        search.tooltip = tip("tasknh.gui.search.tooltip");
        if (data.searchExpanded) {
            TextField field = root.add(new TextField(x + 20, searchY, W - 20, 20, data.searchQuery));
            field.key = "search";
            field.onChange = value -> data.searchQuery = value;
            field.onCommit = field.onChange;
        }

        pane = root.add(new ScrollPane(x, searchY + 26, W, h - 24 - 6 - 20 - 6 - 28, data.listScroll));
        screen.pane = pane;
        buildBlocks();
        layout();

        int bottom = py + windowH - 34;
        Button create = root.add(new Button(x, bottom, W - 40, 20)).left(() -> {
            data.enterCreateMode();
            screen.rebuild();
        });
        create.add(new Label(x, bottom, W - 40, 20, Component.translatable("tasknh.gui.new_task")).center());
        Button gear = root.add(new Button(x + W - 40, bottom, 20, 20)).icon(Icon.GEAR)
                .left(() -> TaskScreen.setScreen(new HudSettingsScreen()));
        gear.tooltip = tip("tasknh.gui.hud_settings.tooltip");
        Button theme = root.add(new Button(x + W - 20, bottom, 20, 20)).icon(Style.dark() ? Icon.SUN : Icon.MOON)
                .left(() -> {
                    Style.toggle();
                    screen.rebuild();
                });
        theme.tooltip = tip("tasknh.gui.theme_toggle.tooltip");
    }

    private static java.util.function.Supplier<List<Component>> tip(String key) {
        return () -> List.of(Component.translatable(key));
    }

    private void tab(Widget root, int x, int y, int w, Task.Status status, String key) {
        int count = 0;
        for (Task t : ClientTasks.all()) {
            if (t.status == status && t.parentId == null) count++;
        }
        Button button = root.add(new Button(x, y, w, 24)).toggle(() -> {
            if (data.activeTab == status) return;
            data.activeTab = status;
            data.clear();
            screen.rebuild();
        });
        button.selected = () -> data.activeTab == status;
        button.add(new Label(x, y, w, 24, Component.literal(I18n.get(key) + " (" + count + ")")).center());
    }

    // ---- rows ----

    private String query() {
        return data.searchQuery.toLowerCase(Locale.ROOT);
    }

    private static boolean matches(Task task, String query) {
        return query.isEmpty() || task.title.toLowerCase(Locale.ROOT).contains(query)
                || task.description.toLowerCase(Locale.ROOT).contains(query);
    }

    private void buildBlocks() {
        List<Task> roots = new ArrayList<>();
        for (Task task : ClientTasks.all()) {
            if (task.status != data.activeTab) continue;
            // a subtask whose parent is gone shows as a root
            if (task.parentId == null || ClientTasks.get(task.parentId) == null) roots.add(task);
        }
        roots.sort(ORDER);
        for (Task task : roots) {
            List<Task> subtasks = new ArrayList<>();
            int done = 0;
            for (Task child : ClientTasks.all()) {
                if (!task.id.equals(child.parentId)) continue;
                if (child.status == Task.Status.DONE) done++;
                subtasks.add(child);
            }
            subtasks.sort(ORDER);
            Pins.Fold fold = ClientTasks.pins.fold(task.id);
            Block block = new Block(task, subtasks, fold, row(task, false, subtasks.size(), done, null, null));
            for (int i = 0; i < subtasks.size(); i++) {
                block.childRows.add(block.add(row(subtasks.get(i), true, 0, 0, swap(subtasks, i, -1),
                        swap(subtasks, i, 1))));
            }
            blocks.add(pane.add(block));
        }
    }

    /** Moves a subtask one place among its siblings, or null at that end. */
    private Runnable swap(List<Task> siblings, int from, int delta) {
        int to = from + delta;
        if (to < 0 || to >= siblings.size()) return null;
        return () -> {
            List<Task> moved = new ArrayList<>(siblings);
            moved.add(to, moved.remove(from));
            ClientTasks.reorder(moved);
            screen.rebuild();
        };
    }

    private void layout() {
        // blocks are placed where the pane's scroll position puts them
        int top = pane.top();
        int at = top;
        for (Block block : blocks) {
            block.moveBy(pane.x - block.x, at - block.y);
            block.layout();
            at += block.h;
        }
        pane.layout(at - top);
    }

    /** One 364x20 row, placed at 0,0. */
    private Widget row(Task task, boolean child, int subtasks, int done, Runnable moveUp, Runnable moveDown) {
        int indent = child ? 16 : 0;
        int moveColumn = child ? 16 : 0;
        boolean hasPin = !child && task.status != Task.Status.DONE;
        int pinW = hasPin ? 20 : 0;
        int selectW = ROW_W - indent - pinW - moveColumn;
        Widget row = new Widget(0, 0, ROW_W, ROW_H);

        Button select = row.add(new Button(indent, 0, selectW, ROW_H));
        select.blocks = false;
        if (task.id.equals(data.selected)) select.fill = Colors.ROW_SELECTED;
        select.onRight = () -> openMenu(task, child);
        content(select, task, selectW - (subtasks > 0 ? 20 : 0));

        if (child) {
            move(row, indent + selectW, 0, Icon.MOVE_UP, moveUp);
            move(row, indent + selectW, 10, Icon.MOVE_DOWN, moveDown);
            return row;
        }
        if (subtasks > 0) fold(row, task, ROW_W - pinW - 20, subtasks, done).onRight = () -> openMenu(task, false);
        if (hasPin) {
            boolean pinned = ClientTasks.pins.isPinned(task.id);
            Button pin = row.add(new Button(ROW_W - 20, 0, 20, ROW_H));
            pin.icon(pinned ? Icon.FAVORITE.tint(Colors.PIN_ACTIVE)
                    : ClientTasks.canPin() ? Icon.FAVORITE_OUTLINE : Icon.FAVORITE_OUTLINE.tint(Colors.PIN_INACTIVE));
            pin.onLeft = () -> {
                if (ClientTasks.pins.isPinned(task.id)) {
                    ClientTasks.pins.unpin(task.id);
                } else {
                    ClientTasks.pin(task.id);
                }
                screen.rebuild();
            };
        }
        return row;
    }

    private void move(Widget row, int x, int y, Icon icon, Runnable action) {
        Button button = row.add(new Button(x, y, 16, 10));
        button.blocks = false;
        button.icon(action == null ? icon.tint(Colors.PIN_INACTIVE) : icon);
        button.onLeft = action;
    }

    private Button fold(Widget row, Task task, int x, int subtasks, int done) {
        boolean mixed = done > 0 && done < subtasks;
        Pins.Fold shown = ClientTasks.pins.fold(task.id);
        // hiding the done subtasks only differs from the other two when some are done and some are not
        if (shown == Pins.Fold.HIDE_DONE && !mixed) shown = done > 0 ? Pins.Fold.HIDE_ALL : Pins.Fold.SHOW_ALL;
        Pins.Fold state = shown;
        Pins.Fold next = state == Pins.Fold.SHOW_ALL ? mixed ? Pins.Fold.HIDE_DONE : Pins.Fold.HIDE_ALL
                : state == Pins.Fold.HIDE_DONE ? Pins.Fold.HIDE_ALL : Pins.Fold.SHOW_ALL;
        Button button = row.add(new Button(x, 0, 20, ROW_H));
        button.icon(state == Pins.Fold.SHOW_ALL ? Icon.ARROW_DOWN
                : state == Pins.Fold.HIDE_DONE ? Icon.ARROW_DOWN.tint(Colors.PIN_INACTIVE) : Icon.ARROW_RIGHT);
        button.onLeft = () -> {
            ClientTasks.pins.setFold(task.id, next);
            screen.rebuild();
        };
        button.tooltip = () -> {
            List<Component> lines = new ArrayList<>();
            lines.add(Component.translatable("tasknh.gui.row.fold." + state.name().toLowerCase(Locale.ROOT)));
            if (done > 0) lines.add(Component.literal(I18n.get("tasknh.gui.row.done_children", done)));
            return lines;
        };
        return button;
    }

    /** Icon, title and the first two assignees inside the select button. */
    private void content(Button select, Task task, int contentW) {
        int x = select.x;
        int y = select.y;
        ItemStack icon = task.iconItem;
        int used = 0;
        if (!icon.isEmpty()) {
            select.add(new Widget(x, y, 20, 20) {
                @Override
                protected void drawSelf(Draw d, Host host) {
                    d.item(icon, this.x + 2, this.y + 2);
                }
            });
            used = 20;
        }
        int leftPad = icon.isEmpty() ? 4 : 0;

        List<Task.Assignee> assignees = task.assignees;
        String[] names = new String[Math.min(2, assignees.size())];
        int assigneeW = 0;
        for (int i = 0; i < names.length; i++) {
            names[i] = onlineName(assignees.get(i).playerId());
            if (names[i] != null) assigneeW += 2 + 8 + nameWidth(names[i]);
        }
        if (assignees.size() > 2) assigneeW += 30;

        int maxTitleW = contentW - used - leftPad - assigneeW;
        String title = task.title;
        if (font.width(title) > maxTitleW - 4) {
            title = font.plainSubstrByWidth(title, Math.max(0, maxTitleW - 4 - font.width("~"))) + "~";
        }
        MutableComponent text = Component.literal(title);
        // a done subtask stays in place, struck through
        if (task.parentId != null && task.status == Task.Status.DONE) text.withStyle(ChatFormatting.STRIKETHROUGH);
        int titleW = Math.min(font.width(title) + 4, maxTitleW);
        int at = x + used + leftPad;
        select.add(new Label(at, y, titleW, 20, text));
        at += Math.max(0, titleW);

        for (int i = 0; i < names.length; i++) {
            if (names[i] == null) continue;
            select.add(new Head(at + 2, y + 6, names[i], assignees.get(i).playerId()));
            at += 10;
            select.add(new Label(at + 2, y, nameWidth(names[i]), 20, Component.literal("[" + names[i] + "]")));
            at += 2 + nameWidth(names[i]);
        }
        if (assignees.size() > 2) {
            String more = I18n.get("tasknh.gui.row.more", assignees.size() - 2);
            select.add(new Label(at, y, 30, 20, Component.literal(more)));
        }
    }

    private int nameWidth(String name) {
        return font.width("[" + name + "]") + 2;
    }

    /** The assignee's name when they are loaded in this world, which is what the row shows, or null. */
    private static String onlineName(UUID id) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.getConnection() == null || mc.getConnection().getPlayerInfo(id) == null) return null;
        Player player = mc.level.getPlayerByUUID(id);
        return player == null ? null : player.getScoreboardName();
    }

    // ---- the row menu ----

    private void openMenu(Task task, boolean child) {
        boolean hasSubtasks = false;
        for (Task other : ClientTasks.all()) hasSubtasks |= task.id.equals(other.parentId);
        String delete = I18n.get("tasknh.gui.row.menu.delete");
        String confirm = I18n.get(hasSubtasks ? "tasknh.gui.row.menu.delete_confirm_all"
                : "tasknh.gui.row.menu.delete_confirm");
        String unnest = I18n.get("tasknh.gui.row.menu.unnest");
        int textW = Math.max(font.width(delete), font.width(confirm));
        if (child) textW = Math.max(textW, font.width(unnest));
        int itemW = textW + 12;
        int items = child ? 2 : 1;
        Widget menu = new Widget(mouseX, mouseY, itemW + 2, items * 14 + 2) {
            @Override
            protected void drawSelf(Draw d, Host host) {
                d.fill(x, y, w, h, Colors.ROW_SELECTED);
            }
        };
        int x = menu.x + 1;
        int y = menu.y + 1;
        if (child) {
            Button item = menuItem(menu, x, y, itemW);
            item.add(new Label(x + 6, y, itemW - 6, 14, Component.literal(unnest)).color(Colors.WHITE));
            item.onLeft = () -> {
                screen.closeMenu();
                task.parentId = null;
                ClientTasks.moveToEnd(task);
                ClientTasks.update(task);
                screen.rebuild();
            };
            y += 14;
        }
        // the first press only asks for confirmation
        boolean[] armed = {false};
        Button item = menuItem(menu, x, y, itemW);
        Label label = item.add(new Label(x + 6, y, itemW - 6, 14,
                () -> Component.literal(armed[0] ? confirm : delete)));
        label.color = () -> armed[0] ? Colors.DANGER_CONFIRM : Colors.DANGER;
        item.onLeft = () -> {
            if (!armed[0]) {
                armed[0] = true;
                return;
            }
            screen.closeMenu();
            Task selected = ClientTasks.get(data.selected);
            if (task.id.equals(data.selected) || selected != null && task.id.equals(selected.parentId)) data.clear();
            ClientTasks.delete(task.id);
            screen.rebuild();
        };
        screen.openMenu(menu);
    }

    private static Button menuItem(Widget menu, int x, int y, int w) {
        Button item = menu.add(new Button(x, y, w, 14));
        item.fill = Colors.BUTTON;
        item.hoverFill = Colors.ROW_SELECTED;
        return item;
    }

    // ---- dragging ----

    boolean dragging() {
        return dragged != null;
    }

    /** A left press no button took: on a block it starts a drag, and a release in place is a click on the row. */
    void press(double mx, double my) {
        if (!pane.contains(mx, my)) return;
        for (Block block : blocks) {
            if (!block.contains(mx, my)) continue;
            dragged = block;
            zone = null;
            startX = (int) mx;
            startY = (int) my;
            pressedAt = System.currentTimeMillis();
            lastSwapY = startY;
            gripX = startX - block.x;
            gripY = startY - block.y;
            return;
        }
    }

    private boolean moved() {
        return Math.abs(mouseX - startX) > CLICK_SLOP || Math.abs(mouseY - startY) > CLICK_SLOP;
    }

    /** Once a frame: filters the rows for the search, and moves the drag along. */
    void frame(int mx, int my) {
        mouseX = mx;
        mouseY = my;
        layout();
        if (dragged == null) return;
        zone = null;
        if (moved()) {
            for (Block block : blocks) {
                if (takesNesting(block) && mx >= block.x + block.w - block.w / 3 && mx < block.x + block.w
                        && my >= block.y && my < block.y + ROW_H && pane.contains(mx, my)) {
                    zone = block;
                }
            }
        }
        // over a zone the blocks stay put, or the target would slide away before the drop
        if (zone != null || !pane.contains(mx, my)) return;
        for (Block other : blocks) {
            if (other == dragged || !other.contains(mx, my)) continue;
            if (Math.abs(my - lastSwapY) < Math.max(ROW_H, other.h / 2)) return;
            int to = blocks.indexOf(other);
            blocks.remove(dragged);
            blocks.add(to, dragged);
            lastSwapY = my;
            layout();
            return;
        }
    }

    private boolean takesNesting(Block block) {
        // an orphan shows as a root but still has a parent, so the server would refuse it
        return block != dragged && block.task.parentId == null && block.h > 0
                && block.y + block.h > pane.y && block.y < pane.y + pane.h;
    }

    void release(double mx, double my) {
        release(mx, my, false);
    }

    /** Lets go of the dragged block without saving an order. */
    void drop() {
        release(mouseX, mouseY, true);
    }

    private void release(double mx, double my, boolean dropped) {
        if (dragged == null) return;
        mouseX = (int) mx;
        mouseY = (int) my;
        Block released = dragged;
        // ModularUI2 cancels a drag that never left its pixel or lasted under 100 ms; any other one succeeds
        boolean cancelled = dropped || mouseX == startX && mouseY == startY || System.currentTimeMillis() - pressedAt < 100;
        Block target = released.subtasks.isEmpty() ? zone : null;
        dragged = null;
        zone = null;
        if (target != null) {
            Task task = released.task;
            task.parentId = target.task.id;
            ClientTasks.moveToEnd(task);
            ClientTasks.pins.unpin(task.id);
            ClientTasks.update(task);
        } else if (!cancelled) {
            // the blocks were swapped along the way; where the drop happens does not matter
            List<Task> order = new ArrayList<>();
            for (Block block : blocks) order.add(block.task);
            ClientTasks.reorder(order);
        } else if (!moved()) {
            int index = (mouseY - released.y) / ROW_H;
            List<Task> rows = released.visibleRows();
            if (index < 0 || index >= rows.size()) return;
            data.selectTask(rows.get(index).id);
        }
        screen.rebuild();
    }

    /** The floating block, the nesting zones and the line above the window. */
    void drawDrag(Draw d, int mx, int my, int panelTop) {
        Block held = dragged;
        boolean nestable = held.subtasks.isEmpty();
        d.push();
        d.raise();
        if (moved() && nestable) {
            d.scissor(pane.x, pane.y, pane.w, pane.h);
            for (Block block : blocks) {
                if (!takesNesting(block)) continue;
                boolean over = block == zone;
                int zoneW = block.w / 3;
                int zoneX = block.x + block.w - zoneW;
                int gold = Colors.GOLD & 0xFFFFFF;
                d.fill(zoneX, block.y, zoneW, ROW_H, (over ? 0xB0000000 : 0x66000000) | gold);
                String label = font.plainSubstrByWidth(I18n.get("tasknh.gui.list.nest_zone"), Math.max(0, zoneW - 4));
                d.text(label, zoneX + (zoneW - font.width(label)) / 2, block.y + (ROW_H - 9) / 2 + 1, Colors.WHITE,
                        true);
                if (over) d.frame(block.x, block.y, block.w, block.h, 0xFF000000 | gold);
            }
            d.unscissor();
        }
        // the held block goes over the zones and their label
        d.raise();
        d.translate(mx - gripX - held.x, my - gripY - held.y);
        for (Widget child : held.children) {
            if (child.visible) child.draw(d, screen);
        }
        d.pop();

        String hint;
        int color;
        int maxW = TaskScreen.WINDOW_W - 4;
        if (zone != null && nestable) {
            String key = "tasknh.gui.list.nest_target";
            int titleW = maxW - font.width(I18n.get(key, ""));
            hint = I18n.get(key, font.plainSubstrByWidth(zone.task.title, Math.max(0, titleW)));
            color = Colors.GOLD;
        } else if (zone != null) {
            hint = I18n.get("tasknh.gui.list.nest_blocked");
            color = Colors.ICON_REMOVE;
        } else if (moved()) {
            hint = I18n.get("tasknh.gui.list.nest_hint");
            color = Colors.WHITE;
        } else {
            return;
        }
        hint = font.plainSubstrByWidth(hint, maxW);
        int boxW = font.width(hint) + 4;
        int x = pane.x - TaskScreen.PADDING + (TaskScreen.WINDOW_W - boxW) / 2;
        int y = Math.max(2, panelTop - 9 - 6);
        d.push();
        // three times: over the held block, which is two up and draws its icon higher still
        d.raise();
        d.raise();
        d.raise();
        d.fill(x, y, boxW, 12, Colors.PANEL);
        d.text(hint, x + 2, y + 2, color, true);
        d.pop();
    }
}
