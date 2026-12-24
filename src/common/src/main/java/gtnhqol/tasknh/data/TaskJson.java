package gtnhqol.tasknh.data;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.DynamicOps;
import gtnhqol.tasknh.Mc;
import java.util.Map;
import java.util.UUID;
import net.minecraft.world.item.ItemStack;

/**
 * Tasks as JSON, the form the world file, the packets and /tasknh export share. The keys are those of TaskNH's export;
 * items are stored with the game's item codec, so components survive.
 */
public final class TaskJson {

    private static final int MAX_ITEM_DEPTH = 64;

    private TaskJson() {
    }

    public static JsonObject write(Task t, DynamicOps<JsonElement> ops) {
        JsonObject obj = new JsonObject();
        obj.addProperty("id", t.id.toString());
        obj.addProperty("title", t.title);
        obj.addProperty("description", t.description);
        obj.addProperty("status", t.status.name());
        putStack(obj, "iconStack", t.iconItem, ops);
        putStack(obj, "trackStack", t.trackItem, ops);
        if (t.trackItemCount > 1) obj.addProperty("trackItemCount", t.trackItemCount);
        if (t.completeOnChecklist) obj.addProperty("completeOnChecklist", true);
        obj.addProperty("showOnMap", t.showOnMap);
        if (t.location != null) {
            JsonObject loc = new JsonObject();
            loc.addProperty("x", t.location.x);
            loc.addProperty("y", t.location.y);
            loc.addProperty("z", t.location.z);
            loc.addProperty("dimension", t.location.dimension);
            loc.addProperty("label", t.location.label);
            obj.add("location", loc);
        }
        if (t.parentId != null) obj.addProperty("parent", t.parentId.toString());
        obj.addProperty("order", t.order);
        if (!t.assignees.isEmpty()) {
            JsonArray assignees = new JsonArray();
            for (Task.Assignee a : t.assignees) {
                JsonObject o = new JsonObject();
                o.addProperty("player", a.playerId().toString());
                o.addProperty("assignedAt", a.assignedAt());
                assignees.add(o);
            }
            obj.add("assignees", assignees);
        }
        JsonArray checklist = new JsonArray();
        for (Task.Check c : t.checklist) {
            JsonObject o = new JsonObject();
            o.addProperty("id", c.id.toString());
            o.addProperty("title", c.title);
            o.addProperty("checked", c.checked);
            putStack(o, "trackStack", c.trackItem, ops);
            if (c.trackItemCount > 1) o.addProperty("trackItemCount", c.trackItemCount);
            if (!c.trackOre.isEmpty()) o.addProperty("trackOre", c.trackOre);
            checklist.add(o);
        }
        obj.add("checklist", checklist);
        return obj;
    }

    /** Reads what {@link #write} wrote. Throws a RuntimeException for text that is no task. */
    public static Task read(JsonObject obj, DynamicOps<JsonElement> ops) {
        UUID id = obj.has("id") ? UUID.fromString(obj.get("id").getAsString()) : UUID.randomUUID();
        Task t = new Task(id, limit(obj.get("title").getAsString(), Task.MAX_TITLE),
                limit(string(obj, "description"), Task.MAX_DESCRIPTION),
                Task.Status.valueOf(obj.get("status").getAsString()));
        t.iconItem = stack(obj, "iconStack", ops);
        t.trackItem = stack(obj, "trackStack", ops);
        // TaskNH's older "modid:item:meta" strings, matched by name only
        if (t.iconItem.isEmpty()) t.iconItem = legacyStack(obj, "iconItem");
        if (t.trackItem.isEmpty()) t.trackItem = legacyStack(obj, "trackItem");
        if (obj.has("trackItemCount")) t.trackItemCount = Task.clampTrackItemCount(obj.get("trackItemCount").getAsInt());
        if (obj.has("completeOnChecklist")) t.completeOnChecklist = obj.get("completeOnChecklist").getAsBoolean();
        if (obj.has("showOnMap")) t.showOnMap = obj.get("showOnMap").getAsBoolean();
        if (obj.has("location")) {
            JsonObject loc = obj.getAsJsonObject("location");
            t.location = new Task.Location(dimension(loc), loc.get("x").getAsInt(), loc.get("y").getAsInt(),
                    loc.get("z").getAsInt(), limit(string(loc, "label"), Task.MAX_TITLE));
        }
        if (obj.has("parent")) t.parentId = UUID.fromString(obj.get("parent").getAsString());
        if (obj.has("order")) t.order = obj.get("order").getAsInt();
        if (obj.has("assignees")) {
            for (JsonElement el : obj.getAsJsonArray("assignees")) {
                if (t.assignees.size() >= Task.MAX_ASSIGNEES) break;
                JsonObject o = el.getAsJsonObject();
                t.assignees.add(new Task.Assignee(UUID.fromString(o.get("player").getAsString()),
                        o.has("assignedAt") ? o.get("assignedAt").getAsLong() : 0L));
            }
        }
        // "subtasks" is the checklist's name before TaskNH renamed it, still accepted on import
        String key = obj.has("checklist") ? "checklist" : "subtasks";
        if (obj.has(key)) {
            for (JsonElement el : obj.getAsJsonArray(key)) {
                if (t.checklist.size() >= Task.MAX_CHECKLIST) break;
                JsonObject o = el.getAsJsonObject();
                Task.Check c = new Task.Check(
                        o.has("id") ? UUID.fromString(o.get("id").getAsString()) : UUID.randomUUID(),
                        limit(o.get("title").getAsString(), Task.MAX_TITLE),
                        o.has("checked") && o.get("checked").getAsBoolean());
                c.trackItem = stack(o, "trackStack", ops);
                if (o.has("trackItemCount")) {
                    c.trackItemCount = Task.clampTrackItemCount(o.get("trackItemCount").getAsInt());
                }
                String ore = string(o, "trackOre");
                c.trackOre = ore.length() > Task.MAX_TITLE ? "" : ore;
                t.checklist.add(c);
            }
        }
        return t;
    }

    /** A dimension id; a number is a 1.7.10 dimension from a TaskNH export (0, -1, 1). */
    private static String dimension(JsonObject loc) {
        if (!loc.has("dimension")) return "minecraft:overworld";
        String value = loc.get("dimension").getAsString();
        return switch (value) {
            case "0" -> "minecraft:overworld";
            case "-1" -> "minecraft:the_nether";
            case "1" -> "minecraft:the_end";
            default -> value;
        };
    }

    private static void putStack(JsonObject obj, String key, ItemStack stack, DynamicOps<JsonElement> ops) {
        if (stack.isEmpty()) return;
        ItemStack.CODEC.encodeStart(ops, stack).result().ifPresent(json -> obj.add(key, json));
    }

    /** The stack under {@code key}, or empty when there is none or the item is not installed. */
    private static ItemStack stack(JsonObject obj, String key, DynamicOps<JsonElement> ops) {
        // the codec recurses once per level, and a client can send as many levels as it likes
        if (!obj.has(key) || deeperThan(obj.get(key), MAX_ITEM_DEPTH)) return ItemStack.EMPTY;
        return ItemStack.CODEC.parse(ops, obj.get(key)).result().orElse(ItemStack.EMPTY);
    }

    static boolean deeperThan(JsonElement element, int levels) {
        if (element.isJsonObject()) {
            if (levels == 0) return true;
            for (Map.Entry<String, JsonElement> e : element.getAsJsonObject().entrySet()) {
                if (deeperThan(e.getValue(), levels - 1)) return true;
            }
        } else if (element.isJsonArray()) {
            if (levels == 0) return true;
            for (JsonElement child : element.getAsJsonArray()) {
                if (deeperThan(child, levels - 1)) return true;
            }
        }
        return false;
    }

    private static ItemStack legacyStack(JsonObject obj, String key) {
        String[] parts = string(obj, key).split(":");
        return parts.length < 2 ? ItemStack.EMPTY : Mc.itemByName(parts[0] + ":" + parts[1]);
    }

    private static String string(JsonObject obj, String key) {
        return obj.has(key) ? obj.get(key).getAsString() : "";
    }

    private static String limit(String value, int max) {
        return value.length() > max ? value.substring(0, max) : value;
    }
}
