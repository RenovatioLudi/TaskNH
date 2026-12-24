package gtnhqol.tasknh.client.ui;

import java.util.function.BiConsumer;
import java.util.function.IntSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.world.item.ItemStack;

/** The 20x20 item slot of gui/widget/IconSlotWidget.java: a ghost of an item that was dropped on it. */
public final class Slot extends Widget {

    private final Supplier<ItemStack> item;
    private final IntSupplier count;
    private final BiConsumer<ItemStack, Integer> set;
    private final Runnable changed;
    public Runnable middle;
    /** Shows the item's recipes; false when it has none. */
    public static Predicate<ItemStack> recipes = stack -> false;
    /** The same for what the item is used in. */
    public static Predicate<ItemStack> uses = stack -> false;

    public Slot(int x, int y, Supplier<ItemStack> item, IntSupplier count, BiConsumer<ItemStack, Integer> set,
            Runnable changed) {
        super(x, y, 20, 20);
        this.item = item;
        this.count = count;
        this.set = set;
        this.changed = changed;
    }

    public ItemStack stack() {
        return item.get();
    }

    /** An item dragged in from the recipe viewer: one of it goes into the slot, its amount becomes the count. */
    public void drop(ItemStack dropped) {
        ItemStack stack = dropped.copy();
        stack.setCount(1);
        set.accept(stack, Math.max(1, dropped.getCount()));
        changed.run();
    }

    @Override
    protected void drawSelf(Draw d, Host host) {
        Style.slot(d, x, y, w, h);
        ItemStack stack = item.get();
        if (stack.isEmpty()) {
            d.text("+", x + (w - d.font.width("+")) / 2, y + (h - 9) / 2, Colors.GRAY, false);
            return;
        }
        d.push();
        d.translate(x + 1, y + 1);
        d.scale((w - 2) / 16f);
        d.item(stack, 0, 0);
        d.pop();
        int amount = count.getAsInt();
        if (amount <= 1) return;
        String label = String.valueOf(amount);
        float scale = label.length() > 2 ? Math.min(1f, w / (float) d.font.width(label)) : 1f;
        d.push();
        d.raise();
        d.translate(x + Math.round(w - d.font.width(label) * scale), y + Math.round(h - 8 * scale));
        d.scale(scale);
        d.text(label, 0, 0, Colors.WHITE, true);
        d.pop();
    }

    @Override
    protected boolean press(Host host, int button, double mx, double my) {
        if (button == 1) {
            host.focus(null);
            set.accept(ItemStack.EMPTY, 1);
            changed.run();
            return true;
        }
        if (button == 2 && middle != null) {
            host.focus(null);
            middle.run();
            return true;
        }
        if (button == 0 && !item.get().isEmpty()) {
            host.focus(null);
            recipes.test(item.get());
        }
        return true;
    }
}
