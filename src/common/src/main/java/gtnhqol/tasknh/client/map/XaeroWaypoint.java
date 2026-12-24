package gtnhqol.tasknh.client.map;

import gtnhqol.tasknh.TaskNH;
import gtnhqol.tasknh.data.Task;
import java.util.UUID;
//#if <=1.21.1
import net.minecraft.resources.ResourceLocation;
//#else
import net.minecraft.resources.Identifier;
//#endif
import xaero.common.minimap.waypoints.Waypoint;
import xaero.hud.minimap.BuiltInHudModules;
import xaero.hud.minimap.module.MinimapSession;
import xaero.hud.minimap.waypoint.WaypointColor;
import xaero.hud.minimap.world.container.MinimapWorldContainer;

/**
 * The Action Key's waypoint on Xaero's maps, white with the title's first letter like Navigator's. It goes into the
 * minimap's third party waypoints, which are not saved.
 */
final class XaeroWaypoint {

    /** Whether Xaero's Minimap, which holds waypoints, is installed. */
    static boolean minimap;

    private static UUID task;
    /** The container that has the waypoint: one per dimension, and only one waypoint is meant to exist. */
    private static MinimapWorldContainer placedIn;
    /** The waypoint world it was placed in: another one after leaving, where nothing is placed yet. */
    private static Object placedRoot;

    private XaeroWaypoint() {
    }

    static void toggle(Task target) {
        if (!minimap || target.location == null) return;
        MinimapSession session = BuiltInHudModules.MINIMAP.getCurrentSession();
        if (session == null || session.getWorldManager().getCurrentWorld() == null) return;
        var root = session.getWorldManager().getCurrentWorld().getContainer().getRoot();
        MinimapWorldContainer container = root.addSubContainer(root.getPath()
                .resolve(session.getDimensionHelper().getDimensionDirectoryName(MapTasks.dimension(target))));
        //#if <=1.20.1
        ResourceLocation origin = new ResourceLocation(TaskNH.MODID, "tasks");
        //#elif <=1.21.1
        ResourceLocation origin = ResourceLocation.fromNamespaceAndPath(TaskNH.MODID, "tasks");
        //#else
        Identifier origin = Identifier.fromNamespaceAndPath(TaskNH.MODID, "tasks");
        //#endif
        if (root != placedRoot) {
            placedRoot = root;
            placedIn = null;
            task = null;
        }
        boolean had = false;
        if (placedIn != null) {
            var placed = placedIn.getThirdPartyWaypointManager().get(origin);
            had = target.id.equals(task) && placed.get("task") != null;
            placed.remove("task");
        }
        var waypoints = container.getThirdPartyWaypointManager().get(origin);
        waypoints.remove("task");
        task = null;
        placedIn = null;
        if (had) return;
        String initial = target.title.isEmpty() ? "T" : target.title.substring(0, 1);
        waypoints.add("task", new Waypoint(target.location.x, target.location.y, target.location.z, target.title,
                initial, WaypointColor.WHITE));
        task = target.id;
        placedIn = container;
    }
}
