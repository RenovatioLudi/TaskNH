package gtnhqol.tasknh.client.ui;

import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/** A ModularUI2 button or toggle button. */
public final class Button extends Widget {

    public Runnable onLeft;
    public Runnable onRight;
    /** For toggles: true draws the pressed state. */
    public BooleanSupplier selected;
    /** A flat background instead of the theme texture, or null. */
    public Integer fill;
    /** The flat background while hovered, or null to keep {@link #fill}. */
    public Integer hoverFill;
    public Supplier<Icon> icon;
    /** False lets a left press this button ignores reach the widgets behind it (a row that can be dragged). */
    public boolean blocks = true;
    /** Washes the button but not its children, for the greyed out create button. */
    public Supplier<Integer> shade;

    public Button(int x, int y, int w, int h) {
        super(x, y, w, h);
    }

    public Button left(Runnable action) {
        this.onLeft = action;
        return this;
    }

    /** ModularUI's toggle buttons answer to both mouse buttons (AbstractCycleButtonWidget.onMousePressed). */
    public Button toggle(Runnable action) {
        this.onLeft = action;
        this.onRight = action;
        return this;
    }

    public Button icon(Icon value) {
        this.icon = () -> value;
        return this;
    }

    @Override
    protected void drawSelf(Draw d, Host host) {
        boolean hovered = isHovered(host);
        boolean on = selected != null && selected.getAsBoolean();
        if (fill != null) {
            d.fill(x, y, w, h, hovered && hoverFill != null ? hoverFill : fill);
        } else if (on && hovered) {
            Style.buttonPressedHovered(d, x, y, w, h);
        } else if (on) {
            Style.buttonPressed(d, x, y, w, h);
        } else {
            Style.button(d, x, y, w, h, hovered);
        }
        Icon shown = icon == null ? null : icon.get();
        if (shown != null && shown.size() == 0) {
            Style.icon(d, shown, x, y, w, h);
        } else if (shown != null) {
            Style.icon(d, shown, x + (w - shown.size()) / 2, y + (h - shown.size()) / 2, shown.size(), shown.size());
        }
        Integer wash = shade == null ? null : shade.get();
        if (wash != null) d.fill(x, y, w, h, wash);
    }

    @Override
    protected boolean press(Host host, int button, double mx, double my) {
        Runnable action = button == 0 ? onLeft : button == 1 ? onRight : null;
        if (action != null) {
            host.clickSound();
            action.run();
            return true;
        }
        return blocks;
    }
}
