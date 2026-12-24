package gtnhqol.tasknh.client.ui;

/**
 * ModularUI2 2.4.0's look as TaskNH uses it: the two themes (assets/tasknh/themes/dark.json and
 * light.json) and the textures they tint.
 */
public final class Style {

    /** TaskNH's theme choice lasts for the game session. */
    private static boolean dark = true;

    private Style() {
    }

    public static boolean dark() {
        return dark;
    }

    public static void toggle() {
        dark = !dark;
    }

    public static int panelColor() {
        return dark ? 0xFF4A4948 : 0xFFF0F0F0;
    }

    public static int text() {
        return dark ? 0xFFE0E0E0 : 0xFF222222;
    }

    private static int buttonTint() {
        return dark ? 0xFF434241 : 0xFFDDDDDD;
    }

    private static int selectedTint() {
        return dark ? 0xFF3C3B3A : 0xFFFFFFFF;
    }

    /** The window: vanilla_background.png, a 4 px border around a flat middle. */
    public static void panel(Draw d, int x, int y, int w, int h) {
        nine(d, "gui/vanilla_background", x, y, w, h, 195, 136, 0, 195, 136, 4, 4, false, panelColor());
    }

    /** mc_button.png is 32x64: two 16x16 button states at double size, the pressed one below. */
    public static void button(Draw d, int x, int y, int w, int h, boolean hovered) {
        if (hovered) {
            nine(d, "gui/mc_button_hovered", x, y, w, h, 32, 64, 0, 32, 32, 2, 4, true, 0xFFFFFFFF);
        } else {
            nine(d, "gui/mc_button", x, y, w, h, 32, 64, 0, 32, 32, 2, 4, true, buttonTint());
        }
    }

    /** A toggle that is on. */
    public static void buttonPressed(Draw d, int x, int y, int w, int h) {
        nine(d, "gui/mc_button", x, y, w, h, 32, 64, 32, 32, 32, 2, 4, true, selectedTint());
    }

    public static void buttonPressedHovered(Draw d, int x, int y, int w, int h) {
        nine(d, "gui/mc_button_hovered", x, y, w, h, 32, 64, 32, 32, 32, 2, 4, true, 0xFFFFFFFF);
    }

    public static void textField(Draw d, int x, int y, int w, int h) {
        nine(d, "gui/display_small", x, y, w, h, 18, 18, 0, 18, 18, 1, 1, false, 0xFFFFFFFF);
    }

    public static void slot(Draw d, int x, int y, int w, int h) {
        nine(d, "gui/slot", x, y, w, h, 18, 18, 0, 18, 18, 1, 1, false, panelColor());
    }

    /** A cell of ModularUI2's icons.png, stretched to the given rectangle. */
    public static void icon(Draw d, Icon icon, int x, int y, int w, int h) {
        d.texture(Draw.texturePath(icon.texture()), x, y, w, h, icon.u(), icon.v(), icon.uw(), icon.vh(),
                icon.texW(), icon.texH(), icon.argb());
    }

    /**
     * ModularUI2's vanilla scrollbar, 4 px wide: a dark track and a thumb with grip lines in the text colour.
     */
    public static void scrollbar(Draw d, int x, int y, int h, int barStart, int barLength) {
        int w = 4;
        d.fill(x, y, w, h, 0x40000000);
        int ty = y + barStart;
        int color = panelColor();
        d.fill(x, ty, w, barLength, mix(0xFFEEEEEE, color));
        d.fill(x + 1, ty + 1, w - 1, barLength - 1, mix(0xFF666666, color));
        d.fill(x + 1, ty + 1, w - 2, barLength - 2, mix(0xFFAAAAAA, color));
        if (barLength >= w) {
            for (int line = ty + 2; line < ty + barLength - 2; line += 2) {
                d.fill(x + 2, line, w - 4, 1, text());
            }
        }
    }

    /** The same bar lying down, under a text field. */
    public static void scrollbarAcross(Draw d, int x, int y, int w, int barStart, int barLength) {
        int h = 4;
        d.fill(x, y, w, h, 0x40000000);
        int tx = x + barStart;
        d.fill(tx, y, barLength, h, mix(0xFFEEEEEE, panelColor()));
        d.fill(tx + 1, y + 1, barLength - 1, h - 1, mix(0xFF666666, panelColor()));
        d.fill(tx + 1, y + 1, barLength - 2, h - 2, mix(0xFFAAAAAA, panelColor()));
        if (barLength >= h) {
            for (int line = tx + 2; line < tx + barLength - 2; line += 2) {
                d.fill(line, y + 2, 1, h - 4, text());
            }
        }
    }

    /**
     * ModularUI2's shadow over an edge a list can still be scrolled past: it grows to 10 px and 80 % over the first
     * 30 px of hidden content (VerticalScrollData.drawScrollShadow).
     */
    public static void scrollShadow(Draw d, int x, int y, int w, int h, int scroll, int max) {
        if (scroll > 0) {
            float near = Math.min(1f, scroll / 30f);
            d.gradient(x, y, w, Math.min((int) (near * 10), h / 3), shadow(near), 0);
        }
        if (scroll < max) {
            float far = Math.min(1f, (max - scroll) / 30f);
            int size = Math.min((int) (far * 10), h / 3);
            d.gradient(x, y + h - size, w, size, 0, shadow(far));
        }
    }

    /** The same over the left and right ends of a text field, 12 px wide, drawn column by column. */
    public static void scrollShadowAcross(Draw d, int x, int y, int w, int h, int scroll, int max) {
        for (int side = 0; side < 2; side++) {
            int hidden = side == 0 ? scroll : max - scroll;
            if (hidden <= 0) continue;
            float prog = Math.min(1f, hidden / 30f);
            int size = Math.min((int) (prog * 12), w / 3);
            for (int i = 0; i < size; i++) {
                float left = 1 - (i + 0.5f) / size;
                int argb = (int) (prog * 0.8f * 255 * left) << 24 | (int) (40 * left) * 0x010101;
                d.fill(side == 0 ? x + i : x + w - 1 - i, y, 1, h, argb);
            }
        }
    }

    private static int shadow(float prog) {
        return (int) (prog * 0.8f * 255) << 24 | 0x282828;
    }

    private static int mix(int a, int b) {
        int result = 0xFF000000;
        for (int shift = 0; shift <= 16; shift += 8) {
            result |= ((a >> shift & 255) * (b >> shift & 255) / 255) << shift;
        }
        return result;
    }

    /**
     * Nine-slice drawing of the region (0, v0, regionW, regionH) of a texture. The corners are {@code border} wide on
     * screen and {@code borderTex} texels in the texture; edges and middle stretch, or repeat when {@code tiled}.
     */
    private static void nine(Draw d, String texture, int x, int y, int w, int h, int texW, int texH, int v0,
            int regionW, int regionH, int border, int borderTex, boolean tiled, int argb) {
        var tex = Draw.texturePath(texture);
        int[] xs = {x, x + border, x + w - border};
        int[] ws = {border, w - 2 * border, border};
        int[] us = {0, borderTex, regionW - borderTex};
        int[] uws = {borderTex, regionW - 2 * borderTex, borderTex};
        int[] ys = {y, y + border, y + h - border};
        int[] hs = {border, h - 2 * border, border};
        int[] vs = {v0, v0 + borderTex, v0 + regionH - borderTex};
        int[] vhs = {borderTex, regionH - 2 * borderTex, borderTex};
        int tileW = uws[1] * border / borderTex;
        int tileH = vhs[1] * border / borderTex;
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) {
                int stepX = tiled && col == 1 ? tileW : ws[col];
                int stepY = tiled && row == 1 ? tileH : hs[row];
                if (stepX <= 0 || stepY <= 0) continue;
                for (int dy = 0; dy < hs[row]; dy += stepY) {
                    for (int dx = 0; dx < ws[col]; dx += stepX) {
                        int pw = Math.min(stepX, ws[col] - dx);
                        int ph = Math.min(stepY, hs[row] - dy);
                        int uw = tiled && col == 1 ? pw * borderTex / border : uws[col];
                        int vh = tiled && row == 1 ? ph * borderTex / border : vhs[row];
                        d.texture(tex, xs[col] + dx, ys[row] + dy, pw, ph, us[col], vs[row], uw, vh, texW, texH, argb);
                    }
                }
            }
        }
    }
}
