package gtnhqol.tasknh.client.ui;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/**
 * ModularUI2's one line text field as gui/widget/PlainTextField.java uses it. The value is handed over when the field
 * loses focus ({@code onCommit}) and, when set, on every change ({@code onChange}).
 */
public final class TextField extends Widget {

    private static final int PADDING = 4;
    private static final int BAR = 4;
    private static final int WHEEL_STEP = 30;
    private static final int TOOLTIP_WIDTH = 200;
    private static final int SELECTION = 0xFF2F72A8;

    private String value;
    /** The text the field was built with, or last handed over. */
    private String initial;
    private int cursor;
    private int anchor;
    private int scroll;
    /** The cursor position last scrolled into view, so the wheel and the bar can look elsewhere. */
    private int shownCursor = -1;
    /** The tick the field got the keyboard, -1 while it has not. */
    private int focusedAt = -1;
    /** Where the thumb is held while its bar is dragged, or -1. */
    private int grip = -1;
    private int maxLength = 256;
    private int lastPress = -10;
    /** Counts accept expressions such as 64*8 and fall back to {@code fallback}. */
    private boolean number;
    private int fallback;
    private int max;

    public Consumer<String> onChange;
    public Consumer<String> onCommit;
    public Runnable onEnter;
    /** Selects the whole text when the screen focuses the field as it opens. */
    public boolean selectOnOpen;
    public boolean rightClickClears;
    /** Names this field across a rebuild, to give it the focus back. */
    public String key;

    public TextField(int x, int y, int w, int h, String value) {
        super(x, y, w, h);
        setValue(value);
        initial = value;
        tooltip = this::fullText;
    }

    private int overflow() {
        return Math.max(0, Minecraft.getInstance().font.width(value) - (w - 2 * PADDING));
    }

    /** The whole text, wrapped, while it does not fit the box. */
    private List<Component> fullText() {
        List<Component> lines = new ArrayList<>();
        if (overflow() == 0) return lines;
        var font = Minecraft.getInstance().font;
        String rest = value;
        while (!rest.isEmpty()) {
            int fits = Math.max(1, font.plainSubstrByWidth(rest, TOOLTIP_WIDTH).length());
            int space = fits < rest.length() ? rest.lastIndexOf(' ', fits) : -1;
            if (space > 0) fits = space + 1;
            lines.add(Component.literal(rest.substring(0, fits)));
            rest = rest.substring(fits);
        }
        return lines;
    }

    private int barLength() {
        int view = w - 2 * PADDING;
        return Math.max(BAR + 1, (int) ((double) w * view / (view + overflow())));
    }

    /** Whether the wheel had anything to scroll. */
    public boolean wheel(double amount) {
        int most = overflow();
        if (most == 0) return false;
        scroll = Math.max(0, Math.min(most, scroll - (int) Math.signum(amount) * WHEEL_STEP));
        return true;
    }

    public boolean holdingBar() {
        return grip >= 0;
    }

    public void dragBar(double mx) {
        int range = w - barLength();
        if (grip < 0 || range <= 0) return;
        scroll = (int) Math.max(0, Math.min(overflow(), Math.round((mx - grip - x) * overflow() / range)));
    }

    public void releaseBar() {
        grip = -1;
    }

    /** Whether the player changed the text. An untouched field must not write over a teammate's change. */
    public boolean dirty() {
        return !value.equals(initial);
    }

    public void selectAll() {
        anchor = 0;
        cursor = value.length();
    }

    /** Takes over from the field this one replaces: what was typed there, and the cursor. */
    public void resume(TextField old) {
        boolean typed = old.dirty();
        if (typed) value = old.value;
        cursor = Math.min(old.cursor, value.length());
        anchor = Math.min(old.anchor, value.length());
        scroll = old.scroll;
        if (typed) changed();
    }

    public TextField maxLength(int length) {
        maxLength = length;
        return this;
    }

    public TextField number(int fallbackValue, int maxValue) {
        number = true;
        fallback = fallbackValue;
        max = maxValue;
        return this;
    }

    public String value() {
        return value;
    }

    public void setValue(String text) {
        value = text;
        cursor = anchor = value.length();
    }

    /** Shows what was stored for the typed text, so that losing the focus does not store it again. */
    public void saved(int stored) {
        setValue(String.valueOf(stored));
        initial = value;
    }

    /** Called by the screen when the focus moves away. */
    public void commit() {
        anchor = cursor;
        scroll = 0;
        if (number) {
            double result = evaluate(value, fallback);
            setValue(String.valueOf(Math.max(1, Math.min(max, (int) result))));
        }
        // a field with nowhere to put its text stays dirty, so a rebuild carries the draft over
        if (onCommit == null) return;
        onCommit.accept(value);
        initial = value;
    }

    private void changed() {
        if (onChange != null) onChange.accept(value);
    }

    @Override
    protected void drawSelf(Draw d, Host host) {
        Style.textField(d, x, y, w, h);
        boolean focused = host.focused() == this;
        int view = w - 2 * PADDING;
        int cursorAt = d.font.width(value.substring(0, cursor));
        if (focused && cursor != shownCursor) {
            if (cursorAt - scroll > view) scroll = cursorAt - view;
            if (cursorAt < scroll) scroll = cursorAt;
        }
        shownCursor = focused ? cursor : -1;
        scroll = Math.max(0, Math.min(scroll, overflow()));
        int textX = x + PADDING - scroll;
        int textY = y + Math.round(h * 0.5f) - 4;
        d.scissor(x + 1, y + 1, w - 2, h - 2);
        if (focused && anchor != cursor) {
            int from = d.font.width(value.substring(0, Math.min(anchor, cursor)));
            int to = d.font.width(value.substring(0, Math.max(anchor, cursor)));
            d.fill(textX + from, textY - 1, to - from, 10, SELECTION);
        }
        d.text(value, textX, textY, Colors.WHITE, false);
        // shown from the moment of focus, then ten ticks off and on; 0.6 wide, just left of the next letter
        // (ModularUI2 BaseTextFieldWidget.java:49, TextFieldRenderer.drawCursor)
        if (!focused) {
            focusedAt = -1;
        } else {
            if (focusedAt < 0) focusedAt = host.ticks();
            if ((host.ticks() - focusedAt) / 10 % 2 == 0) {
                d.push();
                d.translate(textX + cursorAt - 0.8f, textY - 1);
                d.scale(0.1f);
                d.fill(0, 0, 6, 90, Colors.WHITE);
                d.pop();
            }
        }
        d.unscissor();
        if (overflow() > 0) {
            Style.scrollbarAcross(d, x, y + h - BAR, w, (w - barLength()) * scroll / overflow(), barLength());
            Style.scrollShadowAcross(d, x, y, w, h, scroll, overflow());
        }
    }

    @Override
    protected boolean press(Host host, int button, double mx, double my) {
        if (button == 0 && overflow() > 0 && my >= y + h - BAR) {
            int start = x + (w - barLength()) * scroll / overflow();
            grip = mx >= start && mx < start + barLength() ? (int) (mx - start) : barLength() / 2;
            dragBar(mx);
            return true;
        }
        if (button == 1) {
            // Right click focuses; only fields that opt in also clear. Losing the focus leaves ModularUI's cursor
            // at the start, so that is where a right click types.
            if (host.focused() != this) cursor = anchor = 0;
            host.focus(this);
            if (rightClickClears) {
                setValue("");
                changed();
            }
            return true;
        }
        // the middle button places the cursor as the left one does
        if (button != 0 && button != 2) return true;
        boolean twice = host.focused() == this && host.ticks() - lastPress < 6;
        lastPress = host.ticks();
        host.focus(this);
        if (twice) {
            anchor = 0;
            cursor = value.length();
        } else {
            cursor = anchor = indexAt(mx);
        }
        return true;
    }

    public void drag(double mx) {
        cursor = indexAt(mx);
    }

    private int indexAt(double mx) {
        var font = Minecraft.getInstance().font;
        int target = (int) Math.round(mx) - x - PADDING + scroll;
        int index = 0;
        while (index < value.length()) {
            int next = index + Character.charCount(value.codePointAt(index));
            int middle = (font.width(value.substring(0, index)) + font.width(value.substring(0, next))) / 2;
            if (target < middle) break;
            index = next;
        }
        return index;
    }

    /** Types the text over the selection. */
    public void insert(String text) {
        StringBuilder allowed = new StringBuilder();
        text.codePoints().filter(c -> c >= 32 && c != 127 && c != '§').forEach(allowed::appendCodePoint);
        if (allowed.length() == 0) return;
        int from = Math.min(anchor, cursor);
        int to = Math.max(anchor, cursor);
        int room = maxLength - (value.length() - (to - from));
        if (room <= 0) return;
        String added = allowed.length() > room ? allowed.substring(0, room) : allowed.toString();
        value = value.substring(0, from) + added + value.substring(to);
        cursor = anchor = from + added.length();
        changed();
    }

    /** Ctrl+V as ModularUI2 does it: the selection goes first, then one line goes in whole or not at all. */
    private void paste(String text) {
        delete(cursor);
        // Windows ends copied lines with CRLF
        String[] lines = text.replace("§", "").replace("\r", "").split("\n");
        if (lines.length == 1 && value.length() + lines[0].length() <= maxLength) insert(lines[0]);
    }

    private String selection() {
        return value.substring(Math.min(anchor, cursor), Math.max(anchor, cursor));
    }

    private void delete(int to) {
        if (anchor == cursor) anchor = to;
        int from = Math.min(anchor, cursor);
        int end = Math.max(anchor, cursor);
        if (from == end) return;
        value = value.substring(0, from) + value.substring(end);
        cursor = anchor = from;
        changed();
    }

    private void move(int to, boolean select) {
        cursor = to;
        if (!select) anchor = to;
    }

    /** The next cursor stop: one character, or with {@code word} the next word boundary. */
    private int step(int direction, boolean word) {
        int at = cursor;
        if (direction < 0) {
            if (at == 0) return 0;
            at = value.offsetByCodePoints(at, -1);
            while (word && at > 0 && !(value.charAt(at - 1) == ' ' && value.charAt(at) != ' ')) at--;
        } else {
            if (at == value.length()) return at;
            at = value.offsetByCodePoints(at, 1);
            while (word && at < value.length() && !(value.charAt(at - 1) == ' ' && value.charAt(at) != ' ')) at++;
        }
        return at;
    }

    /** Editing keys; Enter and Escape are the screen's. */
    public void key(int key, boolean control, boolean shift) {
        var keyboard = Minecraft.getInstance().keyboardHandler;
        if (control && key == InputConstants.KEY_A) {
            anchor = 0;
            cursor = value.length();
        } else if (control && key == InputConstants.KEY_C) {
            if (anchor != cursor) keyboard.setClipboard(selection());
        } else if (control && key == InputConstants.KEY_X) {
            if (anchor != cursor) {
                keyboard.setClipboard(selection());
                delete(cursor);
            }
        } else if (control && key == InputConstants.KEY_V) {
            paste(keyboard.getClipboard());
        } else if (key == InputConstants.KEY_BACKSPACE) {
            delete(step(-1, control));
        } else if (key == InputConstants.KEY_DELETE) {
            delete(step(1, control));
        } else if (key == InputConstants.KEY_LEFT) {
            move(step(-1, control), shift);
        } else if (key == InputConstants.KEY_RIGHT) {
            move(step(1, control), shift);
        } else if (key == InputConstants.KEY_HOME) {
            move(0, shift);
        } else if (key == InputConstants.KEY_END) {
            move(value.length(), shift);
        }
    }

    /** See {@link Expressions}. */
    public static double evaluate(String text, double fallback) {
        return Expressions.evaluate(text, fallback);
    }
}
