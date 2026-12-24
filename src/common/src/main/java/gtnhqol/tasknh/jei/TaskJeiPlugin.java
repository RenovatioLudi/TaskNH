package gtnhqol.tasknh.jei;

import gtnhqol.tasknh.TaskNH;
import gtnhqol.tasknh.client.TaskScreen;
import gtnhqol.tasknh.client.ui.Slot;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.IClickableIngredientFactory;
import mezz.jei.api.gui.handlers.IGhostIngredientHandler;
import mezz.jei.api.gui.handlers.IGuiContainerHandler;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.runtime.IClickableIngredient;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.renderer.Rect2i;
//#if >=26.1.2
import net.minecraft.resources.Identifier;
//#else
import net.minecraft.resources.ResourceLocation;
//#endif
import net.minecraft.world.item.ItemStack;

/**
 * The window's item slots for JEI, and for NEI Rewrite which serves the same API: items dragged from the panel drop
 * into them, the recipe and usage keys work over them, and a click shows the item's recipes. JEI finds this class
 * itself; nothing else in the mod names it, so it runs without either.
 */
@JeiPlugin
public final class TaskJeiPlugin implements IModPlugin {

    //#if <=1.20.1
    @Override
    public ResourceLocation getPluginUid() {
        return new ResourceLocation(TaskNH.MODID, "window");
    }
    //#elif <=1.21.1
    @Override
    public ResourceLocation getPluginUid() {
        return ResourceLocation.fromNamespaceAndPath(TaskNH.MODID, "window");
    }
    //#else
    @Override
    public Identifier getPluginUid() {
        return Identifier.fromNamespaceAndPath(TaskNH.MODID, "window");
    }
    //#endif

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        registration.addGhostIngredientHandler(TaskScreen.class, new IGhostIngredientHandler<TaskScreen>() {
            @Override
            public <I> List<Target<I>> getTargetsTyped(TaskScreen screen, ITypedIngredient<I> ingredient,
                    boolean doStart) {
                List<Target<I>> targets = new ArrayList<>();
                if (ingredient.getItemStack().isEmpty()) return targets;
                for (Slot slot : screen.slots()) {
                    targets.add(new Target<I>() {
                        @Override
                        public Rect2i getArea() {
                            return new Rect2i(slot.x, slot.y, slot.w, slot.h);
                        }

                        @Override
                        public void accept(I dropped) {
                            if (dropped instanceof ItemStack stack && !stack.isEmpty()) slot.drop(stack);
                        }
                    });
                }
                return targets;
            }

            @Override
            public void onComplete() {
            }
        });
        registration.addGuiContainerHandler(TaskScreen.class, new IGuiContainerHandler<TaskScreen>() {
            @Override
            public Optional<? extends IClickableIngredient<?>> getClickableIngredientUnderMouse(
                    IClickableIngredientFactory factory, TaskScreen screen, double mouseX, double mouseY) {
                Slot slot = screen.itemSlotAt(mouseX, mouseY);
                if (slot == null) return Optional.empty();
                return factory.createBuilder(slot.stack()).buildWithArea(slot.x, slot.y, slot.w, slot.h);
            }
        });
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime runtime) {
        Slot.recipes = stack -> show(runtime, RecipeIngredientRole.OUTPUT, stack);
        Slot.uses = stack -> show(runtime, RecipeIngredientRole.INPUT, stack);
    }

    private static boolean show(IJeiRuntime runtime, RecipeIngredientRole role, ItemStack stack) {
        runtime.getRecipesGui().show(List.of(runtime.getJeiHelpers().getFocusFactory()
                .createFocus(role, VanillaTypes.ITEM_STACK, stack)));
        return true;
    }

    @Override
    public void onRuntimeUnavailable() {
        Slot.recipes = stack -> false;
        Slot.uses = stack -> false;
    }
}
