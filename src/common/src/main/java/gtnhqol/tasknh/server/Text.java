package gtnhqol.tasknh.server;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gtnhqol.tasknh.TaskNH;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * The server's chat messages: translated by the client, with the English text as a fallback for a client that does not
 * have the mod's language files.
 */
final class Text {

    private static final JsonObject ENGLISH = english();

    private Text() {
    }

    private static JsonObject english() {
        try (InputStream in = Text.class.getResourceAsStream("/assets/" + TaskNH.MODID + "/lang/en_us.json");
                Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        } catch (IOException | RuntimeException e) {
            TaskNH.LOGGER.warn("tasknh: no English strings", e);
            return new JsonObject();
        }
    }

    static MutableComponent tr(String key, Object... args) {
        String fallback = ENGLISH.has(key) ? ENGLISH.get(key).getAsString() : key;
        return Component.translatableWithFallback(key, fallback, args);
    }
}
