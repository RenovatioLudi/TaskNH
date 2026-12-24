package gtnhqol.tasknh.client;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

/**
 * A menu without slots that exists only on the client. It makes the window a container screen, so NEI and JEI show
 * their item panels beside it, as NEI did beside TaskNH's ModularUI2 window.
 */
public final class BoardMenu extends AbstractContainerMenu {

    BoardMenu() {
        super(null, 0);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }
}
