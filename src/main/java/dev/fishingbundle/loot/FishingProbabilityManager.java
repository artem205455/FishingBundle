package dev.fishingbundle.loot;

/**
 * Converts the actual Luck of the Sea enchantment level into the category
 * distribution from the task table.
 *
 * <p>This is the only place where category probabilities are applied. Vanilla's
 * {@code gameplay/fishing} root table is bypassed by the hook, so vanilla luck
 * modifiers are never applied a second time.
 */
public final class FishingProbabilityManager {
    private FishingProbabilityManager() {
    }

    /**
     * Clamps a rod's actual enchantment level to the supported range.
     * A missing enchantment (0) stays the vanilla base distribution; higher
     * command-granted levels use the level III table.
     */
    public static int clampLuckLevel(int luckLevel) {
        return Math.max(0, Math.min(FishingLootConfig.MAX_LUCK_LEVEL, luckLevel));
    }

    /** Category weights (basis points) for open-water fishing. */
    public static int[] weightsForLevel(int luckLevel) {
        return weightsForLevel(luckLevel, true);
    }

    /**
     * Category weights (basis points) for the given luck level.
     *
     * <p>When the hook is not in open water, treasure is unavailable, exactly as
     * with the vanilla {@code in_open_water} loot condition. The remaining junk
     * and fish weights are normalized to exactly 100% so the three categories
     * never exceed 100%.
     */
    public static int[] weightsForLevel(int luckLevel, boolean openWater) {
        return weightsForLevel(FishingLootSettings.categoryWeights(luckLevel), openWater);
    }

    /**
     * Category weights (basis points) from an explicit settings snapshot.
     *
     * <p>When the hook is not in open water, treasure is unavailable, exactly as
     * with the vanilla {@code in_open_water} loot condition. The remaining junk
     * and fish weights are normalized to exactly 100% so the three categories
     * never exceed 100%.
     */
    public static int[] weightsForLevel(
            FishingLootSettings.Snapshot settings,
            int luckLevel,
            boolean openWater
    ) {
        return weightsForLevel(settings.categoryWeights(luckLevel), openWater);
    }

    private static int[] weightsForLevel(int[] weights, boolean openWater) {
        if (openWater) {
            return weights;
        }
        weights[FishingCategory.TREASURES.ordinal()] = 0;
        return normalizeToScale(weights, FishingLootConfig.PROBABILITY_SCALE);
    }

    public static int totalWeight(int luckLevel, boolean openWater) {
        int total = 0;
        for (int weight : weightsForLevel(luckLevel, openWater)) {
            total += weight;
        }
        return total;
    }

    /** Probability in percent (0..100) for a category at the given luck level. */
    public static double probabilityPercent(int luckLevel, FishingCategory category) {
        int[] weights = weightsForLevel(luckLevel);
        return weights[category.ordinal()] / 100.0;
    }

    /**
     * Selects a category from a roll in {@code [0, 10_000)}.
     *
     * @param luckLevel actual Luck of the Sea level (clamped internally)
     * @param openWater whether the bobber is in open water
     * @param roll      basis-point roll (0.01% units)
     */
    public static FishingCategory selectCategory(int luckLevel, boolean openWater, int roll) {
        return selectCategory(FishingLootSettings.snapshot(), luckLevel, openWater, roll);
    }

    /**
     * Selects a category from a roll in {@code [0, 10_000)} using the given
     * settings snapshot, so the category and bundle decisions of one roll see
     * the same table.
     */
    public static FishingCategory selectCategory(
            FishingLootSettings.Snapshot settings,
            int luckLevel,
            boolean openWater,
            int roll
    ) {
        if (roll < 0 || roll >= FishingLootConfig.PROBABILITY_SCALE) {
            throw new IllegalArgumentException(
                    "roll must be in [0, " + FishingLootConfig.PROBABILITY_SCALE + "), got " + roll
            );
        }

        int[] weights = weightsForLevel(settings, luckLevel, openWater);
        int cumulative = 0;
        for (FishingCategory category : FishingCategory.values()) {
            cumulative += weights[category.ordinal()];
            if (roll < cumulative) {
                return category;
            }
        }
        throw new IllegalStateException(
                "Category weights do not cover 100%: total=" + cumulative
        );
    }

    /**
     * Renormalizes non-negative integer weights to {@code scale} using the largest
     * remainder method, so the result always sums exactly to {@code scale}.
     */
    public static int[] normalizeToScale(int[] weights, int scale) {
        if (scale <= 0) {
            throw new IllegalArgumentException("scale must be positive");
        }
        int total = 0;
        for (int weight : weights) {
            if (weight < 0) {
                throw new IllegalArgumentException("weights must be non-negative");
            }
            total += weight;
        }
        if (total <= 0) {
            throw new IllegalArgumentException("At least one weight must be positive");
        }
        if (total == scale) {
            return weights.clone();
        }

        int[] result = new int[weights.length];
        double[] remainders = new double[weights.length];
        int used = 0;
        for (int i = 0; i < weights.length; i++) {
            double exact = (double) weights[i] * scale / total;
            result[i] = (int) Math.floor(exact);
            remainders[i] = exact - result[i];
            used += result[i];
        }

        int missing = scale - used;
        while (missing > 0) {
            int best = -1;
            for (int i = 0; i < weights.length; i++) {
                if (weights[i] == 0) {
                    continue;
                }
                if (best == -1 || remainders[i] > remainders[best]) {
                    best = i;
                }
            }
            if (best == -1) {
                throw new IllegalStateException("Unable to distribute weight remainder");
            }
            result[best]++;
            remainders[best] = -1.0;
            missing--;
        }
        return result;
    }
}
