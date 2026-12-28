package gtnhqol.tasknh.client.ui;

/** A key binding's saved name. Plain Java, so tools/unit.sh can test it. */
public final class KeyNames {

    private KeyNames() {}

    /** The key alone: NeoForge 26.4 builds add the modifier to the saved name, as in "key.mouse.middle:CONTROL". */
    public static String withoutModifier(String saved) {
        int modifier = saved.indexOf(':');
        return modifier < 0 ? saved : saved.substring(0, modifier);
    }
}
