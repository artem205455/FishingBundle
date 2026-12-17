package dev.fishingbundle.compat;

import dev.fishingbundle.loot.BundlePlan;
import dev.fishingbundle.loot.FishingCategory;
import dev.fishingbundle.loot.FishingLootHandler;
import dev.fishingbundle.loot.FishingLootResult;
import dev.fishingbundle.loot.FishingRandom;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * Game-side adapter that replaces vanilla's single root fishing roll with the
 * mod's category decision and the additional treasure bundle.
 *
 * <p>Vanilla's {@code gameplay/fishing} root table is never rolled by this
 * adapter, so its Luck of the Sea weight modifiers cannot be applied on top of
 * {@link FishingLootHandler}. The selected category's vanilla sub-table is
 * rolled with the original {@link LootParams}; then a filled standard bundle
 * is appended when the 5% roll succeeds. Any bundle overflow is appended as
 * normal loot as well.
 */
public final class FishingLootHook {
    private FishingLootHook() {
    }

    public static ObjectArrayList<ItemStack> resolve(FishingHook hook, LootParams params) {
        ItemStack rod = hook instanceof FishingHookAccess access
                ? access.fishingbundle$getRod()
                : null;
        int luckLevel = LuckOfTheSeaCompat.level(rod);
        boolean openWater = hook.isOpenWaterFishing();

        RandomSource source = hook.getRandom();
        FishingRandom random = source::nextInt;

        FishingLootResult result = FishingLootHandler.roll(luckLevel, openWater, random);
        ServerLevel level = (ServerLevel) hook.level();
        LootTable categoryTable = level.getServer()
                .reloadableRegistries()
                .getLootTable(categoryTableKey(result.category()));

        ObjectArrayList<ItemStack> items = new ObjectArrayList<>();
        items.addAll(categoryTable.getRandomItems(params));

        BundlePlan bundlePlan = result.bundlePlan();
        boolean bundleAdded = false;
        if (bundlePlan != null) {
            try {
                BundleFillResult fill = MinecraftBundleFactory.create(bundlePlan);
                items.add(fill.bundle());
                for (ItemStack overflow : fill.overflow()) {
                    items.add(overflow.copy());
                }
                bundleAdded = true;
            } catch (RuntimeException e) {
                // The chosen category loot is already rolled, so a bundle failure
                // must only lose the bonus, never the whole catch.
                dev.fishingbundle.FishingBundleMod.LOGGER.warn(
                        "Fishing Bundle Overhaul could not fill the treasure bundle, "
                                + "the category loot is kept: {}",
                        e.toString()
                );
            }
        }
        dev.fishingbundle.FishingBundleMod.LOGGER.info(
                "Fishing Bundle Overhaul: category={} luckLevel={} openWater={} bundle={} loot={}",
                result.category(),
                luckLevel,
                openWater,
                bundleAdded,
                items.stream()
                        .map(stack -> stack.getItem().toString() + "x" + stack.getCount())
                        .toList()
        );
        return items;
    }

    private static ResourceKey<LootTable> categoryTableKey(FishingCategory category) {
        return switch (category) {
            case JUNK -> BuiltInLootTables.FISHING_JUNK;
            case TREASURES -> BuiltInLootTables.FISHING_TREASURE;
            case FISH -> BuiltInLootTables.FISHING_FISH;
        };
    }
}
