package gtnhqol.tasknh.server;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.DynamicOps;
import gtnhqol.tasknh.Mc;
import gtnhqol.tasknh.TaskNH;
import gtnhqol.tasknh.data.Task;
import gtnhqol.tasknh.data.TaskJson;
import gtnhqol.tasknh.net.Net;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;

/**
 * The server half: the loader modules call {@link #tick}, {@link #leave}, {@link #stopping} and {@link #receive}. Made
 * for one running server and dropped when it stops.
 */
public final class TaskServer {

    private static final int MAX_REORDER = 2000;
    /** Bounds on one task and one team's board, so a hostile client cannot grow a sync past what a client accepts. */
    private static final int MAX_TASKS = 2000;
    private static final int MAX_TASK_BYTES = 30_000;
    private static final int MAX_BOARD_BYTES = 900_000;
    /** Past these a sync is not sent: 1.20.1 refuses a payload over 1 MiB, and Net stops reading at 8 MiB. */
    private static final int MAX_SYNC_BYTES = 1_000_000;
    private static final int MAX_BOARD_TEXT = 6 * 1024 * 1024;

    private static TaskServer current;

    final MinecraftServer minecraft;
    final DynamicOps<JsonElement> ops;
    final TaskStore store;
    final Teams teams;
    private final ItemTracker tracker;
    private final Map<String, Long> remindCooldowns = new HashMap<>();
    /** Pending /tasknh team invitations: invited player to team. */
    final Map<UUID, UUID> invites = new HashMap<>();
    /** The number of each player's last edit handled, echoed so their client knows a sync includes it. */
    private final Map<UUID, Long> confirmed = new HashMap<>();
    private int ticks;

    private TaskServer(MinecraftServer minecraft) {
        this.minecraft = minecraft;
        ops = Mc.jsonOps(minecraft.registryAccess());
        store = new TaskStore(minecraft.getWorldPath(LevelResource.ROOT).resolve("data/" + TaskNH.MODID + ".json"), ops);
        teams = new Teams(store);
        tracker = new ItemTracker(this);
    }

    static TaskServer of(MinecraftServer minecraft) {
        if (current == null || current.minecraft != minecraft) current = new TaskServer(minecraft);
        return current;
    }

    public static void tick(MinecraftServer minecraft) {
        TaskServer server = of(minecraft);
        server.tracker.tick();
        if (++server.ticks % 20 == 0) {
            if (server.teams.external()) {
                for (ServerPlayer player : minecraft.getPlayerList().getPlayers()) server.teamChanged(player);
            }
            server.store.save();
        }
    }

    public static void leave(ServerPlayer player) {
        if (current == null) return;
        current.store.lastSeen.put(player.getUUID(), System.currentTimeMillis());
        current.store.setDirty();
        current.tracker.forget(player.getUUID());
        current.confirmed.remove(player.getUUID());
    }

    public static void stopping(MinecraftServer minecraft) {
        if (current != null && current.minecraft == minecraft) {
            // players are logged out after this, when there is no server left to tell
            for (ServerPlayer player : minecraft.getPlayerList().getPlayers()) leave(player);
            current.store.save();
            current = null;
        }
    }

    /** A message from a client, on the server thread. */
    public static void receive(ServerPlayer player, byte[] data) {
        JsonObject message = Net.decode(data);
        if (message == null) return;
        //#if <=1.21.1
        MinecraftServer minecraft = player.getServer();
        //#else
        MinecraftServer minecraft = player.level().getServer();
        //#endif
        try {
            of(minecraft).handle(player, message);
        } catch (RuntimeException e) {
            TaskNH.LOGGER.warn("tasknh: bad message from {}", Mc.name(player), e);
        }
    }

    private void handle(ServerPlayer player, JsonObject message) {
        String type = message.get("t").getAsString();
        if (type.equals("hello")) {
            hello(player);
            return;
        }
        UUID team = teams.teamOf(player.getUUID());
        if (message.has("n")) confirmed.put(player.getUUID(), message.get("n").getAsLong());
        switch (type) {
            case "create" -> {
                Task task = TaskJson.read(message.getAsJsonObject("task"), ops);
                if (store.task(team, task.id) != null) {
                    sync(team);
                    return;
                }
                // the parent may have been nested under another task meanwhile
                if (!canNest(team, task)) task.parentId = null;
                if (room(team, 1) && fits(team, task)) store.add(team, task);
                else TaskNH.LOGGER.warn("tasknh: the board of {} is full, dropping a task from {}", team,
                        Mc.name(player));
                sync(team);
            }
            case "update" -> update(player, team, TaskJson.read(message.getAsJsonObject("task"), ops));
            case "delete" -> {
                store.delete(team, UUID.fromString(message.get("id").getAsString()));
                sync(team);
            }
            case "reorder" -> reorder(team, message.getAsJsonArray("ids"),
                    message.has("from") ? message.get("from").getAsInt() : 0);
            // an edit the client could not send: give it the board again
            case "resync" -> sync(team);
            case "remind" -> remind(player, team, UUID.fromString(message.get("id").getAsString()),
                    UUID.fromString(message.get("player").getAsString()));
            default -> TaskNH.LOGGER.warn("tasknh: unknown message {}", type);
        }
    }

    /** The client has the mod and has joined: send it the board and tell it what is new. */
    private void hello(ServerPlayer player) {
        UUID id = player.getUUID();
        // this client numbers its edits from the start
        confirmed.remove(id);
        store.names.put(id, Mc.name(player));
        store.setDirty();
        JsonObject world = Net.message("world");
        world.addProperty("id", store.worldId().toString());
        // ahead of the tasks: the client needs the world before it reads or cleans its pins
        Net.send(player, world);
        if (!teamChanged(player)) {
            UUID team = teams.teamOf(id);
            sendTasks(tasksMessage(team), List.of(player));
            sendMembers(team);
        }
        loginNotifications(player, teams.teamOf(id));
    }

    /** Notices a team change since the player was last seen; returns whether there was one (and it was synced). */
    boolean teamChanged(ServerPlayer player) {
        UUID id = player.getUUID();
        UUID now = teams.teamOf(id);
        UUID before = store.lastTeam.get(id);
        if (now.equals(before)) return false;
        store.lastTeam.put(id, now);
        store.setDirty();
        if (before == null) return false;
        boolean alone = store.lastTeam.entrySet().stream()
                // someone taken out of the team while offline is still listed under it
                .noneMatch(e -> !e.getKey().equals(id) && e.getValue().equals(before)
                        && teams.teamOf(e.getKey()).equals(before))
                && teams.members(before).stream().allMatch(id::equals);
        // A player who was alone takes their tasks with them.
        if (alone) {
            // two boards too large to send together stay apart
            if (room(now, store.tasks(before).size()) && fitsAll(now, store.tasks(before))) {
                store.merge(before, now);
            } else {
                TaskNH.LOGGER.warn("tasknh: {}'s tasks stay with their old team, the new board has no room", Mc.name(player));
            }
        }
        sync(before);
        sync(now);
        sendMembers(before);
        sendMembers(now);
        return true;
    }

    private void update(ServerPlayer sender, UUID team, Task task) {
        Task old = store.task(team, task.id);
        if (old == null) {
            sync(team);
            return;
        }
        if (!fits(team, task)) {
            TaskNH.LOGGER.warn("tasknh: {} sent a task too large to keep", Mc.name(sender));
            sync(team);
            return;
        }

        // Decided here rather than on the client, so item tracking checking the last box closes a task the same way.
        if (task.status != Task.Status.DONE && task.shouldCompleteOnChecklist()) task.status = Task.Status.DONE;

        boolean reparented = !Objects.equals(old.parentId, task.parentId);
        if (reparented && !canNest(team, task)) {
            task.parentId = old.parentId;
            reparented = false;
        }
        if (old.status != task.status || reparented) store.moveToEnd(team, task);
        store.update(team, task);

        Set<UUID> told = new HashSet<>();
        for (Task.Assignee assignee : task.assignees) {
            UUID id = assignee.playerId();
            if (old.isAssigned(id) || !told.add(id)) continue;
            ServerPlayer player = minecraft.getPlayerList().getPlayer(id);
            if (player != null) Mc.tell(player, Text.tr("tasknh.chat.assigned", task.title));
        }
        sync(team);
    }

    /** Whether one task is small enough to keep, whatever board it is on. */
    boolean smallEnough(Task task) {
        return Net.encode(taskMessage(task)).length <= MAX_TASK_BYTES;
    }

    boolean fits(UUID team, Task task) {
        return smallEnough(task) && fitsAll(team, List.of(task));
    }

    /** True when the team's board can take all of these and still be sent. */
    boolean fitsAll(UUID team, Collection<Task> more) {
        JsonObject board = tasksMessage(team);
        JsonArray list = board.getAsJsonArray("tasks");
        // an edited task takes the place of the one on the board, it is not counted a second time
        Set<String> replaced = new HashSet<>();
        for (Task task : more) replaced.add(task.id.toString());
        for (var entries = list.iterator(); entries.hasNext(); ) {
            if (replaced.contains(entries.next().getAsJsonObject().get("id").getAsString())) entries.remove();
        }
        for (Task task : more) list.add(TaskJson.write(task, ops));
        return within(board, MAX_BOARD_BYTES);
    }

    private static boolean within(JsonObject message, int bytes) {
        return message.toString().getBytes(StandardCharsets.UTF_8).length <= MAX_BOARD_TEXT
                && Net.encode(message).length <= bytes;
    }

    /** True when the team's board has room for this many more tasks. */
    boolean room(UUID team, int more) {
        return store.tasks(team).size() + more <= MAX_TASKS;
    }

    private JsonObject taskMessage(Task task) {
        JsonObject message = Net.message("update");
        message.add("task", TaskJson.write(task, ops));
        return message;
    }

    /** Records a player who may not have the mod, so their team's merges and lists see them. */
    void remember(ServerPlayer player) {
        store.names.put(player.getUUID(), Mc.name(player));
        store.setDirty();
        teamChanged(player);
    }

    /** Nesting is one level deep: the parent must be a root and the task must have no subtasks. */
    private boolean canNest(UUID team, Task task) {
        if (task.parentId == null) return true;
        Task parent = store.task(team, task.parentId);
        if (parent == null || parent.id.equals(task.id) || parent.parentId != null) return false;
        for (Task other : store.tasks(team)) {
            if (task.id.equals(other.parentId)) return false;
        }
        return true;
    }

    /** Places the tasks of {@code ids} from position {@code from} on; a long group arrives in several pieces. */
    private void reorder(UUID team, JsonArray ids, int from) {
        if (ids.size() > MAX_REORDER) return;
        for (int i = 0; i < ids.size(); i++) {
            Task task = store.task(team, UUID.fromString(ids.get(i).getAsString()));
            // a task deleted meanwhile just leaves a gap
            if (task == null || task.order == from + i) continue;
            task.order = from + i;
            store.update(team, task);
        }
        // unchanged too: the sender waits for the confirmation
        sync(team);
    }

    private void remind(ServerPlayer sender, UUID team, UUID taskId, UUID targetId) {
        Task task = store.task(team, taskId);
        // any online player, as in GTNH: /tasknh assign takes one from outside the team
        if (task == null) return;
        String key = taskId + ":" + targetId;
        long now = System.currentTimeMillis();
        Long last = remindCooldowns.get(key);
        if (last != null && now - last < ServerConfig.remindCooldownSeconds * 1000L) {
            Mc.tell(sender, Text.tr("tasknh.chat.remind.cooldown"));
            return;
        }
        ServerPlayer target = minecraft.getPlayerList().getPlayer(targetId);
        if (target == null) {
            Mc.tell(sender, Text.tr("tasknh.chat.remind.offline"));
            return;
        }
        remindCooldowns.put(key, now);
        Mc.tell(target, Text.tr("tasknh.chat.remind.prefix", Mc.name(sender)));
        Mc.tell(target, taskLink("tasknh.chat.remind.message", task));
    }

    /** The line about a task with an aqua [Open] behind it. */
    static Component taskLink(String key, Task task) {
        MutableComponent open = Component.literal(" [Open]");
        open.setStyle(Mc.command(open.getStyle(), "/tasknh open " + task.id, true, null)
                .withColor(ChatFormatting.AQUA));
        return Text.tr(key, task.title).append(open);
    }

    private void loginNotifications(ServerPlayer player, UUID team) {
        UUID id = player.getUUID();
        long lastSeen = store.lastSeen.getOrDefault(id, 0L);
        List<Task> news = new ArrayList<>();
        for (Task task : store.tasks(team)) {
            if (task.status == Task.Status.DONE) continue;
            for (Task.Assignee a : task.assignees) {
                if (a.playerId().equals(id) && a.assignedAt() > lastSeen) {
                    news.add(task);
                    break;
                }
            }
        }
        if (news.isEmpty()) return;
        if (news.size() > 1) Mc.tell(player, Text.tr("tasknh.chat.login.new_tasks", news.size()));
        for (Task task : news) Mc.tell(player, taskLink("tasknh.chat.login.task", task));
    }

    List<ServerPlayer> online(UUID team) {
        List<ServerPlayer> players = new ArrayList<>();
        for (ServerPlayer player : minecraft.getPlayerList().getPlayers()) {
            if (teams.teamOf(player.getUUID()).equals(team)) players.add(player);
        }
        return players;
    }

    private JsonObject tasksMessage(UUID team) {
        JsonObject message = Net.message("sync");
        JsonArray list = new JsonArray();
        for (Task task : store.tasks(team)) list.add(TaskJson.write(task, ops));
        message.add("tasks", list);
        return message;
    }

    void sync(UUID team) {
        List<ServerPlayer> players = online(team);
        if (!players.isEmpty()) sendTasks(tasksMessage(team), players);
    }

    private void sendTasks(JsonObject message, List<ServerPlayer> players) {
        // commands, imports and team merges can outgrow what a client can be sent
        if (!within(message, MAX_SYNC_BYTES)) {
            TaskNH.LOGGER.error("tasknh: a task board is too large to send; delete or export some of its tasks");
            return;
        }
        for (ServerPlayer player : players) {
            message.addProperty("ack", confirmed.getOrDefault(player.getUUID(), 0L));
            Net.send(player, message);
        }
    }

    void sendMembers(UUID team) {
        List<ServerPlayer> players = online(team);
        if (players.isEmpty()) return;
        JsonObject message = Net.message("members");
        JsonArray list = new JsonArray();
        for (UUID member : teams.members(team)) {
            ServerPlayer player = minecraft.getPlayerList().getPlayer(member);
            JsonObject o = new JsonObject();
            o.addProperty("id", member.toString());
            o.addProperty("name", player != null ? Mc.name(player) : name(member));
            list.add(o);
        }
        message.add("members", list);
        for (ServerPlayer player : players) Net.send(player, message);
    }

    String name(UUID player) {
        String name = store.names.get(player);
        return name != null ? name : player.toString().substring(0, 8);
    }

    void open(ServerPlayer player, UUID task) {
        JsonObject message = Net.message("open");
        if (task != null) message.addProperty("task", task.toString());
        Net.send(player, message);
    }
}
