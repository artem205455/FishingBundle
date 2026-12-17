package dev.fishingbundle.loot;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import org.junit.jupiter.api.Test;

class FishingLootHandlerTest {
    @Test
    void bundleRollThresholdIsExactlyFivePercent() {
        assertTrue(FishingLootHandler.isBundleRollSuccessful(0));
        assertTrue(FishingLootHandler.isBundleRollSuccessful(499));
        assertFalse(FishingLootHandler.isBundleRollSuccessful(500));
        assertFalse(FishingLootHandler.isBundleRollSuccessful(9999));

        assertThrows(IllegalArgumentException.class, () -> FishingLootHandler.isBundleRollSuccessful(-1));
        assertThrows(
                IllegalArgumentException.class,
                () -> FishingLootHandler.isBundleRollSuccessful(FishingLootConfig.PROBABILITY_SCALE)
        );
    }

    @Test
    void bundleRollIsStatisticallyFivePercentWithFixedSeed() {
        int trials = 600_000;
        Random random = new Random(0x5A11_B0A7L);
        int successes = 0;
        for (int i = 0; i < trials; i++) {
            if (FishingLootHandler.isBundleRollSuccessful(
                    random.nextInt(FishingLootConfig.PROBABILITY_SCALE)
            )) {
                successes++;
            }
        }
        double observedPercent = successes * 100.0 / trials;
        assertEquals(5.0, observedPercent, 0.5);
    }

    @Test
    void bundlesOnlyAppearOnTreasureAndAtTheExpectedCombinedRate() {
        int trials = 500_000;
        double tolerancePercentagePoints = 0.2;

        for (int level = 0; level <= FishingLootConfig.MAX_LUCK_LEVEL; level++) {
            Random random = new Random(0xB0A7_0000L + level);
            int[] categoryCounts = new int[FishingCategory.values().length];
            int bundles = 0;

            for (int i = 0; i < trials; i++) {
                FishingLootResult result = FishingLootHandler.roll(
                        level,
                        true,
                        random::nextInt
                );
                categoryCounts[result.category().ordinal()]++;
                if (result.hasTreasureBundle()) {
                    assertEquals(FishingCategory.TREASURES, result.category());
                    BundlePlan plan = result.bundlePlan();
                    assertNotNull(plan);
                    assertTrue(plan.totalCount() >= 5 && plan.totalCount() <= 11);
                    assertFalse(plan.stacks().isEmpty());
                    bundles++;
                } else {
                    assertNull(result.bundlePlan());
                }
            }

            int[] weights = FishingProbabilityManager.weightsForLevel(level);
            for (FishingCategory category : FishingCategory.values()) {
                double expectedCategoryPercent = weights[category.ordinal()] / 100.0;
                double observedCategoryPercent = categoryCounts[category.ordinal()] * 100.0 / trials;
                assertEquals(
                        expectedCategoryPercent,
                        observedCategoryPercent,
                        tolerancePercentagePoints,
                        "category share at level " + level + " for " + category
                );
            }

            double expectedCombinedPercent = weights[FishingCategory.TREASURES.ordinal()] / 100.0
                    * FishingLootConfig.BUNDLE_CHANCE_PERCENT / 100.0;
            double observedCombinedPercent = bundles * 100.0 / trials;
            assertEquals(
                    expectedCombinedPercent,
                    observedCombinedPercent,
                    tolerancePercentagePoints,
                    "combined TREASURES * 5% bundle rate at level " + level
            );
        }
    }

    @Test
    void noTreasureAndNoBundleOutsideOpenWater() {
        int trials = 200_000;
        for (int level = 0; level <= FishingLootConfig.MAX_LUCK_LEVEL; level++) {
            Random random = new Random(0x0E4A_0000L + level);
            int[] categoryCounts = new int[FishingCategory.values().length];
            for (int i = 0; i < trials; i++) {
                FishingLootResult result = FishingLootHandler.roll(level, false, random::nextInt);
                assertFalse(result.hasTreasureBundle());
                assertFalse(result.category() == FishingCategory.TREASURES);
                categoryCounts[result.category().ordinal()]++;
            }
            assertEquals(0, categoryCounts[FishingCategory.TREASURES.ordinal()]);
            int[] weights = FishingProbabilityManager.weightsForLevel(level, false);
            for (FishingCategory category : FishingCategory.values()) {
                double expectedPercent = weights[category.ordinal()] / 100.0;
                double observedPercent = categoryCounts[category.ordinal()] * 100.0 / trials;
                assertEquals(expectedPercent, observedPercent, 0.6);
            }
        }
    }

    @Test
    void treasureBundleIsNeverAttachedToNonTreasureResults() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new FishingLootResult(
                        FishingCategory.FISH,
                        new BundlePlan(
                                java.util.List.of(new ResourceStack(
                                        FishingLootConfig.resources().getFirst(),
                                        FishingLootConfig.resources().getFirst().minCount()
                                )),
                                FishingLootConfig.resources().getFirst().minCount()
                        )
                )
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> new FishingLootResult(FishingCategory.JUNK, new BundlePlan(
                        java.util.List.of(new ResourceStack(
                                FishingLootConfig.resources().getFirst(),
                                FishingLootConfig.resources().getFirst().minCount()
                        )),
                        FishingLootConfig.resources().getFirst().minCount()
                ))
        );
    }
}
