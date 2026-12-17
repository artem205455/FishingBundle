package dev.fishingbundle.compat;

import dev.fishingbundle.loot.BundlePlan;
import dev.fishingbundle.loot.ResourceStack;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.BundleContents;

/**
 * Fills a standard {@link Items#BUNDLE} with a planned set of resources.
 *
 * <p>{@link BundleContents.Mutable#tryInsert(ItemStack)} respects the vanilla
 * bundle weight capacity. Whatever cannot be inserted remains in the offered
 * stack and is returned in {@link BundleFillResult#overflow()} so the loot
 * handler can drop it instead of losing items.
 */
public final class MinecraftBundleFactory {
    private MinecraftBundleFactory() {
    }

    public static BundleFillResult create(BundlePlan plan) {
        if (plan == null) {
            throw new IllegalArgumentException("Bundle plan is required");
        }

        ItemStack bundle = new ItemStack(Items.BUNDLE);
        BundleContents.Mutable contents = BundleContentsCompat.newMutable();
        List<ItemStack> overflow = new ArrayList<>();
        int insertedTotal = 0;

        for (ResourceStack stack : plan.stacks()) {
            ItemStack offered = new ItemStack(
                    MinecraftItems.itemFor(stack.resource().id()),
                    stack.count()
            );
            insertedTotal += contents.tryInsert(offered);
            if (!offered.isEmpty()) {
                overflow.add(offered);
            }
        }

        if (insertedTotal <= 0) {
            throw new IllegalStateException("Refusing to build an empty treasure bundle");
        }
        BundleContents immutableContents = contents.toImmutable();
        bundle.set(DataComponents.BUNDLE_CONTENTS, immutableContents);
        return new BundleFillResult(bundle, overflow);
    }
}
