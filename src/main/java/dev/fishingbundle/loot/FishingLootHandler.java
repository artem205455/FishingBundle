package dev.fishingbundle.loot;

/**
 * The single loot decision path for fishing.
 *
 * <p>It chooses one of the three categories with the Luck of the Sea table, then
 * rolls the additional 5% bundle chance only when TREASURES was selected. The
 * category roll and the bundle roll are independent; the bundle is an extra
 * reward and never replaces the chosen category's normal loot.
 */
public final class FishingLootHandler {
    private FishingLootHandler() {
    }

    public static FishingLootResult roll(int luckLevel, boolean openWater, FishingRandom random) {
        int categoryRoll = random.nextInt(FishingLootConfig.PROBABILITY_SCALE);
        FishingCategory category = FishingProbabilityManager.selectCategory(luckLevel, openWater, categoryRoll);

        BundlePlan bundlePlan = null;
        if (category == FishingCategory.TREASURES) {
            int bundleRoll = random.nextInt(FishingLootConfig.PROBABILITY_SCALE);
            if (isBundleRollSuccessful(bundleRoll)) {
                bundlePlan = TreasureBundleGenerator.generate(random);
            }
        }
        return new FishingLootResult(category, bundlePlan);
    }

    /** True for the lowest 5% of a {@code [0, 10_000)} roll. */
    public static boolean isBundleRollSuccessful(int roll) {
        if (roll < 0 || roll >= FishingLootConfig.PROBABILITY_SCALE) {
            throw new IllegalArgumentException(
                    "roll must be in [0, " + FishingLootConfig.PROBABILITY_SCALE + "), got " + roll
            );
        }
        return roll < FishingLootConfig.BUNDLE_CHANCE_BASIS_POINTS;
    }

    public static double bundleChancePercent() {
        return FishingLootConfig.BUNDLE_CHANCE_PERCENT;
    }
}
