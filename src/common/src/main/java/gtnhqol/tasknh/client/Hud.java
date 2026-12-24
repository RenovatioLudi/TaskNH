package gtnhqol.tasknh.client;

import gtnhqol.tasknh.client.ui.Colors;
import gtnhqol.tasknh.client.ui.Draw;
import gtnhqol.tasknh.data.ItemCount;
import gtnhqol.tasknh.data.Task;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

/** The pinned tasks on screen (hud/HudRenderer.java): measures, positions and draws them as GTNH does. */
public final class Hud {

    private static final int MAX_BLOCK_WIDTH = 160;
    private static final int LINE_H = 10;
    private static final int ICON_SIZE = 10;
    private static final int ICON_GAP = 2;
    private static final int BLOCK_GAP = 4;
    public static final int PADDING = 4;
    private static final int EMPTY_HEIGHT = LINE_H * 2;

    private Hud() {
    }

    /** Where the block is, in screen coordinates before the HUD scale: x, y, width and height. */
    public record Box(int x, int y, int width, int height) {
    }

    /** Called by the loader's HUD layer every frame, with the screen already checked. */
    public static void render(Draw d) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || ClientTasks.pins == null || !ClientTasks.pins.hud().hudVisible) return;
        List<Task> pinned = shown();
        if (pinned.isEmpty()) return;
        draw(d, pinned, mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
    }

    /** The pinned tasks, up to the number the HUD shows. */
    public static List<Task> shown() {
        List<Task> all = ClientTasks.pinned();
        int max = ClientTasks.pins.hud().maxPinnedTasks;
        return all.size() > max ? all.subList(0, max) : all;
    }

    private static void draw(Draw d, List<Task> pinned, int sw, int sh) {
        Pins.Hud cfg = ClientTasks.pins.hud();
        Box box = position(sw, sh, pinned);
        double s = cfg.scale;
        d.push();
        d.scale((float) s);
        // coordinates divided by the scale, the matrix multiplies them back
        int sx = (int) (box.x() / s);
        int sy = (int) (box.y() / s);
        if (cfg.showBackground) {
            d.fill(sx - PADDING, sy - PADDING, box.width() + PADDING * 2, box.height() + PADDING * 2, Colors.HUD);
        }
        int y = sy;
        for (Task task : pinned) {
            y = block(d, task, sx, y, box.width()) + BLOCK_GAP;
        }
        d.pop();
    }

    public static Box position(int sw, int sh, List<Task> pinned) {
        Pins.Hud cfg = ClientTasks.pins.hud();
        int w = width(pinned);
        int h = height(pinned);
        return new Box(anchorX(cfg.anchor, sw, scaled(w)) + cfg.offsetX,
                anchorY(cfg.anchor, sh, scaled(h)) + cfg.offsetY, w, h);
    }

    /**
     * A length of the list as it comes out on screen. The anchors use it, so a scaled list stays on screen. GTNH
     * anchors with the unscaled size (hud/HudRenderer.java:455).
     */
    static int scaled(int length) {
        return (int) Math.ceil(length * ClientTasks.pins.hud().scale);
    }

    public static int anchorX(Pins.Anchor anchor, int sw, int blockW) {
        return switch (anchor) {
            case TOP_LEFT, MIDDLE_LEFT, BOTTOM_LEFT -> 2;
            case TOP_CENTER, MIDDLE_CENTER, BOTTOM_CENTER -> (sw - blockW) / 2;
            default -> sw - blockW - 2;
        };
    }

    public static int anchorY(Pins.Anchor anchor, int sh, int totalH) {
        return switch (anchor) {
            case TOP_LEFT, TOP_CENTER, TOP_RIGHT -> 2;
            case MIDDLE_LEFT, MIDDLE_CENTER, MIDDLE_RIGHT -> (sh - totalH) / 2;
            default -> sh - totalH - 2;
        };
    }

    private static Font font() {
        return Minecraft.getInstance().font;
    }

    private static String statusText(Task t) {
        return "[" + I18n.get(t.status.translationKey()).toUpperCase(Locale.ROOT) + "]";
    }

    private static int statusColor(Task.Status status) {
        return switch (status) {
            case IN_PROGRESS -> Colors.GOLD;
            case DONE -> Colors.GREEN;
            default -> Colors.GRAY;
        };
    }

    private static int block(Draw d, Task task, int x, int y, int blockW) {
        Pins.Hud cfg = ClientTasks.pins.hud();
        int textW = blockW - PADDING * 2;
        d.text(statusText(task), x, y, statusColor(task.status), true);
        y += LINE_H;

        boolean icon = !task.iconItem.isEmpty();
        int titleX = icon ? x + ICON_SIZE + ICON_GAP : x;
        if (icon) icon(d, task.iconItem, x, y);
        y = counted(d, task.title, task.trackItem, titleCount(task), titleX, y, titleWidth(task, textW), "",
                Colors.WHITE);

        List<Task> subtasks = subtasks(task);
        boolean headers = !task.checklist.isEmpty() && !subtasks.isEmpty();

        if (!task.checklist.isEmpty()) {
            if (headers) y = header(d, checklistHeader(task), x, y);
            int prefixW = font().width("- ");
            int checklistW = textW - PADDING - prefixW;
            int shown = 0;
            for (Task.Check line : uncheckedFirst(task)) {
                if (shown >= cfg.maxChecklistShown) break;
                String strike = line.checked ? "§m" : "";
                int color = line.checked ? Colors.GRAY : Colors.WHITE;
                d.text(strike + "- ", x + PADDING, y, color, true);
                y = counted(d, line.title, line.trackItem, lineCount(line), x + PADDING + prefixW, y, checklistW,
                        strike, color);
                shown++;
            }
            int remaining = task.checklist.size() - shown;
            if (remaining > 0) {
                d.text(I18n.get("tasknh.gui.row.more", remaining), x + PADDING, y, Colors.GRAY, true);
                y += LINE_H;
            }
        }

        if (!subtasks.isEmpty()) {
            if (headers) y = header(d, subtasksHeader(subtasks), x, y);
            int prefixW = font().width("> ");
            int subtaskW = textW - PADDING - prefixW;
            int shown = Math.min(subtasks.size(), cfg.maxSubtaskRowsShown);
            for (int i = 0; i < shown; i++) {
                Task sub = subtasks.get(i);
                boolean done = sub.status == Task.Status.DONE;
                String strike = done ? "§m" : "";
                int color = done ? Colors.GRAY : Colors.WHITE;
                d.text(strike + "> ", x + PADDING, y, color, true);
                y = counted(d, subtaskText(sub), ItemStack.EMPTY, null, x + PADDING + prefixW, y, subtaskW, strike,
                        color);
            }
            int remaining = subtasks.size() - shown;
            if (remaining > 0) {
                d.text(I18n.get("tasknh.gui.row.more", remaining), x + PADDING, y, Colors.GRAY, true);
                y += LINE_H;
            }
        }
        return y;
    }

    private static int header(Draw d, String text, int x, int y) {
        d.text(text, x, y, Colors.GRAY, true);
        return y + LINE_H;
    }

    /** Checklist lines with the unchecked ones first, each group in list order. */
    private static List<Task.Check> uncheckedFirst(Task t) {
        List<Task.Check> lines = new ArrayList<>(t.checklist);
        lines.sort(Comparator.comparing((Task.Check c) -> c.checked));
        return lines;
    }

    /** Open subtasks first, each group in list order. */
    private static List<Task> subtasks(Task t) {
        List<Task> result = new ArrayList<>();
        for (Task c : ClientTasks.all()) {
            if (t.id.equals(c.parentId)) result.add(c);
        }
        result.sort(Comparator.comparing((Task c) -> c.status == Task.Status.DONE).thenComparingInt(c -> c.order));
        return result;
    }

    private static String subtaskText(Task sub) {
        if (sub.status == Task.Status.DONE || sub.checklist.isEmpty()) return sub.title;
        return sub.title + " §7" + checked(sub) + "/" + sub.checklist.size();
    }

    private static long checked(Task t) {
        return t.checklist.stream().filter(c -> c.checked).count();
    }

    private static String checklistHeader(Task t) {
        return I18n.get("tasknh.hud.section.checklist", checked(t) + "/" + t.checklist.size());
    }

    private static String subtasksHeader(List<Task> subtasks) {
        long done = subtasks.stream().filter(c -> c.status == Task.Status.DONE).count();
        return I18n.get("tasknh.hud.section.subtasks", done + "/" + subtasks.size());
    }

    private static List<FormattedCharSequence> wrap(String text, int w) {
        List<FormattedCharSequence> lines = font().split(Component.literal(text), w);
        // an empty title still takes a line, as GTNH's wrapping does
        return lines.isEmpty() ? List.of(FormattedCharSequence.EMPTY) : lines;
    }

    /**
     * Wrapped text, then the tracked item's icon and count behind the last line, or on a line of their own when they do
     * not fit.
     */
    private static int counted(Draw d, String text, ItemStack track, String count, int x, int y, int w,
            String format, int color) {
        List<FormattedCharSequence> lines = wrap(format + text, w);
        for (FormattedCharSequence line : lines) {
            d.text(line, x, y, color, true);
            y += LINE_H;
        }
        if (count == null) return y;
        int cx = x;
        int cy = y;
        if (countFits(text, count, w)) {
            cx += lines.isEmpty() ? 0 : font().width(lines.get(lines.size() - 1)) + ICON_GAP * 2;
            cy -= LINE_H;
        } else {
            y += LINE_H;
        }
        icon(d, track, cx, cy);
        d.text(count, cx + ICON_SIZE + ICON_GAP, cy, Colors.GRAY, true);
        return y;
    }

    private static int countedLines(String text, String count, int w) {
        int lines = wrap(text, w).size();
        return count != null && !countFits(text, count, w) ? lines + 1 : lines;
    }

    private static int countWidth(String count) {
        return count == null ? 0 : ICON_GAP * 2 + ICON_SIZE + ICON_GAP + font().width(count);
    }

    private static boolean countFits(String text, String count, int w) {
        List<FormattedCharSequence> lines = wrap(text, w);
        int last = lines.isEmpty() ? 0 : font().width(lines.get(lines.size() - 1));
        return last + countWidth(count) <= w;
    }

    private static int titleWidth(Task t, int textW) {
        return t.iconItem.isEmpty() ? textW : textW - ICON_SIZE - ICON_GAP;
    }

    /** "have/need" for the tracked item while the task is open, or null. */
    private static String titleCount(Task t) {
        if (t.status == Task.Status.DONE || t.trackItem.isEmpty()) return null;
        return countText(t.trackItem, "", Math.max(1, t.trackItemCount));
    }

    /** "have/need" for an unchecked tracked line, or null. */
    private static String lineCount(Task.Check line) {
        if (line.checked || line.trackItem.isEmpty()) return null;
        return countText(line.trackItem, line.trackOre, line.trackItemCount);
    }

    /** Only the local inventory: the server checks each member on their own too. */
    private static String countText(ItemStack track, String tag, int need) {
        return ItemCount.count(Minecraft.getInstance().player.getInventory(), track, tag) + "/" + need;
    }

    private static int height(List<Task> pinned) {
        Pins.Hud cfg = ClientTasks.pins.hud();
        int textW = width(pinned) - PADDING * 2;
        int checklistW = textW - PADDING - font().width("- ");
        int h = 0;
        for (Task t : pinned) {
            h += LINE_H;
            h += LINE_H * countedLines(t.title, titleCount(t), titleWidth(t, textW));
            int shown = 0;
            for (Task.Check line : uncheckedFirst(t)) {
                if (shown >= cfg.maxChecklistShown) break;
                h += LINE_H * countedLines(line.title, lineCount(line), checklistW);
                shown++;
            }
            if (t.checklist.size() > shown) h += LINE_H;
            List<Task> subtasks = subtasks(t);
            if (!t.checklist.isEmpty() && !subtasks.isEmpty()) h += LINE_H * 2;
            int subtaskW = textW - PADDING - font().width("> ");
            int shownSubtasks = Math.min(subtasks.size(), cfg.maxSubtaskRowsShown);
            for (int i = 0; i < shownSubtasks; i++) {
                h += LINE_H * countedLines(subtaskText(subtasks.get(i)), null, subtaskW);
            }
            if (subtasks.size() > shownSubtasks) h += LINE_H;
            h += BLOCK_GAP;
        }
        // the settings screen still needs an area to place when nothing is pinned
        return pinned.isEmpty() ? EMPTY_HEIGHT : h;
    }

    public static int width(List<Task> pinned) {
        Pins.Hud cfg = ClientTasks.pins.hud();
        Font font = font();
        int max = 80;
        for (Task t : pinned) {
            max = Math.max(max, font.width(statusText(t)));
            int prefix = t.iconItem.isEmpty() ? 0 : ICON_SIZE + ICON_GAP;
            max = Math.max(max, prefix + font.width(t.title) + countWidth(titleCount(t)));
            List<Task.Check> lines = uncheckedFirst(t);
            for (int i = 0; i < Math.min(lines.size(), cfg.maxChecklistShown); i++) {
                Task.Check line = lines.get(i);
                max = Math.max(max, PADDING + font.width("- " + line.title) + countWidth(lineCount(line)));
            }
            List<Task> subtasks = subtasks(t);
            if (!t.checklist.isEmpty() && !subtasks.isEmpty()) {
                max = Math.max(max, font.width(checklistHeader(t)));
                max = Math.max(max, font.width(subtasksHeader(subtasks)));
            }
            for (int i = 0; i < Math.min(subtasks.size(), cfg.maxSubtaskRowsShown); i++) {
                max = Math.max(max, PADDING + font.width("> " + subtaskText(subtasks.get(i))));
            }
        }
        return Math.min(max + PADDING * 2, MAX_BLOCK_WIDTH);
    }

    /** An item scaled to the line height. */
    private static void icon(Draw d, ItemStack stack, int x, int y) {
        d.push();
        d.translate(x, y);
        d.scale(ICON_SIZE / 16.0F);
        d.item(stack, 0, 0);
        d.pop();
    }
}
