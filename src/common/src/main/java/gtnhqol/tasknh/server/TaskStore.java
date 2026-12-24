package gtnhqol.tasknh.server;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonIOException;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.DynamicOps;
import gtnhqol.tasknh.TaskNH;
import gtnhqol.tasknh.data.Task;
import gtnhqol.tasknh.data.TaskJson;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Everything the world keeps, in {@code <world>/data/tasknh.json} (TaskNH's storage/TaskNHWorldData.java). */
final class TaskStore {

    private final Path file;
    private final DynamicOps<JsonElement> ops;
    /** Team id to its tasks, in the order they were added. */
    private final Map<UUID, LinkedHashMap<UUID, Task>> teamTasks = new LinkedHashMap<>();
    final Map<UUID, Long> lastSeen = new LinkedHashMap<>();
    final Map<UUID, String> names = new LinkedHashMap<>();
    /** Built-in teams: player to team, only for players who are not in their own. */
    final Map<UUID, UUID> membership = new LinkedHashMap<>();
    /** The team each player was last seen in, to notice a change made by a team mod. */
    final Map<UUID, UUID> lastTeam = new LinkedHashMap<>();
    /** Tells worlds apart on the client, which keeps pins and folds per world. */
    private UUID worldId;
    private boolean dirty;
    /** Set when the file could not be read, so it is never overwritten. */
    private boolean broken;

    TaskStore(Path file, DynamicOps<JsonElement> ops) {
        this.file = file;
        this.ops = ops;
        load();
    }

    Collection<Task> tasks(UUID team) {
        Map<UUID, Task> map = teamTasks.get(team);
        return map == null ? Collections.emptyList() : Collections.unmodifiableCollection(map.values());
    }

    Task task(UUID team, UUID id) {
        Map<UUID, Task> map = teamTasks.get(team);
        return map == null ? null : map.get(id);
    }

    /** A new task goes to the end of its group, whatever created it. */
    void add(UUID team, Task task) {
        moveToEnd(team, task);
        teamTasks.computeIfAbsent(team, k -> new LinkedHashMap<>()).put(task.id, task);
        setDirty();
    }

    void moveToEnd(UUID team, Task task) {
        task.order = Task.endOrder(tasks(team), task);
    }

    void update(UUID team, Task task) {
        Map<UUID, Task> map = teamTasks.get(team);
        if (map != null) {
            map.put(task.id, task);
            setDirty();
        }
    }

    /** Deletes the task and, nesting being one level deep, its subtasks. */
    void delete(UUID team, UUID id) {
        Map<UUID, Task> map = teamTasks.get(team);
        if (map == null || map.remove(id) == null) return;
        map.values().removeIf(t -> id.equals(t.parentId));
        setDirty();
    }

    void merge(UUID from, UUID into) {
        Map<UUID, Task> moved = teamTasks.remove(from);
        if (moved == null || moved.isEmpty()) return;
        teamTasks.computeIfAbsent(into, k -> new LinkedHashMap<>()).putAll(moved);
        setDirty();
    }

    UUID worldId() {
        if (worldId == null) {
            worldId = UUID.randomUUID();
            setDirty();
        }
        return worldId;
    }

    void setDirty() {
        dirty = true;
    }

    private void load() {
        if (!Files.isRegularFile(file)) return;
        try (Reader in = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            JsonObject root = JsonParser.parseReader(in).getAsJsonObject();
            if (root.has("worldId")) worldId = UUID.fromString(root.get("worldId").getAsString());
            JsonObject teams = root.getAsJsonObject("teams");
            for (Map.Entry<String, JsonElement> entry : teams.entrySet()) {
                LinkedHashMap<UUID, Task> map = new LinkedHashMap<>();
                for (JsonElement el : entry.getValue().getAsJsonArray()) {
                    try {
                        Task task = TaskJson.read(el.getAsJsonObject(), ops);
                        map.put(task.id, task);
                    } catch (RuntimeException e) {
                        TaskNH.LOGGER.warn("tasknh: skipping an unreadable task of team {}", entry.getKey(), e);
                    }
                }
                teamTasks.put(UUID.fromString(entry.getKey()), map);
            }
            read(root, "lastSeen", (k, v) -> lastSeen.put(k, v.getAsLong()));
            read(root, "names", (k, v) -> names.put(k, v.getAsString()));
            read(root, "membership", (k, v) -> membership.put(k, UUID.fromString(v.getAsString())));
            read(root, "lastTeam", (k, v) -> lastTeam.put(k, UUID.fromString(v.getAsString())));
        } catch (IOException | RuntimeException e) {
            broken = true;
            TaskNH.LOGGER.error("tasknh: could not read {}; it is left as it is and nothing is saved over it", file, e);
        }
    }

    private interface Entry {
        void read(UUID key, JsonElement value);
    }

    private static void read(JsonObject root, String name, Entry into) {
        if (!root.has(name)) return;
        for (Map.Entry<String, JsonElement> e : root.getAsJsonObject(name).entrySet()) {
            into.read(UUID.fromString(e.getKey()), e.getValue());
        }
    }

    private static <V> JsonObject map(Map<UUID, V> map) {
        JsonObject o = new JsonObject();
        map.forEach((k, v) -> {
            if (v instanceof Number n) o.addProperty(k.toString(), n);
            else o.addProperty(k.toString(), v.toString());
        });
        return o;
    }

    void save() {
        if (!dirty || broken) return;
        JsonObject root = new JsonObject();
        if (worldId != null) root.addProperty("worldId", worldId.toString());
        JsonObject teams = new JsonObject();
        teamTasks.forEach((team, tasks) -> {
            JsonArray list = new JsonArray();
            List<Task> copy = new ArrayList<>(tasks.values());
            for (Task t : copy) list.add(TaskJson.write(t, ops));
            teams.add(team.toString(), list);
        });
        root.add("teams", teams);
        root.add("lastSeen", map(lastSeen));
        root.add("names", map(names));
        root.add("membership", map(membership));
        root.add("lastTeam", map(lastTeam));
        try {
            Files.createDirectories(file.getParent());
            Path temp = file.resolveSibling(file.getFileName() + ".new");
            // a writer that replaces a broken surrogate in some title; newBufferedWriter would throw on every save
            try (Writer out = new OutputStreamWriter(Files.newOutputStream(temp), StandardCharsets.UTF_8)) {
                new GsonBuilder().create().toJson(root, out);
            }
            try {
                Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
            }
            dirty = false;
        } catch (IOException | JsonIOException e) {
            TaskNH.LOGGER.error("tasknh: could not save {}", file, e);
        }
    }
}
