package dev.fishingbundle.loot;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import org.junit.jupiter.api.Test;

class FishingProbabilityManagerTest {
    private static final int[][] EXPECTED_WEIGHTS = {
            {1000, 500, 8500},
            {750, 600, 8650},
            {500, 700, 8800},
            {250, 800, 8950}
    };

    private static final double[][] EXPECTED_PERCENT = {
            {10.0, 5.0, 85.0},
            {7.5, 6.0, 86.5},
            {5.0, 7.0, 88.0},
            {2.5, 8.0, 89.5}
    };

    @Test
    void categoryTableMatchesSpecificationForEveryLuckLevel() {
        for (int level = 0; level <= FishingLootConfig.MAX_LUCK_LEVEL; level++) {
            int[] weights = FishingProbabilityManager.weightsForLevel(level);
            assertArrayEquals(EXPECTED_WEIGHTS[level], weights, "weights at luck level " + level);

            int total = 0;
            for (FishingCategory category : FishingCategory.values()) {
                int weight = weights[category.ordinal()];
                assertEquals(
                        EXPECTED_PERCENT[level][category.ordinal()],
                        weight / 100.0,
                        1.0e-9,
                        "percent at luck level " + level + " for " + category
                );
                total += weight;
            }
            assertEquals(FishingLootConfig.PROBABILITY_SCALE, total);
            assertEquals(100.0, total / 100.0, 1.0e-9);
        }
    }

    @Test
    void probabilitySumForEveryCategoryIsExactlyOneHundredPercent() {
        for (int level = 0; level <= FishingLootConfig.MAX_LUCK_LEVEL; level++) {
            double sum = 0.0;
            for (FishingCategory category : FishingCategory.values()) {
                sum += FishingProbabilityManager.probabilityPercent(level, category);
            }
            assertEquals(100.0, sum, 1.0e-9, "sum at luck level " + level);
            assertEquals(
                    FishingLootConfig.PROBABILITY_SCALE,
                    FishingProbabilityManager.totalWeight(level, true)
            );
        }
    }

    @Test
    void missingEnchantmentAndOutOfRangeLevelsAreHandledCorrectly() {
        assertArrayEquals(EXPECTED_WEIGHTS[0], FishingProbabilityManager.weightsForLevel(0));
        assertArrayEquals(EXPECTED_WEIGHTS[0], FishingProbabilityManager.weightsForLevel(-7));
        assertArrayEquals(EXPECTED_WEIGHTS[3], FishingProbabilityManager.weightsForLevel(99));
        assertEquals(0, FishingProbabilityManager.clampLuckLevel(-1));
        assertEquals(3, FishingProbabilityManager.clampLuckLevel(4));
    }

    @Test
    void categorySelectionUsesRollIntervalsFromTheTable() {
        for (int level = 0; level <= FishingLootConfig.MAX_LUCK_LEVEL; level++) {
            int[] weights = FishingProbabilityManager.weightsForLevel(level);
            int junkEnd = weights[FishingCategory.JUNK.ordinal()];
            int treasureEnd = junkEnd + weights[FishingCategory.TREASURES.ordinal()];
            int fishEnd = treasureEnd + weights[FishingCategory.FISH.ordinal()];

            assertEquals(FishingCategory.JUNK, FishingProbabilityManager.selectCategory(level, true, 0));
            assertEquals(
                    FishingCategory.JUNK,
                    FishingProbabilityManager.selectCategory(level, true, junkEnd - 1)
            );
            assertEquals(
                    FishingCategory.TREASURES,
                    FishingProbabilityManager.selectCategory(level, true, junkEnd)
            );
            assertEquals(
                    FishingCategory.TREASURES,
                    FishingProbabilityManager.selectCategory(level, true, treasureEnd - 1)
            );
            assertEquals(
                    FishingCategory.FISH,
                    FishingProbabilityManager.selectCategory(level, true, treasureEnd)
            );
            assertEquals(
                    FishingCategory.FISH,
                    FishingProbabilityManager.selectCategory(level, true, fishEnd - 1)
            );
        }
    }

    @Test
    void invalidRollsAreRejected() {
        assertThrows(
                IllegalArgumentException.class,
                () -> FishingProbabilityManager.selectCategory(0, true, -1)
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> FishingProbabilityManager.selectCategory(0, true, FishingLootConfig.PROBABILITY_SCALE)
        );
    }

    @Test
    void openWaterRestrictionRemovesTreasureButKeepsOneHundredPercent() {
        for (int level = 0; level <= FishingLootConfig.MAX_LUCK_LEVEL; level++) {
            int[] weights = FishingProbabilityManager.weightsForLevel(level, false);
            assertEquals(0, weights[FishingCategory.TREASURES.ordinal()]);
            int total = 0;
            for (int weight : weights) {
                assertTrue(weight >= 0);
                total += weight;
            }
            assertEquals(FishingLootConfig.PROBABILITY_SCALE, total);

            int[] observed = new int[FishingCategory.values().length];
            for (int roll = 0; roll < FishingLootConfig.PROBABILITY_SCALE; roll++) {
                FishingCategory selected = FishingProbabilityManager.selectCategory(level, false, roll);
                observed[selected.ordinal()]++;
            }
            assertArrayEquals(weights, observed);
            assertEquals(0, observed[FishingCategory.TREASURES.ordinal()]);
        }
    }

    @Test
    void empiricalDistributionMatchesTheConfiguredTableWithFixedSeed() {
        int trials = 600_000;
        double tolerancePercentagePoints = 0.5;

        for (int level = 0; level <= FishingLootConfig.MAX_LUCK_LEVEL; level++) {
            Random random = new Random(0x5EED_0000L + level);
            int[] counts = new int[FishingCategory.values().length];
            int[] weights = FishingProbabilityManager.weightsForLevel(level);

            for (int i = 0; i < trials; i++) {
                int roll = random.nextInt(FishingLootConfig.PROBABILITY_SCALE);
                FishingCategory category = FishingProbabilityManager.selectCategory(level, true, roll);
                counts[category.ordinal()]++;
            }

            int totalCount = 0;
            for (FishingCategory category : FishingCategory.values()) {
                double expected = weights[category.ordinal()] / 100.0;
                double observed = counts[category.ordinal()] * 100.0 / trials;
                assertEquals(
                        expected,
                        observed,
                        tolerancePercentagePoints,
                        "level " + level + " category " + category
                );
                totalCount += counts[category.ordinal()];
            }
            assertEquals(trials, totalCount);
        }
    }

    @Test
    void normalizingLargeRemainderKeepsExactScale() {
        int[] normalized = FishingProbabilityManager.normalizeToScale(new int[] {1, 1, 1}, 100);
        int sum = 0;
        for (int weight : normalized) {
            sum += weight;
        }
        assertEquals(100, sum);
        assertArrayEquals(new int[] {34, 33, 33}, normalized);
    }
}
