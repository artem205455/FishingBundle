package dev.fishingbundle.loot;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class FishingLootSettingsTest {
    @BeforeEach
    @AfterEach
    void resetToDefaults() {
        FishingLootSettings.reset();
    }

    @Test
    void resetRestoresEveryConfigDefault() {
        FishingLootSettings.setBundleChancePercent(42.0);
        FishingLootSettings.setCategoryWeightsPercent(1, 20.0, 30.0, 50.0);

        FishingLootSettings.reset();

        assertEquals(
                FishingLootConfig.BUNDLE_CHANCE_BASIS_POINTS,
                FishingLootSettings.bundleChanceBasisPoints()
        );
        assertEquals(FishingLootConfig.BUNDLE_CHANCE_PERCENT, FishingLootSettings.bundleChancePercent(), 1.0e-9);
        for (int level = 0; level <= FishingLootConfig.MAX_LUCK_LEVEL; level++) {
            assertArrayEquals(
                    FishingLootConfig.categoryWeights(level),
                    FishingLootSettings.categoryWeights(level),
                    "level " + level
            );
        }
    }

    @Test
    void percentConversionIsExactForConfiguredTables() {
        assertEquals(0, FishingLootSettings.percentToBasisPoints(0.0));
        assertEquals(250, FishingLootSettings.percentToBasisPoints(2.5));
        assertEquals(500, FishingLootSettings.percentToBasisPoints(5.0));
        assertEquals(750, FishingLootSettings.percentToBasisPoints(7.5));
        assertEquals(600, FishingLootSettings.percentToBasisPoints(6.0));
        assertEquals(8650, FishingLootSettings.percentToBasisPoints(86.5));
        assertEquals(1234, FishingLootSettings.percentToBasisPoints(12.34));
        assertEquals(FishingLootConfig.PROBABILITY_SCALE, FishingLootSettings.percentToBasisPoints(100.0));
    }

    @Test
    void invalidPercentagesAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> FishingLootSettings.percentToBasisPoints(-0.01));
        assertThrows(IllegalArgumentException.class, () -> FishingLootSettings.percentToBasisPoints(100.01));
        assertThrows(IllegalArgumentException.class, () -> FishingLootSettings.percentToBasisPoints(Double.NaN));
        assertThrows(
                IllegalArgumentException.class,
                () -> FishingLootSettings.percentToBasisPoints(Double.POSITIVE_INFINITY)
        );
    }

    @Test
    void bundleChanceCanBeSetToAnyValueFromZeroToHundredPercent() {
        FishingLootSettings.setBundleChancePercent(0.0);
        assertEquals(0, FishingLootSettings.bundleChanceBasisPoints());
        assertEquals(0.0, FishingLootSettings.bundleChancePercent(), 1.0e-9);

        FishingLootSettings.setBundleChancePercent(12.5);
        assertEquals(1250, FishingLootSettings.bundleChanceBasisPoints());

        FishingLootSettings.setBundleChancePercent(100.0);
        assertEquals(FishingLootConfig.PROBABILITY_SCALE, FishingLootSettings.bundleChanceBasisPoints());

        assertThrows(IllegalArgumentException.class, () -> FishingLootSettings.setBundleChanceBasisPoints(-1));
        assertThrows(
                IllegalArgumentException.class,
                () -> FishingLootSettings.setBundleChanceBasisPoints(FishingLootConfig.PROBABILITY_SCALE + 1)
        );
        assertThrows(IllegalArgumentException.class, () -> FishingLootSettings.setBundleChancePercent(100.5));
    }

    @Test
    void categoryWeightsRejectInvalidLevelsValuesAndSums() {
        assertThrows(
                IllegalArgumentException.class,
                () -> FishingLootSettings.setCategoryWeightsPercent(-1, 10.0, 5.0, 85.0)
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> FishingLootSettings.setCategoryWeightsPercent(4, 10.0, 5.0, 85.0)
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> FishingLootSettings.setCategoryWeightsPercent(0, -1.0, 6.0, 95.0)
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> FishingLootSettings.setCategoryWeightsPercent(0, 10.0, 5.0, 84.99)
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> FishingLootSettings.setCategoryWeightsPercent(0, 10.0, 5.0, 85.01)
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> FishingLootSettings.setCategoryWeightsPercent(0, Double.NaN, 5.0, 85.0)
        );
        // Failed calls must not modify the stored table.
        assertArrayEquals(new int[] {1000, 500, 8500}, FishingLootSettings.categoryWeights(0));
    }

    @Test
    void customWeightsAffectOnlyTheSelectedLuckLevel() {
        FishingLootSettings.setCategoryWeightsPercent(1, 20.0, 30.5, 49.5);

        assertArrayEquals(new int[] {1000, 500, 8500}, FishingLootSettings.categoryWeights(0));
        assertArrayEquals(new int[] {2000, 3050, 4950}, FishingLootSettings.categoryWeights(1));
        assertArrayEquals(new int[] {500, 700, 8800}, FishingLootSettings.categoryWeights(2));
        assertArrayEquals(new int[] {250, 800, 8950}, FishingLootSettings.categoryWeights(3));

        assertArrayEquals(new int[] {2000, 3050, 4950}, FishingProbabilityManager.weightsForLevel(1));
        assertEquals(20.0, FishingProbabilityManager.probabilityPercent(1, FishingCategory.JUNK), 1.0e-9);
        assertEquals(30.5, FishingProbabilityManager.probabilityPercent(1, FishingCategory.TREASURES), 1.0e-9);
        assertEquals(49.5, FishingProbabilityManager.probabilityPercent(1, FishingCategory.FISH), 1.0e-9);
    }

    @Test
    void closedWaterRenormalizesCustomJunkAndFishToExactlyOneHundredPercent() {
        FishingLootSettings.setCategoryWeightsPercent(0, 25.0, 25.0, 50.0);

        int[] open = FishingProbabilityManager.weightsForLevel(0, true);
        assertArrayEquals(new int[] {2500, 2500, 5000}, open);

        int[] closed = FishingProbabilityManager.weightsForLevel(0, false);
        assertArrayEquals(new int[] {3333, 0, 6667}, closed);
        assertEquals(FishingLootConfig.PROBABILITY_SCALE, FishingProbabilityManager.totalWeight(0, false));
        assertEquals(
                FishingCategory.JUNK,
                FishingProbabilityManager.selectCategory(0, false, 3332)
        );
        assertEquals(
                FishingCategory.FISH,
                FishingProbabilityManager.selectCategory(0, false, 3333)
        );
        assertEquals(
                FishingCategory.FISH,
                FishingProbabilityManager.selectCategory(0, false, 9999)
        );
    }

    @Test
    void zeroTreasureWeightDisablesTreasuresOnlyForThatLevel() {
        FishingLootSettings.setCategoryWeightsPercent(2, 0.0, 0.0, 100.0);

        assertArrayEquals(new int[] {0, 0, 10000}, FishingProbabilityManager.weightsForLevel(2));
        assertEquals(FishingCategory.FISH, FishingProbabilityManager.selectCategory(2, true, 0));
        assertArrayEquals(new int[] {750, 600, 8650}, FishingProbabilityManager.weightsForLevel(1));
        assertArrayEquals(new int[] {250, 800, 8950}, FishingProbabilityManager.weightsForLevel(3));
    }

    @Test
    void outOfRangeLuckStillClampsToTheEdgeTables() {
        FishingLootSettings.setCategoryWeightsPercent(0, 1.0, 4.0, 95.0);
        FishingLootSettings.setCategoryWeightsPercent(3, 1.0, 8.0, 91.0);

        assertArrayEquals(new int[] {100, 400, 9500}, FishingLootSettings.categoryWeights(-5));
        assertArrayEquals(new int[] {100, 800, 9100}, FishingLootSettings.categoryWeights(99));
    }

    @Test
    void snapshotIsIndependentFromLaterChanges() {
        FishingLootSettings.Snapshot snapshot = FishingLootSettings.snapshot();
        FishingLootSettings.setBundleChancePercent(100.0);
        FishingLootSettings.setCategoryWeightsPercent(0, 30.0, 30.0, 40.0);

        assertEquals(
                FishingLootConfig.BUNDLE_CHANCE_BASIS_POINTS,
                snapshot.bundleChanceBasisPoints()
        );
        assertArrayEquals(new int[] {1000, 500, 8500}, snapshot.categoryWeights(0));
        assertArrayEquals(new int[] {3000, 3000, 4000}, FishingLootSettings.categoryWeights(0));
    }
}
