package gtnhqol.tasknh.data;

import gtnhqol.tasknh.Mc;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/** How many of a tracked item a player carries (event/ItemTrackHandler.java). The server and the HUD both ask. */
public final class ItemCount {

    private ItemCount() {
    }

    /**
     * Counts across the 36 main inventory slots. With a tag, any item in it counts; without one, the same item with
     * the same damage and name (two potions of one item id differ by name), other data ignored.
     */
    public static int count(Inventory inventory, ItemStack tracked, String tag) {
        int found = 0;
        for (int slot = 0; slot < 36; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.isEmpty()) continue;
            boolean matches = tag.isEmpty()
                    ? stack.getItem() == tracked.getItem() && stack.getDamageValue() == tracked.getDamageValue()
                            && Mc.sameName(stack, tracked)
                    : Mc.hasTag(stack, tag);
            if (matches) found += stack.getCount();
        }
        return found;
    }
}
