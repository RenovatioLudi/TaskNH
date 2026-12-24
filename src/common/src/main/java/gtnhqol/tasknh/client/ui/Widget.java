package gtnhqol.tasknh.client.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.network.chat.Component;

/**
 * A rectangle with children, in screen coordinates. Mouse buttons are 0 left, 1 right and 2 middle on every version.
 */
public class Widget {

    public int x;
    public int y;
    public int w;
    public int h;
    public boolean visible = true;
    public Widget parent;
    public final List<Widget> children = new ArrayList<>();
    /** Lines shown while the mouse is over this widget or its children. */
    public Supplier<List<Component>> tooltip;

    public Widget(int x, int y, int w, int h) {
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;
    }

    public <T extends Widget> T add(T child) {
        child.parent = this;
        children.add(child);
        return child;
    }

    public void moveBy(int dx, int dy) {
        x += dx;
        y += dy;
        for (Widget child : children) child.moveBy(dx, dy);
    }

    public boolean contains(double mx, double my) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    public void draw(Draw d, Host host) {
        drawSelf(d, host);
        for (Widget child : children) {
            if (child.visible) child.draw(d, host);
        }
    }

    protected void drawSelf(Draw d, Host host) {
    }

    /** Offers the press to the widgets under the mouse, topmost first. */
    public boolean dispatch(Host host, int button, double mx, double my) {
        if (!visible || !contains(mx, my)) return false;
        for (int i = children.size() - 1; i >= 0; i--) {
            if (children.get(i).dispatch(host, button, mx, my)) return true;
        }
        return press(host, button, mx, my);
    }

    /** True when this widget takes the press. */
    protected boolean press(Host host, int button, double mx, double my) {
        return false;
    }

    /** The deepest visible widget under the point, or null. */
    public Widget hit(double mx, double my) {
        if (!visible || !contains(mx, my)) return null;
        for (int i = children.size() - 1; i >= 0; i--) {
            Widget found = children.get(i).hit(mx, my);
            if (found != null) return found;
        }
        return this;
    }

    /** Whether the mouse is over this widget or one of its children. */
    public boolean isHovered(Host host) {
        for (Widget at = host.hovered(); at != null; at = at.parent) {
            if (at == this) return true;
        }
        return false;
    }
}
