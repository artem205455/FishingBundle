package dev.fishingbundle.loot;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;

class TreasureBundleGeneratorTest {
    private static Set<String> allowedIds() {
        Set<String> ids = new HashSet<>();
        for (ItemResource resource : FishingLootConfig.resources()) {
            ids.add(resource.id());
        }
        return ids;
    }

    @Test
    void generatedBundlesAreNeverEmptyAndOnlyUseConfiguredResources() {
        Set<String> allowed = allowedIds();
        Random random = new Random(0xB00B1E5L);
        for (int i = 0; i < 20_000; i++) {
            BundlePlan plan = TreasureBundleGenerator.generate(random::nextInt);
            assertTrue(plan.totalCount() >= 5 && plan.totalCount() <= 11);
            assertFalse(plan.stacks().isEmpty());

            int sum = 0;
            Set<String> seen = new HashSet<>();
            for (ResourceStack stack : plan.stacks()) {
                String id = stack.resource().id();
                assertTrue(allowed.contains(id), "foreign item id: " + id);
                assertTrue(seen.add(id), "resource appears twice: " + id);
                assertTrue(stack.count() >= stack.resource().minCount());
                assertTrue(stack.count() <= stack.resource().maxCount());
                sum += stack.count();
            }
            assertEquals(plan.totalCount(), sum);
        }
    }

    @Test
    void allSevenResourcesCanAppear() {
        Set<String> seen = new HashSet<>();
        Random random = new Random(0xA11F157L);
        for (int i = 0; i < 50_000 && seen.size() < FishingLootConfig.resources().size(); i++) {
            BundlePlan plan = TreasureBundleGenerator.generate(random::nextInt);
            for (ResourceStack stack : plan.stacks()) {
                seen.add(stack.resource().id());
            }
        }
        Set<String> expected = allowedIds();
        assertEquals(expected, seen);
    }

    @Test
    void totalItemCountFollowsTheSeparateDistribution() {
        int trials = 600_000;
        double tolerancePercentagePoints = 0.6;
        Random random = new Random(0x26_2_26_3L);
        int[] countsByTotal = new int[12];

        for (int i = 0; i < trials; i++) {
            int total = TreasureBundleGenerator.rollTotalItemCount(random::nextInt);
            assertTrue(total >= 5 && total <= 11);
            countsByTotal[total]++;
        }

        double[] expectedPercent = {
                0.0, 0.0, 0.0, 0.0, 0.0,
                25.0, 25.0,
                35.0 / 3.0, 35.0 / 3.0, 35.0 / 3.0,
                10.0,
                5.0
        };
        int accounted = 0;
        for (int total = 5; total <= 11; total++) {
            double observed = countsByTotal[total] * 100.0 / trials;
            assertEquals(
                    expectedPercent[total],
                    observed,
                    tolerancePercentagePoints,
                    "observed percent for total " + total
            );
            accounted += countsByTotal[total];
        }
        assertEquals(trials, accounted);

        double group56 = (countsByTotal[5] + countsByTotal[6]) * 100.0 / trials;
        double group79 = (countsByTotal[7] + countsByTotal[8] + countsByTotal[9]) * 100.0 / trials;
        double group10 = countsByTotal[10] * 100.0 / trials;
        double group11 = countsByTotal[11] * 100.0 / trials;
        assertEquals(50.0, group56, tolerancePercentagePoints);
        assertEquals(35.0, group79, tolerancePercentagePoints);
        assertEquals(10.0, group10, tolerancePercentagePoints);
        assertEquals(5.0, group11, tolerancePercentagePoints);
    }

    @Test
    void countGroupBoundariesSelectTheConfiguredRanges() {
        FishingRandom zero = bound -> 0;
        assertEquals(5, TreasureBundleGenerator.totalCountForRoll(0, zero));
        assertEquals(5, TreasureBundleGenerator.totalCountForRoll(4999, zero));
        assertEquals(6, TreasureBundleGenerator.totalCountForRoll(0, bound -> 1));
        assertEquals(7, TreasureBundleGenerator.totalCountForRoll(5000, zero));
        assertEquals(9, TreasureBundleGenerator.totalCountForRoll(8499, bound -> 2));
        assertEquals(10, TreasureBundleGenerator.totalCountForRoll(8500, zero));
        assertEquals(10, TreasureBundleGenerator.totalCountForRoll(9499, zero));
        assertEquals(11, TreasureBundleGenerator.totalCountForRoll(9500, zero));
        assertEquals(11, TreasureBundleGenerator.totalCountForRoll(9999, zero));

        assertThrows(IllegalArgumentException.class, () -> TreasureBundleGenerator.totalCountForRoll(-1, zero));
        assertThrows(
                IllegalArgumentException.class,
                () -> TreasureBundleGenerator.totalCountForRoll(FishingLootConfig.PROBABILITY_SCALE, zero)
        );
    }

    @Test
    void weightedPickUsesWeightsNormalizedAgainstOneHundredTwo() {
        int[] weights = new int[FishingLootConfig.resources().size()];
        for (int i = 0; i < weights.length; i++) {
            weights[i] = FishingLootConfig.resources().get(i).weight();
        }
        int totalWeight = 0;
        for (int weight : weights) {
            totalWeight += weight;
        }
        assertEquals(102, totalWeight);

        int trials = 600_000;
        double tolerancePercentagePoints = 0.5;
        Random random = new Random(0x102_102L);
        int[] counts = new int[weights.length];
        for (int i = 0; i < trials; i++) {
            int roll = random.nextInt(totalWeight);
            int index = TreasureBundleGenerator.pickWeightedIndex(weights, totalWeight, roll);
            counts[index]++;
        }

        for (int i = 0; i < weights.length; i++) {
            double expected = weights[i] * 100.0 / totalWeight;
            double observed = counts[i] * 100.0 / trials;
            assertEquals(
                    expected,
                    observed,
                    tolerancePercentagePoints,
                    "weighted share for " + FishingLootConfig.resources().get(i).id()
            );
        }
    }

    @Test
    void weightedPickRejectsInvalidArguments() {
        int[] weights = {2, 12, 11};
        assertEquals(0, TreasureBundleGenerator.pickWeightedIndex(weights, 25, 0));
        assertEquals(1, TreasureBundleGenerator.pickWeightedIndex(weights, 25, 2));
        assertEquals(2, TreasureBundleGenerator.pickWeightedIndex(weights, 25, 24));
        assertThrows(
                IllegalArgumentException.class,
                () -> TreasureBundleGenerator.pickWeightedIndex(weights, 25, -1)
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> TreasureBundleGenerator.pickWeightedIndex(weights, 25, 25)
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> TreasureBundleGenerator.pickWeightedIndex(new int[] {0, 0}, 0, 0)
        );
    }

    @Test
    void generatedCountsAlwaysStayInsideEachResourceRange() {
        Map<String, Integer> minSeen = new HashMap<>();
        Map<String, Integer> maxSeen = new HashMap<>();
        Random random = new Random(0xAB1E5L);
        for (int i = 0; i < 30_000; i++) {
            BundlePlan plan = TreasureBundleGenerator.generate(random::nextInt);
            for (ResourceStack stack : plan.stacks()) {
                String id = stack.resource().id();
                minSeen.merge(id, stack.count(), Math::min);
                maxSeen.merge(id, stack.count(), Math::max);
            }
        }
        for (ItemResource resource : FishingLootConfig.resources()) {
            assertTrue(minSeen.containsKey(resource.id()), "never generated: " + resource.id());
            assertEquals(resource.minCount(), minSeen.get(resource.id()), "minimum seen for " + resource.id());
            assertEquals(resource.maxCount(), maxSeen.get(resource.id()), "maximum seen for " + resource.id());
        }
    }
}
