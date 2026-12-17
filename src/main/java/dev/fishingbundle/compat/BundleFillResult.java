package dev.fishingbundle.compat;

import java.util.List;
import net.minecraft.world.item.ItemStack;

/**
 * The real Minecraft bundle plus any stacks that did not fit into its capacity.
 */
public record BundleFillResult(ItemStack bundle, List<ItemStack> overflow) {
    public BundleFillResult {
        if (bundle == null) {
            throw new IllegalArgumentException("bundle is required");
        }
        if (overflow == null) {
            throw new IllegalArgumentException("overflow is required");
        }
        overflow = List.copyOf(overflow);
    }
}
