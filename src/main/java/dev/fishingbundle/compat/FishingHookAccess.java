package dev.fishingbundle.compat;

import net.minecraft.world.item.ItemStack;

/**
 * Implemented by {@code FishingHookMixin} so the loot hook can read the exact
 * rod stack passed to {@code FishingHook.retrieve(ItemStack)}.
 */
public interface FishingHookAccess {
    ItemStack fishingbundle$getRod();
}
