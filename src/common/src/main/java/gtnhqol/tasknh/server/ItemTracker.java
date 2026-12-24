package gtnhqol.tasknh.server;

import gtnhqol.tasknh.Mc;
import gtnhqol.tasknh.data.ItemCount;
import gtnhqol.tasknh.data.Task;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerListener;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Completes tasks and checks checklist lines whose tracked item turns up in a team member's inventory. The inventory
 * reports its changes, which are checked once on the next tick. Nothing is ever undone.
 */
final class ItemTracker {

    private final TaskServer server;
    /** The inventory each player's listener is on; a respawned player has a new one. */
    private final Map<UUID, InventoryMenu> attached = new HashMap<>();
    private final Set<UUID> pending = new LinkedHashSet<>();
    /** Changing dimension keeps the inventory, and is a reason to look again (event/ItemTrackHandler.java:48). */
    private final Map<UUID, Level> levels = new HashMap<>();
    /**
     * The screen each player had open last tick. Closing one copies what the game last sent into the inventory menu
     * (ServerPlayer.doCloseContainer), so what was taken from a chest or a result slot never reaches the listener.
     * GTNH's listener does hear of it then.
     */
    private final Map<UUID, AbstractContainerMenu> open = new HashMap<>();

    ItemTracker(TaskServer server) {
        this.server = server;
    }

    void forget(UUID player) {
        attached.remove(player);
        levels.remove(player);
        open.remove(player);
        pending.remove(player);
    }

    void tick() {
        for (ServerPlayer player : server.minecraft.getPlayerList().getPlayers()) {
            UUID id = player.getUUID();
            InventoryMenu menu = player.inventoryMenu;
            if (attached.get(id) != menu) {
                attached.put(id, menu);
                menu.addSlotListener(listener(id, menu));
                // also check once on join: the item may be there already
                pending.add(id);
            }
            if (levels.put(id, player.level()) != player.level()) pending.add(id);
            if (open.put(id, player.containerMenu) != player.containerMenu) pending.add(id);
        }
        if (pending.isEmpty()) return;
        List<UUID> check = new ArrayList<>(pending);
        pending.clear();
        if (!ServerConfig.itemTrackingEnabled) return;
        for (UUID id : check) {
            ServerPlayer player = server.minecraft.getPlayerList().getPlayer(id);
            if (player != null) check(player);
        }
    }

    private ContainerListener listener(UUID player, InventoryMenu menu) {
        return new ContainerListener() {
            @Override
            public void slotChanged(AbstractContainerMenu changed, int slot, ItemStack stack) {
                // the main inventory and hotbar only, not crafting or armour
                if (slot >= 9 && slot <= 44 && attached.get(player) == menu) pending.add(player);
            }

            @Override
            public void dataChanged(AbstractContainerMenu changed, int index, int value) {
            }
        };
    }

    private void check(ServerPlayer player) {
        UUID team = server.teams.teamOf(player.getUUID());
        boolean anyChanged = false;
        for (Task task : new ArrayList<>(server.store.tasks(team))) {
            if (task.status == Task.Status.DONE) continue;

            boolean anyChecked = false;
            for (Task.Check item : task.checklist) {
                if (item.checked || item.trackItem.isEmpty()) continue;
                if (ItemCount.count(player.getInventory(), item.trackItem, item.trackOre) < item.trackItemCount) {
                    continue;
                }
                item.checked = true;
                anyChecked = true;
                if (ServerConfig.announce) Mc.tell(player, Text.tr("tasknh.chat.auto_check", item.title, task.title));
            }

            boolean completed = !task.trackItem.isEmpty()
                    && ItemCount.count(player.getInventory(), task.trackItem, "") >= Math.max(1, task.trackItemCount)
                    || anyChecked && task.shouldCompleteOnChecklist();
            if (!completed && !anyChecked) continue;

            if (completed) {
                task.status = Task.Status.DONE;
                server.store.moveToEnd(team, task);
            }
            server.store.update(team, task);
            anyChanged = true;

            if (completed && ServerConfig.announce) {
                for (ServerPlayer member : server.online(team)) {
                    Mc.tell(member, Text.tr("tasknh.chat.auto_complete", task.title, Mc.name(player)));
                }
            }
        }
        if (anyChanged) server.sync(team);
    }
}
