package gtnhqol.tasknh.client.ui;

/** What a widget needs from the screen holding it. */
public interface Host {

    /** The widget under the mouse, or null. */
    Widget hovered();

    void clickSound();

    TextField focused();

    /** Moves keyboard focus, which commits the field that had it. Null only removes focus. */
    void focus(TextField field);

    /** Ticks since the screen opened, for the blinking cursor and double clicks. */
    int ticks();
}
