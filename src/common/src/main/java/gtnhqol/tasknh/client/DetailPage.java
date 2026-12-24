package gtnhqol.tasknh.client;

import gtnhqol.tasknh.client.ui.Button;
import gtnhqol.tasknh.client.ui.Colors;
import gtnhqol.tasknh.client.ui.Head;
import gtnhqol.tasknh.client.ui.Host;
import gtnhqol.tasknh.client.ui.Icon;
import gtnhqol.tasknh.client.ui.Label;
import gtnhqol.tasknh.client.ui.ScrollPane;
import gtnhqol.tasknh.client.ui.Slot;
import gtnhqol.tasknh.client.ui.TextField;
import gtnhqol.tasknh.client.ui.Widget;
import gtnhqol.tasknh.data.Task;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** One task's form (gui/widget/TaskDetailWidget.java and AssigneePickerWidget.java). */
final class DetailPage {

    private static final int W = TaskScreen.WINDOW_W - 2 * TaskScreen.PADDING - 4;
    private static final int ROW_H = 24;
    private static final int EL = 20;
    private static final int COUNT_FIELD_W = 44;

    private final TaskScreen screen;
    private final ScreenData data;
    private final ScrollPane pane;
    private final Task task;
    private final boolean isNew;
    private final Font font = Minecraft.getInstance().font;
    private final int x;
    /** Where the next row goes. */
    private int y;

    static void build(TaskScreen screen, Widget root, int px, int py, int windowH) {
        ScreenData data = screen.data;
        ScrollPane pane = root.add(new ScrollPane(px + TaskScreen.PADDING, py + TaskScreen.PADDING, W + 4,
                windowH - 2 * TaskScreen.PADDING, data.detailScroll));
        screen.pane = pane;
        Task task = data.createMode ? data.draft : ClientTasks.get(data.selected);
        DetailPage page = new DetailPage(screen, pane, task, data.createMode);
        if (task != null) {
            page.form();
        } else {
            String key = data.selected != null ? "tasknh.gui.not_found" : "tasknh.gui.placeholder";
            page.label(0, 0, W, 9, key);
        }
        pane.layout(page.y - pane.y);
    }

    private DetailPage(TaskScreen screen, ScrollPane pane, Task task, boolean isNew) {
        this.screen = screen;
        this.data = screen.data;
        this.pane = pane;
        this.task = task;
        this.isNew = isNew;
        this.x = pane.x;
        this.y = pane.y;
    }

    // ---- pieces, placed at (dx, dy) from the current row ----

    private <T extends Widget> T add(T widget) {
        return pane.add(widget);
    }

    private Label text(int dx, int dy, int w, int h, Supplier<Component> text) {
        return add(new Label(x + dx, y + dy, w, h, text));
    }

    private Label label(int dx, int dy, int w, int h, String key) {
        return add(new Label(x + dx, y + dy, w, h, Component.translatable(key)));
    }

    private Button button(int dx, int dy, int w, Runnable action) {
        return add(new Button(x + dx, y + dy, w, EL)).left(action);
    }

    private Button iconButton(int dx, int dy, Icon icon, Runnable action) {
        return button(dx, dy, EL, action).icon(icon);
    }

    /** A toggle drawn as a checkbox: pressed, with a checkmark, while on. */
    private Button checkbox(int dx, int dy, BooleanSupplier on, Consumer<Boolean> set) {
        Button box = button(dx, dy, EL, null);
        box.toggle(() -> set.accept(!on.getAsBoolean()));
        box.selected = on;
        box.icon = () -> on.getAsBoolean() ? Icon.CHECKMARK : null;
        return box;
    }

    private TextField field(int dx, int dy, int w, String value) {
        return add(new TextField(x + dx, y + dy, w, EL, value));
    }

    private static Supplier<List<Component>> tip(String key) {
        return () -> List.of(Component.translatable(key));
    }

    // ---- edits ----

    private void sendUpdate() {
        // a new task is only sent by the create button; a deleted one is not brought back
        if (!isNew && ClientTasks.get(task.id) != null) ClientTasks.update(task);
    }

    /** A task moved to another tab goes to its end, where the server puts it too. */
    private void setStatus(Task.Status status) {
        if (task.status == status) return;
        task.status = status;
        ClientTasks.moveToEnd(task);
    }

    private void createTask() {
        if (task.title.trim().isEmpty()) return;
        ClientTasks.create(task);
        data.selectTask(task.id);
        screen.rebuild();
    }

    // ---- the form ----

    private void form() {
        header();
        if (task.parentId != null) parentLink();

        label(0, 0, W, 14, "tasknh.gui.detail.description");
        y += 14;
        TextField description = field(0, 0, W, task.description).maxLength(512);
        description.key = "description";
        // the create button reads it while the cursor is still here
        if (isNew) description.onChange = value -> task.description = value;
        description.onCommit = value -> {
            if (!description.dirty()) return;
            task.description = value;
            sendUpdate();
        };
        y += EL;

        if (isNew) {
            createButton();
            return;
        }
        status();
        trackedItem();
        if (ClientTasks.members().size() > 1 || !task.assignees.isEmpty()) assignees();
        location();
        if (task.parentId == null) subtasks();
        checklist();
    }

    private void header() {
        boolean showPin = !isNew && task.parentId == null && task.status != Task.Status.DONE;
        int buttons = isNew ? 1 : showPin ? 3 : 2;
        int titleW = W - EL - 4 - EL * buttons;
        iconButton(0, 2, Icon.LEFTLOAD, () -> {
            data.clear();
            screen.rebuild();
        });
        Slot slot = add(new Slot(x + EL + 4, y + 2, () -> task.iconItem, () -> 1,
                (stack, count) -> task.iconItem = stack, () -> {
                    sendUpdate();
                    screen.rebuild();
                }));
        slot.tooltip = tip("tasknh.gui.detail.icon_hint");

        int titleX = EL + 4 + EL;
        TextField title = field(titleX, 2, titleW, task.title);
        title.key = "title";
        title.onCommit = value -> {
            if (!title.dirty()) return;
            task.title = value;
            sendUpdate();
        };
        if (isNew) {
            // the create button reads the title while it is typed
            title.onChange = value -> task.title = value;
            title.onEnter = this::createTask;
        }
        if (!isNew) {
            iconButton(titleX + titleW, 2, Icon.REMOVE.tint(Colors.ICON_REMOVE), () -> {
                ClientTasks.delete(task.id);
                data.clear();
                screen.rebuild();
            });
            if (showPin) {
                boolean pinned = ClientTasks.pins.isPinned(task.id);
                Icon icon = pinned ? Icon.FAVORITE.tint(Colors.PIN_ACTIVE)
                        : ClientTasks.canPin() ? Icon.FAVORITE_OUTLINE
                        : Icon.FAVORITE_OUTLINE.tint(Colors.PIN_INACTIVE);
                iconButton(titleX + titleW + EL, 2, icon, () -> {
                    if (pinned) {
                        ClientTasks.pins.unpin(task.id);
                    } else {
                        ClientTasks.pin(task.id);
                    }
                    screen.rebuild();
                });
            }
        }
        y += ROW_H;
    }

    private void parentLink() {
        Task parent = ClientTasks.get(task.parentId);
        String title = parent != null ? parent.title : I18n.get("tasknh.gui.not_found");
        UUID parentId = task.parentId;
        iconButton(0, 2, Icon.LEFTLOAD, () -> {
            data.selectTask(parentId);
            // a subtask opened from the task list has no remembered parent scroll
            if (parentId.equals(data.parentScrollOwner)) data.detailScroll.scroll = data.parentScroll.scroll;
            screen.rebuild();
        });
        add(new Label(x + EL + 4, y + 2, W - EL, EL,
                Component.literal(I18n.get("tasknh.gui.detail.parent") + " " + title)));
        y += ROW_H;
    }

    private void createButton() {
        Button create = button(0, 4, W, this::createTask);
        create.add(new Label(create.x, create.y, W, EL, () -> Component.literal(
                (task.title.trim().isEmpty() ? "§7" : "") + I18n.get("tasknh.gui.detail.create"))).center());
        create.shade = () -> task.title.trim().isEmpty() ? 0x80000000 : null;
        create.tooltip = () -> task.title.trim().isEmpty()
                ? List.of(Component.translatable("tasknh.gui.detail.needs_title"))
                : List.of();
        y += 4 + EL;
    }

    private void status() {
        label(0, 0, W, 14, "tasknh.gui.detail.status");
        y += 14;
        Task.Status[] statuses = Task.Status.values();
        int each = W / statuses.length;
        for (int i = 0; i < statuses.length; i++) {
            Task.Status status = statuses[i];
            int w = i == statuses.length - 1 ? W - each * i : each;
            Button button = button(each * i, 2, w, null).toggle(() -> {
                if (task.status == status) return;
                setStatus(status);
                sendUpdate();
            });
            button.selected = () -> task.status == status;
            button.add(new Label(button.x, button.y, w, EL, Component.translatable(status.translationKey()))
                    .center().color(Colors.WHITE));
        }
        y += ROW_H;
    }

    private void trackedItem() {
        label(0, 2, W - EL, EL, "tasknh.gui.detail.track_item");
        Slot slot = add(new Slot(x + W - EL, y + 2, () -> task.trackItem, () -> task.trackItemCount,
                (stack, count) -> {
                    task.trackItem = stack;
                    task.trackItemCount = Task.clampTrackItemCount(count);
                }, () -> {
                    sendUpdate();
                    screen.rebuild();
                }));
        slot.tooltip = tip("tasknh.gui.detail.track_item_hint");
        slot.middle = () -> {
            // a count without an item means nothing
            if (task.trackItem.isEmpty()) return;
            data.trackCountExpanded = !data.trackCountExpanded;
            screen.rebuild();
        };
        y += ROW_H;
        if (data.trackCountExpanded) {
            countRow(() -> task.trackItemCount, count -> task.trackItemCount = count,
                    () -> data.trackCountExpanded = false, "trackCount");
        }
    }

    /** The count of a tracked item: Enter saves and closes it. */
    private void countRow(IntSupplier get, IntConsumer set, Runnable close, String key) {
        label(0, 2, W - COUNT_FIELD_W, EL, "tasknh.gui.detail.track_item_count");
        TextField field = field(W - COUNT_FIELD_W, 2, COUNT_FIELD_W, String.valueOf(get.getAsInt()))
                .number(get.getAsInt(), Task.MAX_TRACK_ITEM_COUNT);
        field.key = key;
        field.rightClickClears = true;
        field.onCommit = value -> {
            if (field.dirty() && applyCount(value, get, set)) sendUpdate();
        };
        field.onEnter = () -> {
            if (field.dirty() && applyCount(field.value(), get, set)) sendUpdate();
            // the rebuild takes the focus, which would cut the typed expression to a whole number over the stored count
            field.saved(get.getAsInt());
            close.run();
            screen.rebuild();
        };
        y += ROW_H;
    }

    /** Stores the count or expression, clamped; false when it is empty, broken or unchanged. */
    private static boolean applyCount(String text, IntSupplier get, IntConsumer set) {
        if (text.trim().isEmpty()) return false;
        double value = TextField.evaluate(text.trim(), Double.NaN);
        if (Double.isNaN(value)) return false;
        int count = Task.clampTrackItemCount((int) Math.rint(value));
        if (count == get.getAsInt()) return false;
        set.accept(count);
        return true;
    }

    private void assignees() {
        label(0, 0, W, 14, "tasknh.gui.detail.assignees");
        y += 14;
        List<ClientTasks.Member> players = new ArrayList<>(ClientTasks.members());
        if (players.isEmpty()) {
            Player local = Minecraft.getInstance().player;
            players.add(new ClientTasks.Member(local.getUUID(), local.getScoreboardName()));
        }
        int checkW = font.width("[x]");
        for (ClientTasks.Member player : players) {
            Button row = button(0, 0, W, () -> {
                if (!task.assignees.removeIf(a -> a.playerId().equals(player.id()))) {
                    task.assignees.add(new Task.Assignee(player.id(), System.currentTimeMillis()));
                }
                sendUpdate();
                screen.rebuild();
            });
            int at = row.x + 4;
            row.add(new Label(at, y, checkW, EL, Component.literal(task.isAssigned(player.id()) ? "[x]" : "[ ]")));
            at += checkW + 4;
            row.add(new Head(at, y + 6, player.name(), player.id()));
            at += 8 + 4;
            row.add(new Label(at, y, W - 4 - checkW - 4 - 8 - 4, EL, Component.literal(player.name())));
            y += EL;
        }

        int remindW = font.width("Remind") + 12;
        int nameW = W - 4 - 8 - 4 - remindW - 4;
        for (Task.Assignee assignee : task.assignees) {
            String name = ClientTasks.memberName(assignee.playerId());
            add(new Head(x + 4, y + 8, name, assignee.playerId()));
            add(new Label(x + 4 + 8 + 4, y, nameW, ROW_H, Component.literal(name)));
            UUID player = assignee.playerId();
            Button remind = button(4 + 8 + 4 + nameW + 4, 2, remindW, () -> ClientTasks.remind(task.id, player));
            remind.add(new Label(remind.x, remind.y, remindW, EL, Component.literal("Remind")).center());
            y += ROW_H;
        }
    }

    private void location() {
        label(0, 2, W - 72 - 4 - EL, EL, "tasknh.gui.detail.location");
        label(W - 72 - 4 - EL, 2, 72, EL, "tasknh.gui.detail.show_on_map").right();
        checkbox(W - EL, 2, () -> task.showOnMap, on -> {
            task.showOnMap = on;
            sendUpdate();
        });
        y += ROW_H;

        int fieldW = (W - 3 * 12 - 2 * 4 - 44) / 3;
        int at = 0;
        for (int axis = 0; axis < 3; axis++) {
            add(new Label(x + at, y + 2, 12, EL, Component.literal(new String[] {"x:", "y:", "z:"}[axis])));
            at += 12;
            coordinate(at, axis, fieldW);
            at += fieldW + (axis < 2 ? 4 : 0);
        }
        int posW = W - at;
        Button pos = button(at, 2, posW, () -> {
            // a coordinate still being typed is taken first, so the position wins
            screen.focus(null);
            Player player = Minecraft.getInstance().player;
            Task.Location location = location(true);
            BlockPos stood = player.blockPosition();
            location.x = stood.getX();
            location.y = stood.getY();
            location.z = stood.getZ();
            location.dimension = dimension(player);
            sendUpdate();
            screen.rebuild();
        });
        pos.add(new Label(pos.x, pos.y, posW, EL, Component.translatable("tasknh.gui.detail.pos")).center()
                .color(Colors.WHITE));
        y += ROW_H;
    }

    private static String dimension(Player player) {
        //#if <=1.21.1
        return player.level().dimension().location().toString();
        //#else
        return player.level().dimension().identifier().toString();
        //#endif
    }

    private Task.Location location(boolean create) {
        if (task.location == null && create) {
            task.location = new Task.Location("minecraft:overworld", 0, 0, 0, "");
        }
        return task.location;
    }

    private void coordinate(int dx, int axis, int w) {
        Task.Location location = task.location;
        int value = location == null ? 0 : axis == 0 ? location.x : axis == 1 ? location.y : location.z;
        String shown = String.valueOf(value);
        TextField field = field(dx, 2, w, shown);
        field.key = new String[] {"x", "y", "z"}[axis];
        field.onCommit = text -> {
            if (!field.dirty()) return;
            Task.Location target = location(true);
            try {
                int number = Integer.parseInt(text.trim());
                if (axis == 0) {
                    target.x = number;
                } else if (axis == 1) {
                    target.y = number;
                } else {
                    target.z = number;
                }
                sendUpdate();
            } catch (NumberFormatException ignored) {
                // the old value stays
            }
        };
    }

    private void subtasks() {
        label(0, 0, W, 14, "tasknh.gui.detail.subtasks");
        y += 14;
        for (Task child : ClientTasks.all()) {
            if (!task.id.equals(child.parentId)) continue;
            UUID childId = child.id;
            Button open = button(0, 2, W - EL, () -> {
                data.parentScroll.scroll = data.detailScroll.scroll;
                data.parentScrollOwner = task.id;
                data.selectTask(childId);
                screen.rebuild();
            });
            open.add(new Label(open.x + 4, open.y, W - EL * 2, EL, Component.literal(
                    child.title + " [" + I18n.get(child.status.translationKey()) + "]")));
            iconButton(W - EL, 2, Icon.REMOVE.tint(Colors.ICON_REMOVE), () -> {
                ClientTasks.delete(childId);
                screen.rebuild();
            });
            y += ROW_H;
        }

        String[] title = {""};
        TextField add = field(0, 2, W - EL, "");
        add.key = "addSubtask";
        add.onChange = value -> title[0] = value;
        Runnable create = () -> {
            String name = title[0].trim();
            if (name.isEmpty()) return;
            Task child = new Task(UUID.randomUUID(), name, "", Task.Status.OPEN);
            child.parentId = task.id;
            title[0] = "";
            add.setValue("");
            ClientTasks.create(child);
            screen.rebuild();
        };
        add.onEnter = create;
        iconButton(W - EL, 2, Icon.ADD.tint(Colors.ICON_ADD), create);
        y += ROW_H;
    }

    private void checklist() {
        label(0, 2, W - 100 - 4 - EL, EL, "tasknh.gui.detail.checklist");
        Label auto = label(W - 100 - 4 - EL, 2, 100, EL, "tasknh.gui.detail.complete_on_checklist").right();
        auto.tooltip = tip("tasknh.gui.detail.complete_on_checklist_hint");
        checkbox(W - EL, 2, () -> task.completeOnChecklist, on -> {
            task.completeOnChecklist = on;
            // turning it on over a finished checklist closes the task at once
            if (task.shouldCompleteOnChecklist()) setStatus(Task.Status.DONE);
            sendUpdate();
        });
        y += ROW_H;

        for (Task.Check item : task.checklist) {
            checklistRow(item);
            if (item.id.equals(data.checklistCountExpanded)) {
                countRow(() -> item.trackItemCount, count -> item.trackItemCount = count,
                        () -> data.checklistCountExpanded = null, "checkCount");
            }
        }

        String[] title = {""};
        TextField add = field(0, 2, W - EL, "");
        add.key = "addChecklist";
        add.onChange = value -> title[0] = value;
        Consumer<Boolean> create = keepTyping -> {
            String name = title[0].trim();
            // the server keeps no more lines than this
            if (name.isEmpty() || task.checklist.size() >= Task.MAX_CHECKLIST) return;
            task.checklist.add(new Task.Check(UUID.randomUUID(), name, false));
            title[0] = "";
            add.setValue("");
            sendUpdate();
            if (keepTyping) {
                screen.rebuild("addChecklist");
            } else {
                screen.rebuild();
            }
        };
        add.onEnter = () -> create.accept(true);
        iconButton(W - EL, 2, Icon.ADD.tint(Colors.ICON_ADD), () -> create.accept(false));
        y += ROW_H;
    }

    private void checklistRow(Task.Check item) {
        checkbox(0, 2, () -> item.checked, on -> {
            item.checked = on;
            // the server does this too, but the echo of our own edit does not rebuild the window
            if (task.shouldCompleteOnChecklist()) setStatus(Task.Status.DONE);
            sendUpdate();
        });

        int titleW = W - EL * 3 - 4;
        if (item.id.equals(data.checklistRenaming)) {
            TextField field = field(EL + 4, 2, titleW, item.title);
            field.key = "rename";
            field.selectOnOpen = true;
            field.onCommit = value -> {
                if (field.dirty()) rename(item, value);
            };
            field.onEnter = () -> {
                rename(item, field.value());
                data.checklistRenaming = null;
                screen.rebuild();
            };
        } else {
            DoubleClickLabel title = add(new DoubleClickLabel(x + EL + 4, y + 2, titleW, EL,
                    Component.literal(item.title), () -> {
                        data.checklistRenaming = item.id;
                        screen.rebuild("rename");
                    }));
            title.tooltip = tip("tasknh.gui.detail.checklist_rename_hint");
        }

        Slot slot = add(new Slot(x + W - EL * 2, y + 2, () -> item.trackItem, () -> item.trackItemCount,
                (stack, count) -> {
                    item.trackItem = stack;
                    // a stack set by hand names one item, so a tag no longer applies
                    item.trackOre = "";
                    item.trackItemCount = Task.clampTrackItemCount(count);
                }, () -> {
                    sendUpdate();
                    screen.rebuild();
                }));
        slot.middle = () -> {
            if (item.trackItem.isEmpty()) return;
            data.checklistCountExpanded = item.id.equals(data.checklistCountExpanded) ? null : item.id;
            screen.rebuild();
        };
        String tag = item.trackOre;
        slot.tooltip = () -> {
            List<Component> lines = new ArrayList<>();
            lines.add(Component.translatable("tasknh.gui.detail.checklist_track_hint"));
            if (!tag.isEmpty()) lines.add(Component.translatable("tasknh.gui.detail.checklist_track_ore", tag));
            return lines;
        };

        iconButton(W - EL, 2, Icon.REMOVE.tint(Colors.ICON_REMOVE), () -> {
            task.checklist.remove(item);
            if (item.id.equals(data.checklistCountExpanded)) data.checklistCountExpanded = null;
            sendUpdate();
            screen.rebuild();
        });
        y += ROW_H;
    }

    private void rename(Task.Check item, String text) {
        String title = text.trim();
        if (title.isEmpty() || title.equals(item.title)) return;
        item.title = title;
        sendUpdate();
    }

    /** gui/widget/DoubleClickTextWidget.java: a label that acts on a double click within 300 ms. */
    private static final class DoubleClickLabel extends Label {

        private final Runnable action;
        private long last;

        DoubleClickLabel(int x, int y, int w, int h, Component text, Runnable action) {
            super(x, y, w, h, text);
            this.action = action;
        }

        @Override
        protected boolean press(Host host, int button, double mx, double my) {
            if (button != 0) return true;
            long now = System.currentTimeMillis();
            if (now - last < 300) {
                last = 0;
                host.focus(null);
                action.run();
            } else {
                last = now;
            }
            return true;
        }
    }
}
