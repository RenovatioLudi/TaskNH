package gtnhqol.tasknh.client.map;

import com.mojang.blaze3d.platform.InputConstants;
import gtnhqol.tasknh.client.ClientTasks;
import gtnhqol.tasknh.client.TaskClient;
import gtnhqol.tasknh.client.ui.Draw;
import gtnhqol.tasknh.client.ui.KeyNames;
import gtnhqol.tasknh.data.Task;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
//#if <=1.21.1
import net.minecraft.resources.ResourceLocation;
//#else
import net.minecraft.resources.Identifier;
//#endif

/** What both map mods show of the tasks, as TaskNH's navigator package does. Uses no map mod's classes. */
final class MapTasks {

    /** The "Tasks" button. Off until pressed, and kept for the session, like Navigator's layer buttons. */
    static boolean active;

    private MapTasks() {
    }

    /** The tasks that have a marker: a location and "Show on map". */
    static List<Task> shown() {
        List<Task> shown = new ArrayList<>();
        for (Task task : ClientTasks.all()) {
            if (task.showOnMap && task.location != null && dimension(task) != null) shown.add(task);
        }
        return shown;
    }

    static ResourceKey<Level> dimension(Task task) {
        //#if <=1.21.1
        ResourceLocation id = ResourceLocation.tryParse(task.location.dimension);
        //#else
        Identifier id = Identifier.tryParse(task.location.dimension);
        //#endif
        return id == null ? null : ResourceKey.create(Registries.DIMENSION, id);
    }

    /** GTNH's mapWaypoint colours, used for the title and the map waypoint. */
    static int color(Task.Status status) {
        return switch (status) {
            case OPEN -> 0xFFAAAA;
            case IN_PROGRESS -> 0xAAAAFF;
            case DONE -> 0xAAFFAA;
        };
    }

    static String tooltipStatus(Task task) {
        return Component.translatable(task.status.translationKey()).getString();
    }

    /** Navigator's simple tooltip, which it draws itself on Xaero's map: white lines on black at alpha 180. */
    static void drawTooltip(Draw d, Task task, int mouseX, int mouseY) {
        String status = tooltipStatus(task);
        int x = mouseX + 16;
        int y = mouseY - 12;
        d.raise();
        d.fill(x, y, Math.max(d.font.width(task.title), d.font.width(status)) + 6, 2 * 11 + 6, 0xB4000000);
        d.text(task.title, x + 3, y + 3, 0xFFFFFFFF, true);
        d.text(status, x + 3, y + 14, 0xFFFFFFFF, true);
    }

    /** Whether a key pressed on a screen is Navigator's Action Key. */
    static boolean isActionKey(int code) {
        if (TaskClient.actionKey == null) return false;
        InputConstants.Key key = InputConstants.getKey(KeyNames.withoutModifier(TaskClient.actionKey.saveString()));
        return key.getType() != InputConstants.Type.MOUSE && !key.equals(InputConstants.UNKNOWN)
                && key.getValue() == code;
    }
}
