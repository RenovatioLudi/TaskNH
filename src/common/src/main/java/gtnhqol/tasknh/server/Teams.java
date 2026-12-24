package gtnhqol.tasknh.server;

import gtnhqol.tasknh.TaskNH;
import java.lang.reflect.Method;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Who shares a board. GTNH asks GTNHLib's teams; here FTB Teams answers when it is installed, and otherwise the mod's
 * own teams ({@code /tasknh team}). Every player starts alone, in a team named by their own id.
 */
final class Teams {

    private final TaskStore store;
    private final Ftb ftb = Ftb.find();

    Teams(TaskStore store) {
        this.store = store;
    }

    /** Whether FTB Teams decides the teams, and /tasknh team is off. */
    boolean external() {
        return ftb != null;
    }

    UUID teamOf(UUID player) {
        if (ftb != null) {
            UUID team = ftb.teamOf(player);
            if (team != null) return team;
        }
        return store.membership.getOrDefault(player, player);
    }

    Set<UUID> members(UUID team) {
        if (ftb != null) {
            Set<UUID> members = ftb.members(team);
            if (members != null) return members;
        }
        Set<UUID> members = new LinkedHashSet<>();
        for (UUID player : store.lastTeam.keySet()) {
            if (teamOf(player).equals(team)) members.add(player);
        }
        for (UUID player : store.membership.keySet()) {
            if (teamOf(player).equals(team)) members.add(player);
        }
        // a team made by leaving one has an id of its own, which is no player
        boolean player = store.lastTeam.containsKey(team) || store.names.containsKey(team)
                || store.membership.containsKey(team);
        if (player && teamOf(team).equals(team)) members.add(team);
        return members;
    }

    /** Puts a player into a built-in team. */
    void join(UUID player, UUID team) {
        if (team.equals(player)) store.membership.remove(player);
        else store.membership.put(player, team);
        store.setDirty();
    }

    /** Takes a player out of a built-in team, into an empty one of their own. */
    void leave(UUID player) {
        store.membership.remove(player);
        // their own id may still name the team they founded and are leaving
        boolean taken = members(player).stream().anyMatch(other -> !other.equals(player));
        if (taken) store.membership.put(player, UUID.randomUUID());
        store.setDirty();
    }

    /** FTB Teams through reflection, so the mod needs it neither to build nor to run. */
    private static final class Ftb {

        private final Object api;
        private final Method loaded;
        private final Method manager;
        private final Method teamForPlayer;
        private final Method teamById;
        private final Method id;
        private final Method members;

        private Ftb(Object api, Class<?> apiType, Class<?> managerType, Class<?> teamType) throws NoSuchMethodException {
            this.api = api;
            loaded = apiType.getMethod("isManagerLoaded");
            manager = apiType.getMethod("getManager");
            teamForPlayer = managerType.getMethod("getTeamForPlayerID", UUID.class);
            teamById = managerType.getMethod("getTeamByID", UUID.class);
            id = teamType.getMethod("getTeamId");
            members = teamType.getMethod("getMembers");
        }

        static Ftb find() {
            try {
                Class<?> entry = Class.forName("dev.ftb.mods.ftbteams.api.FTBTeamsAPI");
                Object api = entry.getMethod("api").invoke(null);
                return new Ftb(api, Class.forName("dev.ftb.mods.ftbteams.api.FTBTeamsAPI$API"),
                        Class.forName("dev.ftb.mods.ftbteams.api.TeamManager"),
                        Class.forName("dev.ftb.mods.ftbteams.api.Team"));
            } catch (ClassNotFoundException e) {
                return null;
            } catch (ReflectiveOperationException | LinkageError e) {
                TaskNH.LOGGER.warn("tasknh: FTB Teams is installed but its API is not the expected one; "
                        + "using the built-in teams", e);
                return null;
            }
        }

        UUID teamOf(UUID player) {
            Object team = lookup(teamForPlayer, player);
            return team == null ? null : (UUID) call(id, team);
        }

        @SuppressWarnings("unchecked")
        Set<UUID> members(UUID team) {
            Object found = lookup(teamById, team);
            return found == null ? null : (Set<UUID>) call(members, found);
        }

        private Object lookup(Method method, UUID key) {
            if (!(Boolean) call(loaded, api)) return null;
            Optional<?> found = (Optional<?>) call(method, call(manager, api), key);
            return found.orElse(null);
        }

        private static Object call(Method method, Object on, Object... args) {
            try {
                return method.invoke(on, args);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }
    }
}
