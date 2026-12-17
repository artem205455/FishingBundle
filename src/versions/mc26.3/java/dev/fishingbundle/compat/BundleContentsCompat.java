package dev.fishingbundle.compat;

import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BundleContents;

/**
 * Minecraft 26.3 BundleContents adapter.
 *
 * <p>26.3 uses the no-argument {@code BundleContents.Mutable()} constructor and
 * the new {@code itemCopies()} copy traversal; 26.2 used the constructor that
 * took existing contents and {@code itemCopyStream()} (see the mc26.2 source set).
 */
public final class BundleContentsCompat {
    private BundleContentsCompat() {
    }

    public static BundleContents.Mutable newMutable() {
        return new BundleContents.Mutable();
    }

    public static List<ItemStack> itemCopies(BundleContents contents) {
        return contents.itemCopies().toList();
    }
}
