package gtnhqol.tasknh.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.DynamicOps;
import gtnhqol.tasknh.Mc;
import gtnhqol.tasknh.TaskNH;
import gtnhqol.tasknh.data.Task;
import gtnhqol.tasknh.data.TaskJson;
import gtnhqol.tasknh.net.Net;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;

/**
 * The client's copy of the team's tasks, replaced on each sync (cache/TaskNHClientCache.java), and the edits it sends.
 * Used on the client thread only.
 */
public final class ClientTasks {

    public record Member(UUID id, String name) {
    }

    /** A message to the server may hold 32767 bytes. */
    private static final int MAX_SEND_BYTES = 32_000;
    private static final int REORDER_PIECE = 500;
    private static final Map<UUID, Task> TASKS = new LinkedHashMap<>();
    private static final List<Member> MEMBERS = new ArrayList<>();
    /** The number of our last edit. The server echoes the last one it has handled in each sync. */
    private static long editNumber;
    /** Tasks we created or changed, and deleted, by the edit the server has yet to confirm. */
    private static final Map<UUID, Long> UNCONFIRMED = new HashMap<>();
    private static final Map<UUID, Long> DELETED = new HashMap<>();
    public static Pins pins;
    private static long revision;

    private ClientTasks() {
    }

    /** Goes up with every change to the tasks, for the maps to redraw their markers. */
    public static long revision() {
        return revision;
    }

    public static Collection<Task> all() {
        return Collections.unmodifiableCollection(TASKS.values());
    }

    public static Task get(UUID id) {
        return id == null ? null : TASKS.get(id);
    }

    public static List<Member> members() {
        return Collections.unmodifiableList(MEMBERS);
    }

    public static String memberName(UUID id) {
        for (Member m : MEMBERS) {
            if (m.id().equals(id)) return m.name();
        }
        return id.toString().substring(0, 8);
    }

    /** Leaving a world: without this the next world would show this one's tasks. */
    public static void clear() {
        TASKS.clear();
        MEMBERS.clear();
        UNCONFIRMED.clear();
        DELETED.clear();
        editNumber = 0;
        revision++;
        if (pins != null) pins.setWorld(null);
    }

    static void setWorld(UUID id) {
        pins.setWorld(id);
    }

    private static DynamicOps<JsonElement> ops() {
        return Mc.jsonOps(Minecraft.getInstance().level.registryAccess());
    }

    /** Takes the server's board over, and returns whether that changed what there is to show. */
    static boolean sync(JsonArray list, long confirmed) {
        UNCONFIRMED.values().removeIf(number -> number <= confirmed);
        DELETED.values().removeIf(number -> number <= confirmed);
        Map<UUID, Task> before = new LinkedHashMap<>(TASKS);
        DynamicOps<JsonElement> ops = ops();
        Map<UUID, JsonObject> shown = written(ops);
        TASKS.clear();
        for (JsonElement el : list) {
            Task t = TaskJson.read(el.getAsJsonObject(), ops);
            Task kept = before.get(t.id);
            // a sync sent before the server had our edit would undo it
            if (kept != null && !UNCONFIRMED.containsKey(t.id)) kept.updateFrom(t);
            TASKS.put(t.id, kept != null ? kept : t);
        }
        for (UUID id : UNCONFIRMED.keySet()) {
            if (!TASKS.containsKey(id) && before.containsKey(id)) TASKS.put(id, before.get(id));
        }
        for (UUID id : DELETED.keySet()) removeLocal(id);
        pins.removeStale(TASKS.keySet());
        // a teammate may have nested a task this player pinned, and subtasks cannot be pinned
        for (Task t : TASKS.values()) {
            if (t.parentId != null && TASKS.containsKey(t.parentId)) pins.unpin(t.id);
        }
        boolean changed = !written(ops).equals(shown);
        if (changed) revision++;
        return changed;
    }

    private static Map<UUID, JsonObject> written(DynamicOps<JsonElement> ops) {
        Map<UUID, JsonObject> all = new HashMap<>();
        for (Task t : TASKS.values()) all.put(t.id, TaskJson.write(t, ops));
        return all;
    }

    static void members(JsonArray list) {
        MEMBERS.clear();
        for (JsonElement el : list) {
            JsonObject o = el.getAsJsonObject();
            MEMBERS.add(new Member(UUID.fromString(o.get("id").getAsString()), o.get("name").getAsString()));
        }
    }

    // ---- edits ----

    /** Puts the task where the server will put a new or moved one: at the end of its group. */
    public static void moveToEnd(Task task) {
        task.order = Task.endOrder(TASKS.values(), task);
    }

    private static void removeLocal(UUID id) {
        TASKS.remove(id);
        TASKS.values().removeIf(t -> id.equals(t.parentId));
    }

    /** Applies an edit here right away and sends it. */
    private static void send(String type, Task task) {
        if (!TASKS.containsKey(task.id)) moveToEnd(task);
        TASKS.put(task.id, task);
        revision++;
        // a field can give its text back after the world is gone, on the way out of it
        if (Minecraft.getInstance().level == null) return;
        JsonObject message = edit(type);
        message.add("task", TaskJson.write(task, ops()));
        // a message over the game's limit would disconnect; the server refuses a task this large anyway
        if (Net.encode(message).length > MAX_SEND_BYTES) {
            TaskNH.LOGGER.warn("tasknh: a task is too large to send, the change is undone");
            UNCONFIRMED.remove(task.id);
            Net.send(Net.message("resync"));
            return;
        }
        UNCONFIRMED.put(task.id, editNumber);
        DELETED.remove(task.id);
        Net.send(message);
    }

    private static JsonObject edit(String type) {
        JsonObject message = Net.message(type);
        message.addProperty("n", ++editNumber);
        return message;
    }

    public static void create(Task task) {
        send("create", task);
    }

    public static void update(Task task) {
        send("update", task);
    }

    public static void delete(UUID id) {
        removeLocal(id);
        revision++;
        JsonObject message = edit("delete");
        message.addProperty("id", id.toString());
        DELETED.put(id, editNumber);
        UNCONFIRMED.remove(id);
        Net.send(message);
    }

    /** Sends one finished reorder of a group, applying the positions here right away. */
    public static void reorder(List<Task> ordered) {
        for (int i = 0; i < ordered.size(); i++) {
            UUID id = ordered.get(i).id;
            ordered.get(i).order = i;
            Task cached = TASKS.get(id);
            if (cached != null) cached.order = i;
        }
        // in pieces: the ids of a very long group do not fit one message
        for (int from = 0; from < ordered.size(); from += REORDER_PIECE) {
            List<Task> piece = ordered.subList(from, Math.min(from + REORDER_PIECE, ordered.size()));
            JsonArray ids = new JsonArray();
            for (Task task : piece) ids.add(task.id.toString());
            JsonObject message = edit("reorder");
            message.add("ids", ids);
            message.addProperty("from", from);
            // a sync from before the server had this move would put the rows back, and the next arrow would start from that
            for (Task task : piece) UNCONFIRMED.put(task.id, editNumber);
            Net.send(message);
        }
    }

    public static void remind(UUID task, UUID player) {
        JsonObject message = Net.message("remind");
        message.addProperty("id", task.toString());
        message.addProperty("player", player.toString());
        Net.send(message);
    }

    /** Whether the pinned tasks are anchored at the top of the screen. */
    static boolean hudAtTop() {
        return pins != null && pins.hud().anchor.name().startsWith("TOP");
    }

    // ---- pins ----

    public static void pin(UUID id) {
        if (canPin()) pins.pin(id);
    }

    public static boolean canPin() {
        return pinned().size() < pins.hud().maxPinnedTasks;
    }

    /** The HUD's list: in progress first, then open, each in list order. Done tasks keep their pin but no slot. */
    public static List<Task> pinned() {
        List<Task> result = new ArrayList<>();
        for (UUID id : pins.pinned()) {
            Task t = TASKS.get(id);
            if (t != null && t.status != Task.Status.DONE) result.add(t);
        }
        result.sort(Comparator.comparingInt((Task t) -> t.status == Task.Status.IN_PROGRESS ? 0 : 1)
                .thenComparingInt(t -> t.order));
        return result;
    }
}
