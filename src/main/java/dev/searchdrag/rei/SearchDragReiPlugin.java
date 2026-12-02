package dev.searchdrag.rei;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import dev.searchdrag.SearchFields;
import me.shedaniel.rei.api.client.gui.drag.DraggableStack;
import me.shedaniel.rei.api.client.gui.drag.DraggableStackVisitor;
import me.shedaniel.rei.api.client.gui.drag.DraggedAcceptorResult;
import me.shedaniel.rei.api.client.gui.drag.DraggingContext;
import me.shedaniel.rei.api.client.plugins.REIClientPlugin;
import me.shedaniel.rei.api.client.registry.screen.ScreenRegistry;
import me.shedaniel.rei.api.common.entry.EntryStack;
import me.shedaniel.rei.forge.REIPluginClient;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.world.phys.shapes.Shapes;

/**
 * Adds AE2 search boxes as REI drop targets. REI tries every registered visitor until one accepts, so AE2's own
 * visitor (filter and pattern slots) keeps working alongside this one.
 */
@REIPluginClient
public final class SearchDragReiPlugin implements REIClientPlugin {
    @Override
    public void registerScreens(ScreenRegistry registry) {
        registry.registerDraggableStackVisitor(new SearchBoxVisitor());
    }

    private static final class SearchBoxVisitor implements DraggableStackVisitor<Screen> {
        @Override
        public <R extends Screen> boolean isHandingScreen(R screen) {
            return SearchFields.isAe2Screen(screen);
        }

        @Override
        public DraggedAcceptorResult acceptDraggedStack(DraggingContext<Screen> context, DraggableStack stack) {
            Screen screen = context.getScreen();
            // The mouse position is read from Minecraft rather than the context, to stay off REI's math library.
            double[] mouse = SearchFields.mouseGuiPos();
            Optional<EditBox> box = SearchFields.at(screen, mouse[0], mouse[1]);
            if (box.isEmpty()) {
                return DraggedAcceptorResult.PASS;
            }
            EntryStack<?> entry = stack.getStack();
            if (entry == null || entry.isEmpty()) {
                return DraggedAcceptorResult.PASS;
            }
            String query = SearchFields.query(entry.asFormattedText().getString());
            if (query == null) {
                return DraggedAcceptorResult.PASS;
            }
            SearchFields.insert(screen, box.get(), query);
            return DraggedAcceptorResult.ACCEPTED;
        }

        @Override
        public Stream<BoundsProvider> getDraggableAcceptingBounds(DraggingContext<Screen> context, DraggableStack stack) {
            List<EditBox> boxes = SearchFields.find(context.getScreen());
            return boxes.stream().map(box -> {
                Rect2i a = SearchFields.area(box);
                // Same shape REI builds from a rectangle: a thin box in the screen plane.
                return BoundsProvider.ofShape(Shapes.box(a.getX(), a.getY(), 0,
                        a.getX() + a.getWidth(), a.getY() + a.getHeight(), 0.1));
            });
        }
    }
}
