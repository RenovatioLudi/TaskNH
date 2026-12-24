package gtnhqol.tasknh.client.ui;

import java.util.UUID;

/** A player's face, 8x8. */
public final class Head extends Widget {

    private final String name;
    private final UUID id;

    public Head(int x, int y, String name, UUID id) {
        super(x, y, 8, 8);
        this.name = name;
        this.id = id;
    }

    @Override
    protected void drawSelf(Draw d, Host host) {
        d.head(name, id, x, y, w);
    }
}
