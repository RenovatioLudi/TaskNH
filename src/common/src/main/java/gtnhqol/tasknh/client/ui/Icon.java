package gtnhqol.tasknh.client.ui;

/** Part of a texture drawn over a button, tinted by {@code argb}. {@code size} 0 stretches it over the button. */
public record Icon(String texture, int u, int v, int uw, int vh, int texW, int texH, int argb, int size) {

    private static Icon cell(int u, int v, int h) {
        return new Icon("gui/icons", u, v, 16, h, 256, 256, 0xFFFFFFFF, 0);
    }

    public static final Icon GEAR = cell(0, 0, 16);
    public static final Icon ADD = cell(64, 0, 16);
    public static final Icon REMOVE = cell(96, 0, 16);
    public static final Icon MOVE_UP = cell(144, 0, 8);
    public static final Icon MOVE_DOWN = cell(144, 8, 8);
    public static final Icon FAVORITE = cell(0, 32, 16);
    public static final Icon LEFTLOAD = cell(32, 48, 16);
    public static final Icon SEARCH = cell(160, 48, 16);
    public static final Icon CHECKMARK = cell(176, 48, 16);
    public static final Icon FAVORITE_OUTLINE = cell(192, 48, 16);
    public static final Icon SUN = cell(224, 48, 16);
    public static final Icon MOON = cell(240, 48, 16);
    public static final Icon ARROW_DOWN = new Icon("gui/arrow_down", 0, 0, 10, 10, 10, 10, 0xFFFFFFFF, 10);
    public static final Icon ARROW_RIGHT = new Icon("gui/arrow_right", 0, 0, 10, 10, 10, 10, 0xFFFFFFFF, 10);

    public Icon tint(int color) {
        return new Icon(texture, u, v, uw, vh, texW, texH, color, size);
    }
}
