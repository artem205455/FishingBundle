package dev.fishingbundle.compat;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;

/**
 * Reads the actual Luck of the Sea level from the rod's enchantment component.
 *
 * <p>The rod can be null or unenchanted; both cases correctly yield level 0,
 * the vanilla base category distribution.
 */
public final class LuckOfTheSeaCompat {
    private LuckOfTheSeaCompat() {
    }

    public static int level(ItemStack rod) {
        if (rod == null || rod.isEmpty()) {
            return 0;
        }
        ItemEnchantments enchantments = rod.get(DataComponents.ENCHANTMENTS);
        if (enchantments == null) {
            return 0;
        }
        for (Holder<Enchantment> holder : enchantments.keySet()) {
            if (holder.is(Enchantments.LUCK_OF_THE_SEA)) {
                return Math.max(0, enchantments.getLevel(holder));
            }
        }
        return 0;
    }
}
