package gtnhqol.tasknh.data;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.world.item.ItemStack;

/** One task of the team board, as TaskNH's data/Task.java holds it. */
public final class Task {

    /** A main inventory holds 36 slots of at most 64, so a larger tracked count could never be reached. */
    public static final int MAX_TRACK_ITEM_COUNT = 36 * 64;
    public static final int MAX_TITLE = 256;
    public static final int MAX_DESCRIPTION = 4096;
    public static final int MAX_ASSIGNEES = 100;
    public static final int MAX_CHECKLIST = 200;

    public enum Status {
        OPEN, IN_PROGRESS, DONE;

        public String translationKey() {
            return "tasknh.status." + name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    public record Assignee(UUID playerId, long assignedAt) {
    }

    public static final class Location {
        /** A dimension id such as "minecraft:overworld". */
        public String dimension;
        public int x;
        public int y;
        public int z;
        public String label;

        public Location(String dimension, int x, int y, int z, String label) {
            this.dimension = dimension;
            this.x = x;
            this.y = y;
            this.z = z;
            this.label = label;
        }

        Location copy() {
            return new Location(dimension, x, y, z, label);
        }
    }

    public static final class Check {
        public final UUID id;
        public String title;
        public boolean checked;
        /** Empty when the line tracks nothing. */
        public ItemStack trackItem = ItemStack.EMPTY;
        public int trackItemCount = 1;
        /** Item tag any matching item satisfies, or empty for an exact match on the tracked item. */
        public String trackOre = "";

        public Check(UUID id, String title, boolean checked) {
            this.id = id;
            this.title = title;
            this.checked = checked;
        }

        Check copy() {
            Check c = new Check(id, title, checked);
            c.trackItem = trackItem.copy();
            c.trackItemCount = trackItemCount;
            c.trackOre = trackOre;
            return c;
        }
    }

    public final UUID id;
    public String title;
    public String description;
    public Status status;
    public final List<Assignee> assignees = new ArrayList<>();
    /** Null when the task has no location. */
    public Location location;
    /** Shown next to the title; empty for none. */
    public ItemStack iconItem = ItemStack.EMPTY;
    /** The task completes once a member carries this item; empty for none. */
    public ItemStack trackItem = ItemStack.EMPTY;
    public int trackItemCount = 1;
    public boolean completeOnChecklist;
    public boolean showOnMap;
    /** Parent task id, or null for a root task. Only one level of nesting. */
    public UUID parentId;
    /** Manual sort position among siblings, shared by the team. */
    public int order;
    public final List<Check> checklist = new ArrayList<>();

    public Task(UUID id, String title, String description, Status status) {
        this.id = id;
        this.title = title;
        this.description = description;
        this.status = status;
    }

    public Task copy() {
        Task t = new Task(id, title, description, status);
        t.assignees.addAll(assignees);
        t.location = location == null ? null : location.copy();
        t.iconItem = iconItem.copy();
        t.trackItem = trackItem.copy();
        t.trackItemCount = trackItemCount;
        t.completeOnChecklist = completeOnChecklist;
        t.showOnMap = showOnMap;
        t.parentId = parentId;
        t.order = order;
        for (Check c : checklist) t.checklist.add(c.copy());
        return t;
    }

    /**
     * Takes over another copy of this task. The object and its checklist lines stay, because the open window holds them.
     */
    public void updateFrom(Task other) {
        title = other.title;
        description = other.description;
        status = other.status;
        assignees.clear();
        assignees.addAll(other.assignees);
        location = other.location;
        iconItem = other.iconItem;
        trackItem = other.trackItem;
        trackItemCount = other.trackItemCount;
        completeOnChecklist = other.completeOnChecklist;
        showOnMap = other.showOnMap;
        parentId = other.parentId;
        order = other.order;
        List<Check> mine = new ArrayList<>(checklist);
        checklist.clear();
        for (Check theirs : other.checklist) {
            Check kept = theirs;
            for (Check check : mine) {
                if (!check.id.equals(theirs.id)) continue;
                check.title = theirs.title;
                check.checked = theirs.checked;
                check.trackItem = theirs.trackItem;
                check.trackItemCount = theirs.trackItemCount;
                check.trackOre = theirs.trackOre;
                kept = check;
            }
            checklist.add(kept);
        }
    }

    public boolean isAssigned(UUID player) {
        for (Assignee a : assignees) {
            if (a.playerId().equals(player)) return true;
        }
        return false;
    }

    /** An empty checklist never closes the task, or ticking the flag would complete it at once. */
    public boolean shouldCompleteOnChecklist() {
        if (!completeOnChecklist || checklist.isEmpty()) return false;
        for (Check item : checklist) {
            if (!item.checked) return false;
        }
        return true;
    }

    /** The position after the last task of the group (same tab, same parent) the task belongs to. */
    public static int endOrder(Collection<Task> tasks, Task task) {
        int max = -1;
        for (Task other : tasks) {
            if (other.id.equals(task.id) || other.status != task.status) continue;
            if (!Objects.equals(other.parentId, task.parentId)) continue;
            max = Math.max(max, other.order);
        }
        return max + 1;
    }

    public static int clampTrackItemCount(int count) {
        return Math.min(MAX_TRACK_ITEM_COUNT, Math.max(1, count));
    }
}
