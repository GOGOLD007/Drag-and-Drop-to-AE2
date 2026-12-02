package dev.searchdrag.emi;

import java.util.List;
import java.util.Optional;

import javax.annotation.Nullable;

import dev.emi.emi.api.EmiDragDropHandler;
import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.searchdrag.SearchFields;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;

/**
 * Adds AE2 search boxes as EMI drop targets. Registered as a generic handler, like AE2's own EMI handler, so it
 * covers every AE2 screen including addons'. EMI asks each handler in turn, so AE2's slot targets still work.
 */
@EmiEntrypoint
public final class SearchDragEmiPlugin implements EmiPlugin {
    @Override
    public void register(EmiRegistry registry) {
        registry.addGenericDragDropHandler(new SearchBoxHandler());
    }

    private static final class SearchBoxHandler implements EmiDragDropHandler<Screen> {
        @Override
        public boolean dropStack(Screen screen, EmiIngredient ingredient, int x, int y) {
            Optional<EditBox> box = SearchFields.at(screen, x, y);
            if (box.isEmpty()) {
                return false;
            }
            String query = query(ingredient);
            if (query == null) {
                return false;
            }
            SearchFields.insert(screen, box.get(), query);
            return true;
        }

        @Override
        public void render(Screen screen, EmiIngredient dragged, GuiGraphics graphics, int mouseX, int mouseY, float delta) {
            for (EditBox box : SearchFields.find(screen)) {
                SearchFields.highlight(graphics, box);
            }
        }

        @Nullable
        private static String query(EmiIngredient ingredient) {
            // A tag (EMI shows these in recipes) searches for the name of its first item.
            List<EmiStack> stacks = ingredient.getEmiStacks();
            if (stacks.isEmpty()) {
                return null;
            }
            EmiStack stack = stacks.get(0);
            if (stack.isEmpty()) {
                return null;
            }
            return SearchFields.query(stack.getName().getString());
        }
    }
}
