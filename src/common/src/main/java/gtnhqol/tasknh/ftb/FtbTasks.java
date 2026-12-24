package gtnhqol.tasknh.ftb;

//#if 26.1.2
import dev.ftb.mods.ftblibrary.client.gui.input.MouseButton;
import dev.ftb.mods.ftblibrary.client.gui.widget.BaseScreen;
import dev.ftb.mods.ftblibrary.client.gui.widget.ContextMenuItem;
//#else
import dev.ftb.mods.ftblibrary.ui.BaseScreen;
import dev.ftb.mods.ftblibrary.ui.ContextMenuItem;
import dev.ftb.mods.ftblibrary.ui.input.MouseButton;
//#endif
import dev.ftb.mods.ftblibrary.icon.Icon;
import dev.ftb.mods.ftblibrary.icon.ItemIcon;
import dev.ftb.mods.ftbquests.client.ClientQuestFile;
import dev.ftb.mods.ftbquests.integration.item_filtering.ItemMatchingSystem;
import dev.ftb.mods.ftbquests.quest.Quest;
import dev.ftb.mods.ftbquests.quest.QuestObjectBase;
import dev.ftb.mods.ftbquests.quest.task.ItemTask;
import gtnhqol.tasknh.client.ClientTasks;
import gtnhqol.tasknh.client.TaskClient;
import gtnhqol.tasknh.data.Task;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** What GTNH's TaskNH does with BetterQuesting and ServerUtilities, on FTB Quests and FTB Library. */
public final class FtbTasks {

    private FtbTasks() {
    }

    /** A right click on a quest button; true when our menu took it. Editors get the entry in FTB's own menu. */
    public static boolean openMenu(BaseScreen screen, Quest quest, MouseButton button) {
        if (!button.isRight() || canEdit() || !TaskClient.ready()) return false;
        screen.openContextMenu(new ArrayList<>(List.of(entry(quest))));
        return true;
    }

    public static List<ContextMenuItem> withEntry(List<ContextMenuItem> items, QuestObjectBase object) {
        if (!(object instanceof Quest quest) || !TaskClient.ready()) return items;
        List<ContextMenuItem> all = new ArrayList<>(items);
        all.add(entry(quest));
        return all;
    }

    private static boolean canEdit() {
        //#if 1.20.1
        return ClientQuestFile.INSTANCE.canEdit();
        //#else
        return ClientQuestFile.getInstance().canEdit();
        //#endif
    }

    private static ContextMenuItem entry(Quest quest) {
        return new ContextMenuItem(Component.translatable("tasknh.ftb.add"), Icon.empty(), b -> create(quest));
    }

    /**
     * An open task named after the quest, with a checklist line per item the quest asks for, as GTNH's
     * integration/BetterQuestingIntegration.java makes it from a retrieval quest.
     */
    static void create(Quest quest) {
        if (!TaskClient.ready()) return;
        Task task = new Task(UUID.randomUUID(), cut(quest.getTitle().getString()), "", Task.Status.OPEN);
        for (Object each : quest.getTasksAsList()) {
            if (!(each instanceof ItemTask wanted) || task.checklist.size() >= Task.MAX_CHECKLIST) continue;
            ItemStack stack = wanted.getItemStack();
            String tag = "";
            // a tag filter stands where GTNH's quests name an ore dictionary entry
            if (ItemMatchingSystem.INSTANCE.isItemFilter(stack)) {
                List<ItemStack> matching = wanted.getValidDisplayItems();
                if (matching.isEmpty()) continue;
                stack = matching.get(0);
                tag = tagOf(matching);
            }
            if (stack.isEmpty()) continue;
            long count = wanted.getMaxProgress();
            Task.Check check = new Task.Check(UUID.randomUUID(), cut(count + "x " + stack.getHoverName().getString()),
                    false);
            check.trackItem = stack.copyWithCount(1);
            check.trackItemCount = Task.clampTrackItemCount((int) Math.min(count, Integer.MAX_VALUE));
            check.trackOre = tag;
            task.checklist.add(check);
        }
        if (quest.getIcon() instanceof ItemIcon icon) {
            //#if 26.1.2
            task.iconItem = icon.getStack().create().copyWithCount(1);
            //#else
            task.iconItem = icon.getStack().copyWithCount(1);
            //#endif
        } else if (!task.checklist.isEmpty()) {
            // a quest with no icon of its own shows its items' icons
            task.iconItem = task.checklist.get(0).trackItem.copy();
        }
        ClientTasks.create(task);

        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return;
        Component message = Component.translatable("tasknh.ftb.created", task.title).withStyle(ChatFormatting.GREEN);
        //#if 26.1.2
        player.sendSystemMessage(message);
        //#else
        player.displayClientMessage(message, false);
        //#endif
    }

    private static String cut(String text) {
        return text.length() > Task.MAX_TITLE ? text.substring(0, Task.MAX_TITLE) : text;
    }

    /** The item tag holding exactly the items the filter accepts, or empty when there is none. */
    @SuppressWarnings("deprecation")
    private static String tagOf(List<ItemStack> matching) {
        Set<Item> items = matching.stream().map(ItemStack::getItem).collect(Collectors.toSet());
        return matching.get(0).getItem().builtInRegistryHolder().tags().filter(tag -> {
            Set<Item> members = new HashSet<>();
            for (Holder<Item> member : BuiltInRegistries.ITEM.getTagOrEmpty(tag)) members.add(member.value());
            return members.equals(items);
        }).map(tag -> tag.location().toString()).min(Comparator.naturalOrder()).orElse("");
    }
}
