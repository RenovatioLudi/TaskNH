package gtnhqol.tasknh;

import com.google.gson.JsonElement;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
//#if <=1.20.1
import net.minecraft.resources.RegistryOps;
//#endif
//#if <=1.21.1
import net.minecraft.resources.ResourceLocation;
//#else
import net.minecraft.resources.Identifier;
import net.minecraft.server.permissions.Permissions;
//#endif

/** The calls that differ between Minecraft versions and are needed on both sides. */
public final class Mc {

    private Mc() {
    }

    /** Ops that can read and write item stacks as JSON. */
    public static DynamicOps<JsonElement> jsonOps(HolderLookup.Provider registries) {
        //#if <=1.20.1
        return RegistryOps.create(JsonOps.INSTANCE, registries);
        //#else
        return registries.createSerializationContext(JsonOps.INSTANCE);
        //#endif
    }

    /** A new stack of the item named "namespace:path", or empty when there is no such item. */
    public static ItemStack itemByName(String name) {
        //#if <=1.21.1
        ResourceLocation id = ResourceLocation.tryParse(name);
        //#else
        Identifier id = Identifier.tryParse(name);
        //#endif
        if (id == null) return ItemStack.EMPTY;
        return BuiltInRegistries.ITEM.getOptional(id).map(ItemStack::new).orElse(ItemStack.EMPTY);
    }

    /** Whether two stacks go by the same name, which tells apart variants that share an item id. */
    public static boolean sameName(ItemStack a, ItemStack b) {
        //#if <=1.21.1
        return a.getDescriptionId().equals(b.getDescriptionId());
        //#else
        return a.getItemName().equals(b.getItemName());
        //#endif
    }

    /** Whether the stack has the item tag named {@code tag} ("namespace:path"). */
    public static boolean hasTag(ItemStack stack, String tag) {
        //#if <=1.21.1
        ResourceLocation id = ResourceLocation.tryParse(tag);
        //#else
        Identifier id = Identifier.tryParse(tag);
        //#endif
        return id != null && stack.is(TagKey.create(Registries.ITEM, id));
    }

    /** A style that runs or suggests a command on click, with an optional hover text. */
    public static Style command(Style style, String command, boolean run, Component hover) {
        //#if <=1.21.1
        style = style.withClickEvent(new ClickEvent(
                run ? ClickEvent.Action.RUN_COMMAND : ClickEvent.Action.SUGGEST_COMMAND, command));
        if (hover != null) style = style.withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, hover));
        //#else
        style = style.withClickEvent(run ? new ClickEvent.RunCommand(command) : new ClickEvent.SuggestCommand(command));
        if (hover != null) style = style.withHoverEvent(new HoverEvent.ShowText(hover));
        //#endif
        return style;
    }

    /** Operator level 2, what reload, export and import ask for. */
    public static boolean isOp(CommandSourceStack source) {
        //#if <=1.21.1
        return source.hasPermission(2);
        //#else
        return source.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
        //#endif
    }

    public static String name(ServerPlayer player) {
        return player.getScoreboardName();
    }

    public static void tell(ServerPlayer player, Component message) {
        //#if <=1.21.1
        player.displayClientMessage(message, false);
        //#else
        player.sendSystemMessage(message);
        //#endif
    }
}
