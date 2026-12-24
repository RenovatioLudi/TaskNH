package gtnhqol.tasknh.client.map;

import gtnhqol.tasknh.data.Task;
import java.util.UUID;

/** What Xaero's map and minimap share: the marker as TaskMapRenderStep draws it on Xaero's maps. */
final class XaeroDraw {

    /** A marker on one of Xaero's maps. */
    record Marker(UUID id, int x, int y, int z, Task.Status status, String title) {
    }

    private XaeroDraw() {
    }

    /** GTNH's mapFill colours at alpha 200. */
    static int fill(Task.Status status) {
        return switch (status) {
            case OPEN -> 0xC8888800;
            case IN_PROGRESS -> 0xC8004488;
            case DONE -> 0xC8228822;
        };
    }

    static String letter(Task.Status status) {
        return switch (status) {
            case OPEN -> "O";
            case IN_PROGRESS -> "~";
            case DONE -> "V";
        };
    }
}
