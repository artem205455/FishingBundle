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
        FishingLootSettings.Snapshot settings = FishingLootSettings.snapshot();
        int categoryRoll = random.nextInt(FishingLootConfig.PROBABILITY_SCALE);
        FishingCategory category = FishingProbabilityManager.selectCategory(
                settings, luckLevel, openWater, categoryRoll
        );

        BundlePlan bundlePlan = null;
        if (category == FishingCategory.TREASURES) {
            int bundleRoll = random.nextInt(FishingLootConfig.PROBABILITY_SCALE);
            if (isBundleRollSuccessful(settings.bundleChanceBasisPoints(), bundleRoll)) {
                bundlePlan = TreasureBundleGenerator.generate(random);
            }
        }
        return new FishingLootResult(category, bundlePlan);
    }

    /** True when the roll falls below the current bundle chance (default 5%). */
    public static boolean isBundleRollSuccessful(int roll) {
        return isBundleRollSuccessful(
                FishingLootSettings.snapshot().bundleChanceBasisPoints(),
                roll
        );
    }

    static boolean isBundleRollSuccessful(int bundleChanceBasisPoints, int roll) {
        if (roll < 0 || roll >= FishingLootConfig.PROBABILITY_SCALE) {
            throw new IllegalArgumentException(
                    "roll must be in [0, " + FishingLootConfig.PROBABILITY_SCALE + "), got " + roll
            );
        }
        if (bundleChanceBasisPoints < 0 || bundleChanceBasisPoints > FishingLootConfig.PROBABILITY_SCALE) {
            throw new IllegalArgumentException(
                    "Bundle chance must be in [0, " + FishingLootConfig.PROBABILITY_SCALE
                            + "], got " + bundleChanceBasisPoints
            );
        }
        return roll < bundleChanceBasisPoints;
    }

    public static double bundleChancePercent() {
        return FishingLootSettings.bundleChancePercent();
    }
}
