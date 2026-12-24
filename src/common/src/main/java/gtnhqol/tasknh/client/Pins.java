package gtnhqol.tasknh.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonIOException;
import gtnhqol.tasknh.TaskNH;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * {@code config/tasknh_pins.json} (config/PinnedTasksConfig.java): per world the pinned tasks and fold states, and the
 * HUD settings shared by all worlds.
 */
public final class Pins {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public enum Anchor {
        TOP_LEFT, TOP_CENTER, TOP_RIGHT, MIDDLE_LEFT, MIDDLE_CENTER, MIDDLE_RIGHT, BOTTOM_LEFT, BOTTOM_CENTER,
        BOTTOM_RIGHT
    }

    /** How many subtasks a parent shows in the list; the fold button cycles in this order. */
    public enum Fold {
        SHOW_ALL, HIDE_DONE, HIDE_ALL
    }

    public static final class Hud {
        public Anchor anchor = Anchor.TOP_RIGHT;
        public int offsetX;
        public int offsetY;
        public double scale = 1.0;
        public boolean showBackground = true;
        public boolean hudVisible = true;
        public int maxChecklistShown = 3;
        public int maxSubtaskRowsShown = 3;
        public int maxPinnedTasks = 5;
    }

    private static final class World {
        List<String> pinnedTasks = new ArrayList<>();
        Map<String, String> foldedTasks = new LinkedHashMap<>();
    }

    private static final class File {
        Map<String, World> worlds = new LinkedHashMap<>();
        Hud hud = new Hud();
    }

    private final Path path;
    private File file = new File();
    /** The world the client is in, or null before its id has arrived. */
    private String world;

    public Pins(Path configDir) {
        path = configDir.resolve(TaskNH.MODID + "_pins.json");
        if (Files.isRegularFile(path)) {
            try (Reader in = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
                File read = GSON.fromJson(in, File.class);
                if (read != null) file = read;
            } catch (IOException | RuntimeException e) {
                TaskNH.LOGGER.warn("tasknh: could not read {}", path, e);
            }
        }
        if (file.worlds == null) file.worlds = new LinkedHashMap<>();
        if (file.hud == null) file.hud = new Hud();
        if (file.hud.anchor == null) file.hud.anchor = Anchor.TOP_RIGHT;
        file.hud.scale = Math.max(0.5, Math.min(2.0, file.hud.scale));
        file.hud.maxChecklistShown = clampLimit(file.hud.maxChecklistShown);
        file.hud.maxSubtaskRowsShown = clampLimit(file.hud.maxSubtaskRowsShown);
        file.hud.maxPinnedTasks = clampLimit(file.hud.maxPinnedTasks);
    }

    public static int clampLimit(int value) {
        return Math.max(1, Math.min(10, value));
    }

    public Hud hud() {
        return file.hud;
    }

    public void resetHud() {
        file.hud = new Hud();
        save();
    }

    public void save() {
        try {
            Files.createDirectories(path.getParent());
            try (Writer out = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
                GSON.toJson(file, out);
            }
        } catch (IOException | JsonIOException e) {
            TaskNH.LOGGER.warn("tasknh: could not write {}", path, e);
        }
    }

    void setWorld(UUID id) {
        world = id == null ? null : id.toString();
    }

    private World current() {
        if (world == null) return new World();
        World w = file.worlds.computeIfAbsent(world, k -> new World());
        if (w.pinnedTasks == null) w.pinnedTasks = new ArrayList<>();
        if (w.foldedTasks == null) w.foldedTasks = new LinkedHashMap<>();
        return w;
    }

    public List<UUID> pinned() {
        List<UUID> ids = new ArrayList<>();
        for (String s : current().pinnedTasks) {
            try {
                ids.add(UUID.fromString(s));
            } catch (IllegalArgumentException ignored) {
                // a hand edit
            }
        }
        return ids;
    }

    public boolean isPinned(UUID id) {
        return current().pinnedTasks.contains(id.toString());
    }

    public void pin(UUID id) {
        if (world != null && !isPinned(id)) {
            current().pinnedTasks.add(id.toString());
            save();
        }
    }

    public void unpin(UUID id) {
        if (current().pinnedTasks.remove(id.toString())) save();
    }

    public Fold fold(UUID id) {
        String value = current().foldedTasks.get(id.toString());
        if (value == null) return Fold.SHOW_ALL;
        try {
            return Fold.valueOf(value);
        } catch (IllegalArgumentException e) {
            return Fold.SHOW_ALL;
        }
    }

    public void setFold(UUID id, Fold fold) {
        if (world == null) return;
        if (fold == Fold.SHOW_ALL) current().foldedTasks.remove(id.toString());
        else current().foldedTasks.put(id.toString(), fold.name());
        save();
    }

    /** Drops pins and folds of tasks the world no longer has, saving once if anything changed. */
    void removeStale(Set<UUID> existing) {
        if (world == null) return;
        boolean changed = current().pinnedTasks.removeIf(s -> !contains(existing, s));
        changed |= current().foldedTasks.keySet().removeIf(s -> !contains(existing, s));
        if (changed) save();
    }

    private static boolean contains(Set<UUID> ids, String s) {
        try {
            return ids.contains(UUID.fromString(s));
        } catch (IllegalArgumentException e) {
            return false;
        }
    }
}
