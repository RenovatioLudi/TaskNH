package gtnhqol.tasknh.client.ui;

/** A vertical list with ModularUI2's scrollbar on its right edge. */
public final class ScrollPane extends Widget {

    /** The offset kept across rebuilds (gui/widget/ScrollMemoryList.java). */
    public static final class Memory {
        public int scroll;
    }

    private static final int BAR = 4;
    private static final int STEP = 30;

    private final Memory memory;
    private int content;
    /** The offset the children are placed at. */
    private int applied;
    private boolean dragging;
    private int grip;

    public ScrollPane(int x, int y, int w, int h, Memory memory) {
        super(x, y, w, h);
        this.memory = memory;
    }

    /** Sets the height of the content. Call after adding the children at their unscrolled places. */
    public void layout(int height) {
        content = height;
        apply();
    }

    private void apply() {
        memory.scroll = Math.max(0, Math.min(memory.scroll, content - h));
        if (memory.scroll != applied) {
            for (Widget child : children) child.moveBy(0, applied - memory.scroll);
            applied = memory.scroll;
        }
    }

    /** Where the top of the content is on screen. */
    public int top() {
        return y - applied;
    }

    public void scroll(double wheel) {
        memory.scroll -= (int) Math.signum(wheel) * STEP;
        apply();
    }

    private boolean scrollable() {
        return content > h;
    }

    private int barLength() {
        return Math.max(4, (int) ((double) h * h / content));
    }

    private int barStart() {
        return (int) ((h - barLength()) * (double) memory.scroll / (content - h));
    }

    @Override
    public void draw(Draw d, Host host) {
        d.scissor(x, y, w, h);
        for (Widget child : children) {
            if (child.visible && child.y + child.h > y && child.y < y + h) child.draw(d, host);
        }
        d.unscissor();
        if (scrollable()) {
            Style.scrollbar(d, x + w - BAR, y, h, barStart(), barLength());
            Style.scrollShadow(d, x, y, w, h, memory.scroll, content - h);
        }
    }

    @Override
    public boolean dispatch(Host host, int button, double mx, double my) {
        if (!visible || !contains(mx, my)) return false;
        if (scrollable() && mx >= x + w - BAR) {
            if (button == 0) {
                int top = y + barStart();
                grip = my >= top && my < top + barLength() ? (int) (my - top) : barLength() / 2;
                dragging = true;
                drag(my);
            }
            return true;
        }
        return super.dispatch(host, button, mx, my);
    }

    public void drag(double my) {
        if (!dragging || !scrollable()) return;
        int range = h - barLength();
        if (range <= 0) return;
        memory.scroll = (int) Math.round((my - grip - y) * (content - h) / range);
        apply();
    }

    public boolean dragging() {
        return dragging;
    }

    public void release() {
        dragging = false;
    }
}
