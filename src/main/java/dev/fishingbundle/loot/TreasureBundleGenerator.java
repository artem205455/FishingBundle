package dev.fishingbundle.loot;

import java.util.ArrayList;
import java.util.List;

/**
 * Creates the content of a treasure bundle.
 *
 * <p>Generation order:
 * <ol>
 *   <li>roll the total number of individual items from the separate distribution
 *       (5-6: 50%, 7-9: 35%, 10: 10%, 11: 5%);</li>
 *   <li>fill exactly that total by weighted resource selection (weights 2, 12,
 *       11, 24, 30, 15, 8; they sum to 102 and are normalized at each pick);</li>
 *   <li>each selected resource receives a random count inside its configured
 *       range while the total stays exact.</li>
 * </ol>
 *
 * <p>All picked resources come from {@link FishingLootConfig#RESOURCES}; nothing
 * else can be generated and the result is never empty.
 */
public final class TreasureBundleGenerator {
    private TreasureBundleGenerator() {
    }

    public static BundlePlan generate(FishingRandom random) {
        int totalCount = rollTotalItemCount(random);
        List<ResourceStack> stacks = allocateResources(totalCount, random);
        return new BundlePlan(stacks, totalCount);
    }

    /** Rolls the total item count from the separate count distribution. */
    public static int rollTotalItemCount(FishingRandom random) {
        int roll = random.nextInt(FishingLootConfig.PROBABILITY_SCALE);
        return totalCountForRoll(roll, random);
    }

    /**
     * Maps a count-group roll to the exact total count.
     *
     * <p>For the 5-6 and 7-9 groups a second roll picks uniformly inside the
     * group; the 10 and 11 groups are fixed.
     */
    static int totalCountForRoll(int roll, FishingRandom random) {
        if (roll < 0 || roll >= FishingLootConfig.PROBABILITY_SCALE) {
            throw new IllegalArgumentException(
                    "roll must be in [0, " + FishingLootConfig.PROBABILITY_SCALE + "), got " + roll
            );
        }
        int[] weights = FishingLootConfig.countGroupWeights();
        int[] mins = FishingLootConfig.countGroupMin();
        int[] maxs = FishingLootConfig.countGroupMax();
        int cumulative = 0;
        for (int i = 0; i < weights.length; i++) {
            cumulative += weights[i];
            if (roll < cumulative) {
                int span = maxs[i] - mins[i] + 1;
                return mins[i] + random.nextInt(span);
            }
        }
        throw new IllegalStateException("Count group weights do not cover 100%");
    }

    private static List<ResourceStack> allocateResources(int totalCount, FishingRandom random) {
        List<ItemResource> resources = FishingLootConfig.resources();
        int[] chosen = new int[resources.size()];
        List<Integer> selectedOrder = new ArrayList<>();
        int remaining = totalCount;

        while (remaining > 0) {
            int totalWeight = 0;
            for (int i = 0; i < resources.size(); i++) {
                ItemResource resource = resources.get(i);
                if (canSelect(resource, chosen[i], remaining)) {
                    totalWeight += resource.weight();
                }
            }
            if (totalWeight <= 0) {
                throw new IllegalStateException(
                        "No configured resource can fill the remaining " + remaining + " items"
                );
            }

            int[] eligibleWeights = new int[resources.size()];
            for (int i = 0; i < resources.size(); i++) {
                ItemResource resource = resources.get(i);
                if (canSelect(resource, chosen[i], remaining)) {
                    eligibleWeights[i] = resource.weight();
                }
            }
            int pick = pickWeightedIndex(eligibleWeights, totalWeight, random.nextInt(totalWeight));
            ItemResource resource = resources.get(pick);

            int current = chosen[pick];
            int minAdd = current > 0 ? 1 : resource.minCount();
            int maxAdd = Math.min(resource.maxCount() - current, remaining);
            if (maxAdd < minAdd) {
                throw new IllegalStateException(
                        "Cannot allocate " + resource.id() + ": maxAdd=" + maxAdd + ", minAdd=" + minAdd
                );
            }
            int count = minAdd + random.nextInt(maxAdd - minAdd + 1);
            chosen[pick] += count;
            if (!selectedOrder.contains(pick)) {
                selectedOrder.add(pick);
            }
            remaining -= count;
        }

        List<ResourceStack> stacks = new ArrayList<>(selectedOrder.size());
        for (int index : selectedOrder) {
            stacks.add(new ResourceStack(resources.get(index), chosen[index]));
        }
        return List.copyOf(stacks);
    }

    private static boolean canSelect(ItemResource resource, int currentCount, int remaining) {
        if (currentCount >= resource.maxCount()) {
            return false;
        }
        return currentCount > 0 || resource.minCount() <= remaining;
    }

    /**
     * Weighted pick with explicit normalization against {@code totalWeight}.
     *
     * @param weights     non-negative weights (configured sum is 102 for all resources)
     * @param totalWeight sum of the weights that are eligible for this pick
     * @param roll        value in {@code [0, totalWeight)}
     */
    public static int pickWeightedIndex(int[] weights, int totalWeight, int roll) {
        if (totalWeight <= 0) {
            throw new IllegalArgumentException("totalWeight must be positive");
        }
        if (roll < 0 || roll >= totalWeight) {
            throw new IllegalArgumentException(
                    "roll must be in [0, " + totalWeight + "), got " + roll
            );
        }
        int cumulative = 0;
        for (int i = 0; i < weights.length; i++) {
            cumulative += weights[i];
            if (roll < cumulative) {
                return i;
            }
        }
        throw new IllegalStateException("Weighted pick did not reach its total weight");
    }
}
