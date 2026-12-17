package dev.fishingbundle.loot;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Single source of truth for every probability, weight and item range of the mod.
 *
 * <p>All percentages are stored in basis points of a percent: {@code 10_000} is 100.00%.
 * Keeping integer values avoids floating point drift and makes "the sum is exactly 100%"
 * an exact invariant.
 */
public final class FishingLootConfig {
    /** 100.00% expressed in 0.01% steps. */
    public static final int PROBABILITY_SCALE = 10_000;

    /** 5% chance for an additional bundle, evaluated only after a TREASURES catch. */
    public static final int BUNDLE_CHANCE_BASIS_POINTS = 500;

    /** Human-readable form of {@link #BUNDLE_CHANCE_BASIS_POINTS}. */
    public static final double BUNDLE_CHANCE_PERCENT = BUNDLE_CHANCE_BASIS_POINTS / 100.0;

    /**
     * The seven configured resource weights add up to 102 on purpose.
     * The values must not be edited to sum to 100; weighted selection normalizes
     * against the sum of the weights that are eligible for the current pick.
     */
    public static final int RESOURCE_WEIGHT_SUM = 102;

    public static final List<ItemResource> RESOURCES = List.of(
            new ItemResource("minecraft:diamond", 1, 3, 2),
            new ItemResource("minecraft:iron_ingot", 1, 6, 12),
            new ItemResource("minecraft:copper_ingot", 1, 4, 11),
            new ItemResource("minecraft:iron_nugget", 3, 7, 24),
            new ItemResource("minecraft:kelp", 2, 5, 30),
            new ItemResource("minecraft:sugar", 1, 3, 15),
            new ItemResource("minecraft:gold_ingot", 2, 6, 8)
    );

    public static final int MAX_LUCK_LEVEL = 3;

    /**
     * Category weights in basis points, indexed by the actual Luck of the Sea level
     * (0 = no enchantment, 1..3 = enchantment level), then by {@link FishingCategory}.
     *
     * <p>Vanilla base distribution is 10% junk / 5% treasure / 85% fish; the task tables
     * for levels I-III are 7.5/6/86.5, 5/7/88 and 2.5/8/89.5.
     */
    private static final int[][] CATEGORY_WEIGHTS_BY_LUCK = {
            {1000, 500, 8500},
            {750, 600, 8650},
            {500, 700, 8800},
            {250, 800, 8950}
    };

    private static final int[] COUNT_GROUP_MIN = {5, 7, 10, 11};
    private static final int[] COUNT_GROUP_MAX = {6, 9, 10, 11};
    private static final int[] COUNT_GROUP_WEIGHTS = {5000, 3500, 1000, 500};

    private FishingLootConfig() {
    }

    static {
        validate();
    }

    /** Returns a defensive copy of the category weights for the given Luck of the Sea level. */
    public static int[] categoryWeights(int luckLevel) {
        return CATEGORY_WEIGHTS_BY_LUCK[FishingProbabilityManager.clampLuckLevel(luckLevel)].clone();
    }

    public static List<ItemResource> resources() {
        return RESOURCES;
    }

    public static int[] countGroupMin() {
        return COUNT_GROUP_MIN.clone();
    }

    public static int[] countGroupMax() {
        return COUNT_GROUP_MAX.clone();
    }

    public static int[] countGroupWeights() {
        return COUNT_GROUP_WEIGHTS.clone();
    }

    /** Validates every invariant of the centralized configuration. */
    public static void validate() {
        if (BUNDLE_CHANCE_BASIS_POINTS < 0 || BUNDLE_CHANCE_BASIS_POINTS > PROBABILITY_SCALE) {
            throw new IllegalStateException("Bundle chance must be within 0..100%");
        }

        int resourceWeightSum = 0;
        Set<String> ids = new HashSet<>();
        for (ItemResource resource : RESOURCES) {
            if (!ids.add(resource.id())) {
                throw new IllegalStateException("Duplicate treasure resource id: " + resource.id());
            }
            resourceWeightSum += resource.weight();
        }
        if (resourceWeightSum != RESOURCE_WEIGHT_SUM) {
            throw new IllegalStateException(
                    "Resource weights must sum to " + RESOURCE_WEIGHT_SUM + ", got " + resourceWeightSum
            );
        }

        if (CATEGORY_WEIGHTS_BY_LUCK.length != MAX_LUCK_LEVEL + 1) {
            throw new IllegalStateException("There must be one category table per Luck of the Sea level 0..3");
        }
        for (int level = 0; level < CATEGORY_WEIGHTS_BY_LUCK.length; level++) {
            int[] weights = CATEGORY_WEIGHTS_BY_LUCK[level];
            if (weights.length != FishingCategory.values().length) {
                throw new IllegalStateException("Category table for luck level " + level + " has wrong size");
            }
            int sum = 0;
            for (int weight : weights) {
                if (weight < 0) {
                    throw new IllegalStateException("Negative category weight for luck level " + level);
                }
                sum += weight;
            }
            if (sum != PROBABILITY_SCALE) {
                throw new IllegalStateException(
                        "Category weights for luck level " + level + " must sum to " + PROBABILITY_SCALE + ", got " + sum
                );
            }
        }

        if (COUNT_GROUP_MIN.length != COUNT_GROUP_MAX.length
                || COUNT_GROUP_MIN.length != COUNT_GROUP_WEIGHTS.length) {
            throw new IllegalStateException("Count group arrays must have the same size");
        }
        int countWeightSum = 0;
        for (int i = 0; i < COUNT_GROUP_MIN.length; i++) {
            if (COUNT_GROUP_MIN[i] < 1 || COUNT_GROUP_MAX[i] < COUNT_GROUP_MIN[i]) {
                throw new IllegalStateException("Invalid count range at group " + i);
            }
            if (COUNT_GROUP_WEIGHTS[i] < 0) {
                throw new IllegalStateException("Negative count group weight at group " + i);
            }
            countWeightSum += COUNT_GROUP_WEIGHTS[i];
        }
        if (countWeightSum != PROBABILITY_SCALE) {
            throw new IllegalStateException(
                    "Count group weights must sum to " + PROBABILITY_SCALE + ", got " + countWeightSum
            );
        }
    }
}
