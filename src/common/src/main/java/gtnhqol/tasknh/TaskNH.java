package gtnhqol.tasknh;

import com.mojang.logging.LogUtils;
import org.slf4j.Logger;

/**
 * A team task board, ported from TaskNH for GT New Horizons. The server holds the tasks ({@code server}), the client
 * shows them ({@code client}); the loader modules (fabric/, neoforge/, and forge/ for 1.20.1) connect both to the game.
 */
public final class TaskNH {

    public static final String MODID = "tasknh";
    public static final Logger LOGGER = LogUtils.getLogger();

    /** The key that opens the window, unbound until the player sets it. */
    public static final String KEY_OPEN = "key." + MODID + ".open";
    public static final String KEY_ACTION = "key." + MODID + ".action";
    //#if <=1.21.1
    /** The controls screen section: a translation key before 26.1, a KeyMapping.Category made by the loader after. */
    public static final String CATEGORY = "key.categories." + MODID;
    //#endif

    private TaskNH() {
    }
}
