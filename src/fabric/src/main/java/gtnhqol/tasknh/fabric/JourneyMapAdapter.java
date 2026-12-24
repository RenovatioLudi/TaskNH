package gtnhqol.tasknh.fabric;

import java.lang.reflect.Proxy;
import net.fabricmc.loader.api.LanguageAdapter;
import net.fabricmc.loader.api.LanguageAdapterException;
import net.fabricmc.loader.api.ModContainer;

/**
 * Builds the {@code journeymap} entrypoint. JourneyMap 6 and JourneyMap 5 (1.20.1) read the same name and ask for
 * different interfaces, and a class that fits only one makes Fabric fail the whole list, other mods' plugins included.
 * JourneyMap 6 gets the plugin; JourneyMap 5 gets an empty stand-in, which it logs as unloadable and passes over.
 */
public final class JourneyMapAdapter implements LanguageAdapter {

    @Override
    public <T> T create(ModContainer mod, String value, Class<T> type) throws LanguageAdapterException {
        if (!type.getName().startsWith("journeymap.api.v2.")) {
            return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, (proxy, method, args) -> null));
        }
        try {
            return type.cast(Class.forName(value, true, JourneyMapAdapter.class.getClassLoader())
                    .getDeclaredConstructor().newInstance());
        } catch (ReflectiveOperationException e) {
            throw new LanguageAdapterException(e);
        }
    }
}
