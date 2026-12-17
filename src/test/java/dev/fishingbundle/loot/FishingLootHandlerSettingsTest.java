package dev.fishingbundle.loot;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class FishingLootHandlerSettingsTest {
    @BeforeEach
    @AfterEach
    void resetToDefaults() {
        FishingLootSettings.reset();
    }

    @Test
    void bundleRollUsesTheRuntimeBundleChance() {
        FishingLootSettings.setBundleChanceBasisPoints(0);
        assertFalse(FishingLootHandler.isBundleRollSuccessful(0));
        assertEquals(0.0, FishingLootHandler.bundleChancePercent(), 1.0e-9);

        FishingLootSettings.setBundleChanceBasisPoints(2500);
        assertEquals(25.0, FishingLootHandler.bundleChancePercent(), 1.0e-9);
        assertTrue(FishingLootHandler.isBundleRollSuccessful(2499));
        assertFalse(FishingLootHandler.isBundleRollSuccessful(2500));

        FishingLootSettings.setBundleChanceBasisPoints(FishingLootConfig.PROBABILITY_SCALE);
        assertTrue(FishingLootHandler.isBundleRollSuccessful(9999));
        assertEquals(100.0, FishingLootHandler.bundleChancePercent(), 1.0e-9);
    }

    @Test
    void bundleChanceHundredPercentAlwaysAddsBundleToTreasure() {
        FishingLootSettings.setCategoryWeightsPercent(0, 0.0, 100.0, 0.0);
        FishingLootSettings.setBundleChancePercent(100.0);

        for (int seed = 0; seed < 1000; seed++) {
            FishingLootResult result = FishingLootHandler.roll(0, true, new Random(seed)::nextInt);
            assertEquals(FishingCategory.TREASURES, result.category());
            assertTrue(result.hasTreasureBundle(), "seed " + seed);
        }
    }

    @Test
    void bundleChanceZeroPercentNeverAddsBundle() {
        FishingLootSettings.setCategoryWeightsPercent(0, 0.0, 100.0, 0.0);
        FishingLootSettings.setBundleChancePercent(0.0);

        for (int seed = 0; seed < 1000; seed++) {
            FishingLootResult result = FishingLootHandler.roll(0, true, new Random(seed)::nextInt);
            assertEquals(FishingCategory.TREASURES, result.category());
            assertFalse(result.hasTreasureBundle(), "seed " + seed);
        }
    }

    @Test
    void customCategoryWeightsSteerTheActualCatches() {
        FishingLootSettings.setCategoryWeightsPercent(1, 100.0, 0.0, 0.0);

        for (int seed = 0; seed < 500; seed++) {
            FishingLootResult result = FishingLootHandler.roll(1, true, new Random(seed)::nextInt);
            assertEquals(FishingCategory.JUNK, result.category());
            assertFalse(result.hasTreasureBundle());
        }

        FishingLootSettings.setCategoryWeightsPercent(1, 0.0, 0.0, 100.0);
        for (int seed = 0; seed < 500; seed++) {
            FishingLootResult result = FishingLootHandler.roll(1, true, new Random(seed)::nextInt);
            assertEquals(FishingCategory.FISH, result.category());
        }
    }

    @Test
    void customTableOnlyChangesItsLuckLevel() {
        FishingLootSettings.setCategoryWeightsPercent(0, 100.0, 0.0, 0.0);
        FishingLootSettings.setBundleChancePercent(100.0);

        for (int seed = 0; seed < 500; seed++) {
            FishingLootResult result = FishingLootHandler.roll(0, true, new Random(seed)::nextInt);
            assertEquals(FishingCategory.JUNK, result.category());
            assertFalse(result.hasTreasureBundle());
        }

        // Luck level 3 keeps its default 2.5/8/89.5 table, so catches are
        // mostly fish and a bundle appears only on TREASURES catches.
        int fish = 0;
        int treasureBundles = 0;
        for (int seed = 0; seed < 1000; seed++) {
            FishingLootResult result = FishingLootHandler.roll(3, true, new Random(seed)::nextInt);
            if (result.category() == FishingCategory.FISH) {
                fish++;
            }
            if (result.hasTreasureBundle()) {
                assertEquals(FishingCategory.TREASURES, result.category());
                treasureBundles++;
            }
        }
        assertTrue(fish > 800, "level 3 should still be mostly fish, got " + fish);
        assertTrue(treasureBundles > 0, "level 3 TREASURES catches must be able to carry a bundle");
    }

    @Test
    void statisticalRollsFollowTheTweakedTable() {
        FishingLootSettings.setCategoryWeightsPercent(0, 25.0, 25.0, 50.0);
        FishingLootSettings.setBundleChancePercent(20.0);

        int trials = 400_000;
        Random random = new Random(0x57A7_0000L);
        int[] categories = new int[FishingCategory.values().length];
        int bundles = 0;
        for (int i = 0; i < trials; i++) {
            FishingLootResult result = FishingLootHandler.roll(0, true, random::nextInt);
            categories[result.category().ordinal()]++;
            if (result.hasTreasureBundle()) {
                bundles++;
            }
        }

        assertEquals(25.0, categories[FishingCategory.JUNK.ordinal()] * 100.0 / trials, 1.2);
        assertEquals(25.0, categories[FishingCategory.TREASURES.ordinal()] * 100.0 / trials, 1.2);
        assertEquals(50.0, categories[FishingCategory.FISH.ordinal()] * 100.0 / trials, 1.3);
        double bundledShare = bundles * 100.0 / trials;
        assertEquals(25.0 * 0.20, bundledShare, 0.5);
    }

    @Test
    void resetBringsTheHandlerBackToDefaults() {
        FishingLootSettings.setCategoryWeightsPercent(0, 0.0, 100.0, 0.0);
        FishingLootSettings.setBundleChancePercent(100.0);
        FishingLootSettings.reset();

        assertEquals(5.0, FishingLootHandler.bundleChancePercent(), 1.0e-9);
        assertTrue(FishingLootHandler.isBundleRollSuccessful(499));
        assertFalse(FishingLootHandler.isBundleRollSuccessful(500));

        int trials = 200_000;
        Random random = new Random(0xDEF0_0001L);
        int[] categories = new int[FishingCategory.values().length];
        int bundles = 0;
        for (int i = 0; i < trials; i++) {
            FishingLootResult result = FishingLootHandler.roll(0, true, random::nextInt);
            categories[result.category().ordinal()]++;
            if (result.hasTreasureBundle()) {
                bundles++;
            }
        }
        assertEquals(10.0, categories[FishingCategory.JUNK.ordinal()] * 100.0 / trials, 1.2);
        assertEquals(5.0, categories[FishingCategory.TREASURES.ordinal()] * 100.0 / trials, 1.0);
        assertEquals(85.0, categories[FishingCategory.FISH.ordinal()] * 100.0 / trials, 1.3);
        assertEquals(0.25, bundles * 100.0 / trials, 0.5);
    }

    @Test
    void invalidSnapshotChanceIsRejected() {
        assertThrows(
                IllegalArgumentException.class,
                () -> FishingLootHandler.isBundleRollSuccessful(-1)
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> FishingLootHandler.isBundleRollSuccessful(FishingLootConfig.PROBABILITY_SCALE)
        );
    }
}
