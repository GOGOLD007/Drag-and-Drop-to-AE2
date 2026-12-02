package dev.searchdrag.jei;

import java.util.ArrayList;
import java.util.List;

import dev.searchdrag.SearchDragMod;
import dev.searchdrag.SearchFields;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.gui.handlers.IGhostIngredientHandler;
import mezz.jei.api.ingredients.IIngredientHelper;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.runtime.IIngredientManager;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.resources.ResourceLocation;

/**
 * Adds AE2 search boxes as JEI ghost-ingredient targets. JEI keeps a list of handlers per screen class, so this
 * sits next to AE2's own handler (which covers its filter and pattern slots) without replacing it.
 */
@JeiPlugin
public final class SearchDragJeiPlugin implements IModPlugin {
    private static final ResourceLocation UID = new ResourceLocation(SearchDragMod.MODID, "jei");

    @Override
    public ResourceLocation getPluginUid() {
        return UID;
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        Class<? extends Screen> aeScreen = SearchFields.aeBaseScreenClass();
        if (aeScreen != null) {
            register(registration, aeScreen, registration.getJeiHelpers().getIngredientManager());
        }
    }

    private static <T extends Screen> void register(IGuiHandlerRegistration registration, Class<T> screenClass,
                                                    IIngredientManager ingredients) {
        registration.addGhostIngredientHandler(screenClass, new SearchBoxHandler<>(ingredients));
    }

    private record SearchBoxHandler<T extends Screen>(IIngredientManager ingredients) implements IGhostIngredientHandler<T> {
        @Override
        public <I> List<Target<I>> getTargetsTyped(T screen, ITypedIngredient<I> ingredient, boolean doStart) {
            List<EditBox> boxes = SearchFields.find(screen);
            if (boxes.isEmpty()) {
                return List.of();
            }
            IIngredientHelper<I> helper = ingredients.getIngredientHelper(ingredient.getType());
            List<Target<I>> targets = new ArrayList<>(boxes.size());
            for (EditBox box : boxes) {
                targets.add(new Target<>() {
                    @Override
                    public Rect2i getArea() {
                        return SearchFields.area(box);
                    }

                    @Override
                    public void accept(I dropped) {
                        String query = SearchFields.query(helper.getDisplayName(dropped));
                        if (query != null) {
                            SearchFields.insert(screen, box, query);
                        }
                    }
                });
            }
            return targets;
        }

        @Override
        public void onComplete() {
        }

    }
}
