package dev.fishingbundle.compat;

import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BundleContents;

/**
 * Minecraft 26.2 BundleContents adapter.
 *
 * <p>26.2 still uses {@code new BundleContents.Mutable(BundleContents)} and
 * {@code itemCopyStream()}; 26.3 replaced both (see the mc26.3 source set).
 */
public final class BundleContentsCompat {
    private BundleContentsCompat() {
    }

    public static BundleContents.Mutable newMutable() {
        return new BundleContents.Mutable(new BundleContents(List.of()));
    }

    public static List<ItemStack> itemCopies(BundleContents contents) {
        return contents.itemCopyStream().toList();
    }
}
