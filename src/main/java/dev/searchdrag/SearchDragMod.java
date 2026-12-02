package dev.searchdrag;

import net.minecraftforge.fml.IExtensionPoint;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkConstants;

/**
 * Lets you drag ingredients from JEI, EMI or REI onto an AE2 terminal's search box.
 *
 * <p>All the work happens in the item-list plugins ({@code jei}, {@code emi}, {@code rei} packages), which each
 * viewer discovers by annotation and only loads when it is installed. This class only marks the mod as
 * client-side, so servers and clients don't need to have it in common.
 */
@Mod(SearchDragMod.MODID)
public final class SearchDragMod {
    public static final String MODID = "ae2searchdrag";

    public SearchDragMod() {
        ModLoadingContext.get().registerExtensionPoint(IExtensionPoint.DisplayTest.class,
                () -> new IExtensionPoint.DisplayTest(() -> NetworkConstants.IGNORESERVERONLY, (remote, isServer) -> true));
    }
}
