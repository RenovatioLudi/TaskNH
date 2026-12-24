package gtnhqol.tasknh.client.ui;

import java.util.List;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/**
 * ModularUI2 text: no shadow, centred vertically, wrapped at the widget width. {@code align} is 0 left, 0.5 centre or
 * 1 right.
 */
public class Label extends Widget {

    public Supplier<Component> text;
    public float align;
    /** Null takes the theme's text colour. */
    public IntSupplier color;

    public Label(int x, int y, int w, int h, Component text) {
        this(x, y, w, h, () -> text);
    }

    public Label(int x, int y, int w, int h, Supplier<Component> text) {
        super(x, y, w, h);
        this.text = text;
    }

    public Label center() {
        align = 0.5f;
        return this;
    }

    public Label right() {
        align = 1;
        return this;
    }

    public Label color(int argb) {
        color = () -> argb;
        return this;
    }

    @Override
    protected void drawSelf(Draw d, Host host) {
        Component value = text.get();
        if (value.getString().isEmpty()) return;
        List<FormattedCharSequence> lines = d.font.split(value, Math.max(1, w));
        int textY = y + Math.round(h * 0.5f) - Math.round((9 * lines.size() - 1) * 0.5f);
        for (FormattedCharSequence line : lines) {
            int textX = Math.max(0, Math.round((w + 1) * align) - Math.round(d.font.width(line) * align));
            d.text(line, x + textX, textY, color == null ? Style.text() : color.getAsInt(), false);
            textY += 9;
        }
    }
}
