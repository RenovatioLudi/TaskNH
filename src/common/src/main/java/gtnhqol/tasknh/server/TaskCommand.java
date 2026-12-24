package gtnhqol.tasknh.server;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonIOException;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import gtnhqol.tasknh.Mc;
import gtnhqol.tasknh.data.Task;
import gtnhqol.tasknh.data.TaskJson;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;

/** {@code /tasknh} (command/TaskNHCommand.java), plus {@code /tasknh team} for servers without FTB Teams. */
public final class TaskCommand {

    private static final String USAGE = "/tasknh <list|reload|gui|create <title>|assign <id> <player>|"
            + "unassign <id> <player>|done <id>|export [name]|import <name>|open <taskId>>";
    private static final String TEAM_USAGE = "/tasknh team <invite <player>|accept|deny|leave|kick <player>|info>";

    private TaskCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("tasknh")
                .executes(c -> say(c, Component.literal(USAGE)))
                .then(Commands.literal("list").executes(TaskCommand::list))
                .then(Commands.literal("reload").executes(TaskCommand::reload))
                .then(Commands.literal("gui").executes(TaskCommand::gui))
                .then(Commands.literal("create").executes(usage("tasknh.cmd.usage.create"))
                        .then(Commands.argument("title", greedy())
                                .executes(TaskCommand::create)))
                .then(Commands.literal("assign").executes(usage("tasknh.cmd.usage.assign"))
                        .then(Commands.argument("id", word())
                                .executes(usage("tasknh.cmd.usage.assign"))
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(c -> assign(c, true)))))
                .then(Commands.literal("unassign").executes(usage("tasknh.cmd.usage.unassign"))
                        .then(Commands.argument("id", word())
                                .executes(usage("tasknh.cmd.usage.unassign"))
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(c -> assign(c, false)))))
                .then(Commands.literal("done").executes(usage("tasknh.cmd.usage.done"))
                        .then(Commands.argument("id", word()).executes(TaskCommand::done)))
                .then(Commands.literal("export").executes(c -> export(c, "export"))
                        .then(Commands.argument("name", word())
                                .executes(c -> export(c, StringArgumentType.getString(c, "name")))))
                .then(Commands.literal("import").executes(usage("tasknh.cmd.usage.import"))
                        .then(Commands.argument("name", word()).executes(TaskCommand::importTasks)))
                .then(Commands.literal("open").executes(usage("tasknh.cmd.usage.open"))
                        .then(Commands.argument("id", word()).executes(TaskCommand::open)))
                .then(Commands.literal("team")
                        .executes(c -> say(c, Component.literal(TEAM_USAGE)))
                        .then(Commands.literal("invite").then(Commands.argument("player", EntityArgument.player())
                                .executes(TaskCommand::invite)))
                        .then(Commands.literal("accept").executes(c -> answer(c, true)))
                        .then(Commands.literal("deny").executes(c -> answer(c, false)))
                        .then(Commands.literal("leave").executes(TaskCommand::leaveTeam))
                        .then(Commands.literal("kick").then(Commands.argument("player", word())
                                .executes(TaskCommand::kick)))
                        .then(Commands.literal("info").executes(TaskCommand::info))));
    }

    private static int say(CommandContext<CommandSourceStack> c, Component message) {
        c.getSource().sendSuccess(() -> message, false);
        return Command.SINGLE_SUCCESS;
    }

    private static int fail(CommandContext<CommandSourceStack> c, String key, Object... args) {
        say(c, Text.tr(key, args));
        return 0;
    }

    private static Command<CommandSourceStack> usage(String key) {
        return c -> fail(c, key);
    }

    private static TaskServer server(CommandContext<CommandSourceStack> c) {
        return TaskServer.of(c.getSource().getServer());
    }

    /** The player running the command, or null after telling a console that it must be a player. */
    private static ServerPlayer player(CommandContext<CommandSourceStack> c) {
        if (c.getSource().getEntity() instanceof ServerPlayer player) return player;
        fail(c, "tasknh.cmd.must_be_player");
        return null;
    }

    private static int list(CommandContext<CommandSourceStack> c) {
        // a console has no board: GTNH answers it as someone without a team
        if (!(c.getSource().getEntity() instanceof ServerPlayer player)) return fail(c, "tasknh.cmd.not_in_team");
        TaskServer server = server(c);
        Collection<Task> tasks = server.store.tasks(server.teams.teamOf(player.getUUID()));
        if (tasks.isEmpty()) return say(c, Text.tr("tasknh.cmd.no_tasks"));
        for (Task task : tasks) {
            MutableComponent id = Component.literal("[" + task.id.toString().substring(0, 8) + "]");
            id.setStyle(Mc.command(id.getStyle().withUnderlined(true), "/tasknh open " + task.id, false,
                    Text.tr("tasknh.cmd.list_open_tooltip")));
            say(c, Component.empty().append(id).append(" " + task.title + " (" + task.status.name() + ")"));
        }
        return say(c, Text.tr("tasknh.cmd.list_open_hint").withStyle(ChatFormatting.GOLD));
    }

    private static int reload(CommandContext<CommandSourceStack> c) {
        if (!Mc.isOp(c.getSource())) return fail(c, "tasknh.cmd.no_permission");
        TaskServer server = server(c);
        for (ServerPlayer player : server.minecraft.getPlayerList().getPlayers()) {
            server.sync(server.teams.teamOf(player.getUUID()));
        }
        return say(c, Text.tr("tasknh.cmd.synced"));
    }

    private static int gui(CommandContext<CommandSourceStack> c) {
        if (c.getSource().getEntity() instanceof ServerPlayer player) {
            server(c).open(player, null);
            return Command.SINGLE_SUCCESS;
        }
        return fail(c, "tasknh.cmd.gui_client_only");
    }

    private static int create(CommandContext<CommandSourceStack> c) {
        ServerPlayer player = player(c);
        if (player == null) return 0;
        TaskServer server = server(c);
        String title = StringArgumentType.getString(c, "title");
        if (title.length() > Task.MAX_TITLE) title = title.substring(0, Task.MAX_TITLE);
        UUID team = server.teams.teamOf(player.getUUID());
        Task task = new Task(UUID.randomUUID(), title, "", Task.Status.OPEN);
        if (!server.room(team, 1) || !server.fits(team, task)) return fail(c, "tasknh.cmd.board_full");
        server.store.add(team, task);
        server.sync(team);
        return say(c, Text.tr("tasknh.cmd.created", task.id.toString().substring(0, 8), title));
    }

    /** 26.4 cannot start a server with Brigadier's own argument types in a command, so it gets Minecraft's wrappers. */
    private static com.mojang.brigadier.arguments.ArgumentType<String> word() {
        //#if >=26.4
        return net.minecraft.commands.arguments.StringArgument.word();
        //#else
        return StringArgumentType.word();
        //#endif
    }

    private static com.mojang.brigadier.arguments.ArgumentType<String> greedy() {
        //#if >=26.4
        return net.minecraft.commands.arguments.StringArgument.greedyString();
        //#else
        return StringArgumentType.greedyString();
        //#endif
    }

    /** The team's task whose id starts with the argument, or null after saying there is none. */
    private static Task find(CommandContext<CommandSourceStack> c, TaskServer server, UUID team) {
        String id = StringArgumentType.getString(c, "id").toLowerCase(Locale.ROOT);
        for (Task task : server.store.tasks(team)) {
            if (task.id.toString().startsWith(id)) return task;
        }
        fail(c, "tasknh.cmd.task_not_found", id);
        return null;
    }

    private static int assign(CommandContext<CommandSourceStack> c, boolean add) throws CommandSyntaxException {
        ServerPlayer player = player(c);
        if (player == null) return 0;
        TaskServer server = server(c);
        UUID team = server.teams.teamOf(player.getUUID());
        Task task = find(c, server, team);
        if (task == null) return 0;
        ServerPlayer target = EntityArgument.getPlayer(c, "player");
        String name = Mc.name(target);
        if (add) {
            if (task.isAssigned(target.getUUID())) {
                return fail(c, "tasknh.cmd.already_assigned", name, task.title);
            }
            task.assignees.add(new Task.Assignee(target.getUUID(), System.currentTimeMillis()));
        } else {
            task.assignees.removeIf(a -> a.playerId().equals(target.getUUID()));
        }
        server.store.update(team, task);
        server.sync(team);
        say(c, Text.tr(add ? "tasknh.cmd.assigned_to" : "tasknh.cmd.unassigned_from", name, task.title));
        if (add) Mc.tell(target, Text.tr("tasknh.chat.assigned", task.title));
        return Command.SINGLE_SUCCESS;
    }

    private static int done(CommandContext<CommandSourceStack> c) {
        ServerPlayer player = player(c);
        if (player == null) return 0;
        TaskServer server = server(c);
        UUID team = server.teams.teamOf(player.getUUID());
        Task task = find(c, server, team);
        if (task == null) return 0;
        boolean wasDone = task.status == Task.Status.DONE;
        task.status = Task.Status.DONE;
        if (!wasDone) server.store.moveToEnd(team, task);
        server.store.update(team, task);
        server.sync(team);
        return say(c, Text.tr("tasknh.cmd.marked_done", task.title));
    }

    private static Path exportDir(TaskServer server) {
        return server.minecraft.getWorldPath(LevelResource.ROOT).resolve("tasknh");
    }

    private static int export(CommandContext<CommandSourceStack> c, String name) {
        if (!Mc.isOp(c.getSource())) return fail(c, "tasknh.cmd.no_permission");
        ServerPlayer player = player(c);
        if (player == null) return 0;
        TaskServer server = server(c);
        Collection<Task> tasks = server.store.tasks(server.teams.teamOf(player.getUUID()));
        JsonArray list = new JsonArray();
        for (Task task : tasks) {
            JsonObject o = TaskJson.write(task, server.ops);
            // the fields of TaskNH's export: no team-only data
            o.remove("parent");
            o.remove("order");
            o.remove("assignees");
            o.getAsJsonArray("checklist").forEach(line -> line.getAsJsonObject().remove("id"));
            list.add(o);
        }
        Path file = exportDir(server).resolve(name + ".json");
        try {
            Files.createDirectories(file.getParent());
            try (Writer out = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
                new GsonBuilder().setPrettyPrinting().create().toJson(list, out);
            }
        } catch (IOException | JsonIOException e) {
            return fail(c, "tasknh.cmd.export_failed", String.valueOf(e.getMessage()));
        }
        return say(c, Text.tr("tasknh.cmd.exported", tasks.size(), file.getFileName().toString()));
    }

    private static int importTasks(CommandContext<CommandSourceStack> c) {
        if (!Mc.isOp(c.getSource())) return fail(c, "tasknh.cmd.no_permission");
        ServerPlayer player = player(c);
        if (player == null) return 0;
        TaskServer server = server(c);
        UUID team = server.teams.teamOf(player.getUUID());
        Path file = exportDir(server).resolve(StringArgumentType.getString(c, "name") + ".json");
        if (!Files.isRegularFile(file)) return fail(c, "tasknh.cmd.file_not_found", file.getFileName().toString());
        int count = 0;
        try (Reader in = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            List<Task> tasks = new ArrayList<>();
            for (JsonElement el : JsonParser.parseReader(in).getAsJsonArray()) {
                JsonObject o = el.getAsJsonObject();
                // imported tasks are new, unassigned root tasks
                o.remove("id");
                o.remove("parent");
                o.remove("assignees");
                for (String key : new String[] {"checklist", "subtasks"}) {
                    if (o.has(key)) o.getAsJsonArray(key).forEach(line -> line.getAsJsonObject().remove("id"));
                }
                tasks.add(TaskJson.read(o, server.ops));
            }
            if (!server.room(team, tasks.size()) || !tasks.stream().allMatch(server::smallEnough)
                    || !server.fitsAll(team, tasks)) {
                return fail(c, "tasknh.cmd.board_full");
            }
            for (Task task : tasks) {
                server.store.add(team, task);
                count++;
            }
        } catch (IOException | RuntimeException e) {
            return fail(c, "tasknh.cmd.import_failed", String.valueOf(e.getMessage()));
        }
        server.sync(team);
        return say(c, Text.tr("tasknh.cmd.imported", count));
    }

    private static int open(CommandContext<CommandSourceStack> c) {
        ServerPlayer player = player(c);
        if (player == null) return 0;
        TaskServer server = server(c);
        UUID team = server.teams.teamOf(player.getUUID());
        String id = StringArgumentType.getString(c, "id");
        Task match = null;
        if (id.matches("[0-9a-fA-F]{8}")) {
            String prefix = id.toLowerCase(Locale.ROOT);
            for (Task task : server.store.tasks(team)) {
                if (!task.id.toString().startsWith(prefix)) continue;
                if (match != null) return fail(c, "tasknh.cmd.ambiguous_task_id", id);
                match = task;
            }
        } else {
            try {
                match = server.store.task(team, UUID.fromString(id));
            } catch (IllegalArgumentException e) {
                return fail(c, "tasknh.cmd.task_not_found", id);
            }
        }
        if (match == null) return fail(c, "tasknh.cmd.task_not_found", id);
        server.open(player, match.id);
        return Command.SINGLE_SUCCESS;
    }

    // ---- built-in teams ----

    /** The player and server of a team command, or null after saying why it does not apply. */
    private static ServerPlayer teamPlayer(CommandContext<CommandSourceStack> c) {
        ServerPlayer player = player(c);
        if (player == null) return null;
        if (server(c).teams.external()) {
            fail(c, "tasknh.team.external");
            return null;
        }
        return player;
    }

    private static int invite(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer player = teamPlayer(c);
        if (player == null) return 0;
        TaskServer server = server(c);
        ServerPlayer target = EntityArgument.getPlayer(c, "player");
        UUID team = server.teams.teamOf(player.getUUID());
        if (server.teams.teamOf(target.getUUID()).equals(team)) {
            return fail(c, "tasknh.team.already", Mc.name(target));
        }
        server.remember(player);
        server.remember(target);
        server.invites.put(target.getUUID(), team);
        MutableComponent accept = Component.literal(" ").append(Text.tr("tasknh.team.accept_link"));
        accept.setStyle(Mc.command(accept.getStyle(), "/tasknh team accept", true, null)
                .withColor(ChatFormatting.AQUA));
        Mc.tell(target, Text.tr("tasknh.team.invitation", Mc.name(player)).append(accept));
        return say(c, Text.tr("tasknh.team.invited", Mc.name(target)));
    }

    private static int answer(CommandContext<CommandSourceStack> c, boolean accept) {
        ServerPlayer player = teamPlayer(c);
        if (player == null) return 0;
        TaskServer server = server(c);
        UUID team = server.invites.remove(player.getUUID());
        if (team == null || server.teams.members(team).isEmpty()) return fail(c, "tasknh.team.no_invite");
        if (!accept) {
            for (ServerPlayer member : server.online(team)) {
                Mc.tell(member, Text.tr("tasknh.team.denied", Mc.name(player)));
            }
            return Command.SINGLE_SUCCESS;
        }
        server.remember(player);
        server.teams.join(player.getUUID(), team);
        server.teamChanged(player);
        for (ServerPlayer member : server.online(team)) {
            Mc.tell(member, Text.tr("tasknh.team.joined", Mc.name(player)));
        }
        return Command.SINGLE_SUCCESS;
    }

    private static int leaveTeam(CommandContext<CommandSourceStack> c) {
        ServerPlayer player = teamPlayer(c);
        if (player == null) return 0;
        TaskServer server = server(c);
        if (server.teams.members(server.teams.teamOf(player.getUUID())).size() <= 1) {
            return fail(c, "tasknh.team.alone");
        }
        server.teams.leave(player.getUUID());
        server.teamChanged(player);
        return say(c, Text.tr("tasknh.team.left"));
    }

    /** The team's founder, or its first member once the founder has left. */
    private static UUID owner(TaskServer server, UUID team) {
        Set<UUID> members = server.teams.members(team);
        return members.contains(team) || members.isEmpty() ? team : members.iterator().next();
    }

    private static int kick(CommandContext<CommandSourceStack> c) {
        ServerPlayer player = teamPlayer(c);
        if (player == null) return 0;
        TaskServer server = server(c);
        UUID team = server.teams.teamOf(player.getUUID());
        if (!owner(server, team).equals(player.getUUID())) return fail(c, "tasknh.team.not_owner");
        String name = StringArgumentType.getString(c, "player");
        for (UUID member : server.teams.members(team)) {
            if (member.equals(player.getUUID()) || !server.name(member).equalsIgnoreCase(name)) continue;
            server.teams.leave(member);
            ServerPlayer target = server.minecraft.getPlayerList().getPlayer(member);
            if (target != null) {
                server.teamChanged(target);
                Mc.tell(target, Text.tr("tasknh.team.was_kicked"));
            } else {
                server.store.lastTeam.put(member, server.teams.teamOf(member));
                server.sync(team);
                server.sendMembers(team);
            }
            return say(c, Text.tr("tasknh.team.kicked", name));
        }
        return fail(c, "tasknh.team.not_member", name);
    }

    private static int info(CommandContext<CommandSourceStack> c) {
        ServerPlayer player = teamPlayer(c);
        if (player == null) return 0;
        TaskServer server = server(c);
        UUID team = server.teams.teamOf(player.getUUID());
        List<String> names = new ArrayList<>();
        for (UUID member : server.teams.members(team)) names.add(server.name(member));
        return say(c, Text.tr("tasknh.team.info", String.join(", ", names)));
    }
}
