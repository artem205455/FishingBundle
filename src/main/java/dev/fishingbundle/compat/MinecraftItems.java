package dev.fishingbundle.compat;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/**
 * The closed mapping from the configured resource ids to Minecraft items.
 *
 * <p>Unknown ids are rejected instead of being resolved through a generic
 * registry lookup, so a typo or an external id can never put a foreign item
 * into a treasure bundle.
 */
public final class MinecraftItems {
    private MinecraftItems() {
    }

    public static Item itemFor(String id) {
        return switch (id) {
            case "minecraft:diamond" -> Items.DIAMOND;
            case "minecraft:iron_ingot" -> Items.IRON_INGOT;
            case "minecraft:copper_ingot" -> Items.COPPER_INGOT;
            case "minecraft:iron_nugget" -> Items.IRON_NUGGET;
            case "minecraft:kelp" -> Items.KELP;
            case "minecraft:sugar" -> Items.SUGAR;
            case "minecraft:gold_ingot" -> Items.GOLD_INGOT;
            default -> throw new IllegalArgumentException("Unsupported treasure bundle resource: " + id);
        };
    }
}
