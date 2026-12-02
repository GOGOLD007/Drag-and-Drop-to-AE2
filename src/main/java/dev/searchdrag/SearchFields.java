package dev.searchdrag;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import javax.annotation.Nullable;

import com.mojang.logging.LogUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.Rect2i;
import org.slf4j.Logger;

/**
 * Finds the search box on AE2 screens and fills it in. Shared by the JEI, EMI and REI integrations.
 *
 * <p>AE2 keeps its search boxes in private fields named {@code searchField} (ME terminals, crafting and pattern
 * encoding terminals, the pattern access terminal) and so do most addons built on AE2's screens, such as
 * wireless terminals. Any {@link EditBox} field whose name contains "search", on a subclass of AE2's
 * {@code AEBaseScreen}, counts. AE2 hides its own box when it is set to use the item list's search instead;
 * hidden boxes are skipped.
 *
 * <p>Setting the text goes through {@link EditBox#setValue}, which runs the box's responder, so the terminal
 * filters exactly as if the text had been typed.
 */
public final class SearchFields {
    private static final Logger LOG = LogUtils.getLogger();

    public static final String AE_BASE_SCREEN = "appeng.client.gui.AEBaseScreen";

    /** Drawn over the search box while something is dragged, like the viewers' own drop-target highlight. */
    public static final int HIGHLIGHT_COLOR = 0x8822BB33;

    /** Extra pixels around the box that still count as a hit; AE2 draws its border outside the widget. */
    private static final int MARGIN = 2;

    private static final ClassValue<Boolean> IS_AE2_SCREEN = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            for (Class<?> c = type; c != null; c = c.getSuperclass()) {
                if (c.getName().equals(AE_BASE_SCREEN)) {
                    return true;
                }
            }
            return false;
        }
    };

    private static final ClassValue<List<Field>> SEARCH_FIELDS = new ClassValue<>() {
        @Override
        protected List<Field> computeValue(Class<?> type) {
            List<Field> found = new ArrayList<>();
            for (Class<?> c = type; c != null && c != Screen.class; c = c.getSuperclass()) {
                for (Field f : c.getDeclaredFields()) {
                    if (Modifier.isStatic(f.getModifiers()) || !EditBox.class.isAssignableFrom(f.getType())
                            || !f.getName().toLowerCase(Locale.ROOT).contains("search")) {
                        continue;
                    }
                    try {
                        f.setAccessible(true);
                        found.add(f);
                    } catch (RuntimeException e) {
                        LOG.debug("Can't access {}.{}", c.getName(), f.getName(), e);
                    }
                }
            }
            return List.copyOf(found);
        }
    };

    private SearchFields() {
    }

    /** AE2's base screen class, or null if AE2 isn't loaded. */
    @Nullable
    public static Class<? extends Screen> aeBaseScreenClass() {
        try {
            return Class.forName(AE_BASE_SCREEN, false, SearchFields.class.getClassLoader()).asSubclass(Screen.class);
        } catch (ClassNotFoundException | ClassCastException | LinkageError e) {
            LOG.warn("AE2 screen class {} not found; dragging into AE2 search boxes is disabled", AE_BASE_SCREEN);
            return null;
        }
    }

    public static boolean isAe2Screen(@Nullable Screen screen) {
        return screen != null && IS_AE2_SCREEN.get(screen.getClass());
    }

    /** The visible search boxes on {@code screen}; empty unless it's an AE2 screen. */
    public static List<EditBox> find(@Nullable Screen screen) {
        if (!isAe2Screen(screen)) {
            return List.of();
        }
        List<EditBox> boxes = new ArrayList<>(1);
        for (Field f : SEARCH_FIELDS.get(screen.getClass())) {
            try {
                if (f.get(screen) instanceof EditBox box && box.isVisible() && !boxes.contains(box)) {
                    boxes.add(box);
                }
            } catch (IllegalAccessException e) {
                LOG.debug("Can't read {}", f, e);
            }
        }
        return boxes;
    }

    /** The search box under the given screen coordinates, if any. */
    public static Optional<EditBox> at(@Nullable Screen screen, double x, double y) {
        for (EditBox box : find(screen)) {
            Rect2i area = area(box);
            if (x >= area.getX() && y >= area.getY()
                    && x < area.getX() + area.getWidth() && y < area.getY() + area.getHeight()) {
                return Optional.of(box);
            }
        }
        return Optional.empty();
    }

    /** The drop area of a search box, in screen coordinates. */
    public static Rect2i area(EditBox box) {
        return new Rect2i(box.getX() - MARGIN, box.getY() - MARGIN,
                box.getWidth() + 2 * MARGIN, box.getHeight() + 2 * MARGIN);
    }

    public static void highlight(GuiGraphics graphics, EditBox box) {
        Rect2i a = area(box);
        graphics.fill(a.getX(), a.getY(), a.getX() + a.getWidth(), a.getY() + a.getHeight(), HIGHLIGHT_COLOR);
    }

    /**
     * The search text for a dropped ingredient: its plain display name.
     *
     * @return null if there's nothing to search for
     */
    @Nullable
    public static String query(@Nullable String displayName) {
        if (displayName == null) {
            return null;
        }
        String name = ChatFormatting.stripFormatting(displayName);
        if (name == null) {
            return null;
        }
        // AE2 reads "|" as "or" and a leading @ # $ * as a search prefix; neither belongs in a plain name.
        name = name.replace('|', ' ').strip();
        while (!name.isEmpty() && "@#$*".indexOf(name.charAt(0)) >= 0) {
            name = name.substring(1).strip();
        }
        return name.isEmpty() ? null : name;
    }

    /** Puts {@code text} in the search box and focuses it, so the terminal filters as if it had been typed. */
    public static void insert(Screen screen, EditBox box, String text) {
        box.setValue(text);
        box.moveCursorToEnd();
        box.setHighlightPos(box.getCursorPosition());
        screen.setFocused(box);
    }

    /** The mouse position in GUI coordinates, for viewers that don't pass it along. */
    public static double[] mouseGuiPos() {
        Minecraft mc = Minecraft.getInstance();
        var window = mc.getWindow();
        double x = mc.mouseHandler.xpos() * window.getGuiScaledWidth() / window.getScreenWidth();
        double y = mc.mouseHandler.ypos() * window.getGuiScaledHeight() / window.getScreenHeight();
        return new double[] {x, y};
    }
}
