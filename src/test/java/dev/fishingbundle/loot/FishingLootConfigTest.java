package dev.fishingbundle.loot;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class FishingLootConfigTest {
    record ExpectedResource(String id, int min, int max, int weight) {
    }

    private static final List<ExpectedResource> EXPECTED_RESOURCES = List.of(
            new ExpectedResource("minecraft:diamond", 1, 3, 2),
            new ExpectedResource("minecraft:iron_ingot", 1, 6, 12),
            new ExpectedResource("minecraft:copper_ingot", 1, 4, 11),
            new ExpectedResource("minecraft:iron_nugget", 3, 7, 24),
            new ExpectedResource("minecraft:kelp", 2, 5, 30),
            new ExpectedResource("minecraft:sugar", 1, 3, 15),
            new ExpectedResource("minecraft:gold_ingot", 2, 6, 8)
    );

    @Test
    void resourceTableMatchesSpecification() {
        List<ItemResource> resources = FishingLootConfig.resources();
        assertEquals(7, resources.size());
        assertEquals(EXPECTED_RESOURCES.size(), resources.size());

        int weightSum = 0;
        for (int i = 0; i < EXPECTED_RESOURCES.size(); i++) {
            ExpectedResource expected = EXPECTED_RESOURCES.get(i);
            ItemResource actual = resources.get(i);
            assertEquals(expected.id(), actual.id());
            assertEquals(expected.min(), actual.minCount());
            assertEquals(expected.max(), actual.maxCount());
            assertEquals(expected.weight(), actual.weight());
            weightSum += actual.weight();
        }
        assertEquals(102, weightSum);
        assertEquals(FishingLootConfig.RESOURCE_WEIGHT_SUM, weightSum);
    }

    @Test
    void resourceWeightsAreIntentionallyNotRenormalizedToOneHundred() {
        assertEquals(102, FishingLootConfig.RESOURCE_WEIGHT_SUM);
        assertFalse(FishingLootConfig.RESOURCE_WEIGHT_SUM == 100);
        int sum = FishingLootConfig.resources().stream().mapToInt(ItemResource::weight).sum();
        assertEquals(102, sum);
    }

    @Test
    void countDistributionMatchesSpecification() {
        assertArrayEquals(new int[] {5, 7, 10, 11}, FishingLootConfig.countGroupMin());
        assertArrayEquals(new int[] {6, 9, 10, 11}, FishingLootConfig.countGroupMax());
        assertArrayEquals(new int[] {5000, 3500, 1000, 500}, FishingLootConfig.countGroupWeights());

        int weightSum = 0;
        for (int weight : FishingLootConfig.countGroupWeights()) {
            weightSum += weight;
        }
        assertEquals(FishingLootConfig.PROBABILITY_SCALE, weightSum);
    }

    @Test
    void bundleChanceIsFivePercent() {
        assertEquals(500, FishingLootConfig.BUNDLE_CHANCE_BASIS_POINTS);
        assertEquals(5.0, FishingLootConfig.BUNDLE_CHANCE_PERCENT, 1.0e-9);
        assertEquals(5.0, FishingLootHandler.bundleChancePercent(), 1.0e-9);
    }

    @Test
    void configurationValidationPasses() {
        FishingLootConfig.validate();
        assertEquals(3, FishingLootConfig.MAX_LUCK_LEVEL);
        assertEquals(10_000, FishingLootConfig.PROBABILITY_SCALE);
    }

    @Test
    void itemResourceValidatesItsRange() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new ItemResource("minecraft:diamond", 0, 3, 2)
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> new ItemResource("minecraft:diamond", 5, 3, 2)
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> new ItemResource("minecraft:diamond", 1, 3, 0)
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> new ItemResource(" ", 1, 3, 2)
        );
    }

    @Test
    void resourceStackRejectsCountsOutsideRange() {
        ItemResource diamond = FishingLootConfig.resources().getFirst();
        assertTrue(new ResourceStack(diamond, 1).count() == 1);
        assertTrue(new ResourceStack(diamond, 3).count() == 3);
        assertThrows(IllegalArgumentException.class, () -> new ResourceStack(diamond, 0));
        assertThrows(IllegalArgumentException.class, () -> new ResourceStack(diamond, 4));
    }

    @Test
    void bundlePlanRejectsEmptyOrMismatchedTotals() {
        ItemResource diamond = FishingLootConfig.resources().getFirst();
        assertThrows(
                IllegalArgumentException.class,
                () -> new BundlePlan(List.of(), 0)
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> new BundlePlan(List.of(new ResourceStack(diamond, 2)), 3)
        );
    }
}
