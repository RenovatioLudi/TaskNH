package gtnhqol.tasknh.client.ui;

//#if <=1.21.1
import com.mojang.authlib.GameProfile;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.world.level.block.entity.SkullBlockEntity;
//#endif
import net.minecraft.client.Minecraft;
//#if <=1.21.1
import net.minecraft.resources.ResourceLocation;
//#else
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.component.ResolvableProfile;
//#endif

/**
 * The skin of someone who is not online, looked up by name as GTNH does (gui/widget/PlayerSkinCache.java). The default
 * skin shows until the answer is there, and stays where there is none.
 */
final class Skins {

    //#if <=1.21.1
    private static final Map<String, GameProfile> PROFILES = new HashMap<>();
    //#endif

    private Skins() {
    }

    //#if <=1.20.1
    static ResourceLocation of(String name) {
        GameProfile profile = PROFILES.get(name);
        if (profile == null) {
            profile = new GameProfile(null, name);
            PROFILES.put(name, profile);
            SkullBlockEntity.updateGameprofile(profile, filled -> PROFILES.put(name, filled));
        }
        return Minecraft.getInstance().getSkinManager().getInsecureSkinLocation(PROFILES.get(name));
    }
    //#elif <=1.21.1
    static ResourceLocation of(String name) {
        GameProfile profile = PROFILES.get(name);
        if (profile == null) {
            profile = new GameProfile(new java.util.UUID(0, name.hashCode()), name);
            PROFILES.put(name, profile);
            SkullBlockEntity.fetchGameProfile(name).thenAcceptAsync(
                    found -> found.ifPresent(filled -> PROFILES.put(name, filled)), Minecraft.getInstance());
        }
        return Minecraft.getInstance().getSkinManager().getInsecureSkin(PROFILES.get(name)).texture();
    }
    //#else
    static Identifier of(String name) {
        return Minecraft.getInstance().playerSkinRenderCache()
                .getOrDefault(ResolvableProfile.createUnresolved(name)).playerSkin().body().texturePath();
    }
    //#endif
}
