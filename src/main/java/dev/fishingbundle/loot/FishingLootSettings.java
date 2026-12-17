package dev.fishingbundle.loot;

/**
 * Runtime-tweakable copy of the fishing probabilities.
 *
 * <p>Every value starts as a copy of {@link FishingLootConfig} and can be changed
 * from the in-game {@code /fishingbundle} command without editing the mod. The
 * defaults stay in the config; {@link #reset()} restores them.
 *
 * <p>All mutating and reading methods are synchronized, and {@link #snapshot()}
 * gives the loot path one consistent view for a whole roll even if the command
 * changes a value at the same time.
 */
public final class FishingLootSettings {
    private static final int CATEGORIES = FishingCategory.values().length;

    private static int bundleChanceBasisPoints = FishingLootConfig.BUNDLE_CHANCE_BASIS_POINTS;
    private static final int[][] categoryWeights = defaultCategoryWeights();

    private FishingLootSettings() {
    }

    private static int[][] defaultCategoryWeights() {
        int[][] defaults = new int[FishingLootConfig.MAX_LUCK_LEVEL + 1][];
        for (int level = 0; level <= FishingLootConfig.MAX_LUCK_LEVEL; level++) {
            defaults[level] = FishingLootConfig.categoryWeights(level);
        }
        return defaults;
    }

    /** Restores every probability to the value from {@link FishingLootConfig}. */
    public static synchronized void reset() {
        bundleChanceBasisPoints = FishingLootConfig.BUNDLE_CHANCE_BASIS_POINTS;
        for (int level = 0; level <= FishingLootConfig.MAX_LUCK_LEVEL; level++) {
            int[] defaults = FishingLootConfig.categoryWeights(level);
            System.arraycopy(defaults, 0, categoryWeights[level], 0, CATEGORIES);
        }
    }

    /** Converts a user-facing percentage (0..100) to basis points, rounding to 0.01%. */
    public static int percentToBasisPoints(double percent) {
        if (!Double.isFinite(percent) || percent < 0.0 || percent > 100.0) {
            throw new IllegalArgumentException(
                    "Percentage must be between 0 and 100, got " + percent
            );
        }
        return (int) Math.round(percent * 100.0);
    }

    public static synchronized int bundleChanceBasisPoints() {
        return bundleChanceBasisPoints;
    }

    public static synchronized double bundleChancePercent() {
        return bundleChanceBasisPoints / 100.0;
    }

    public static synchronized void setBundleChanceBasisPoints(int basisPoints) {
        if (basisPoints < 0 || basisPoints > FishingLootConfig.PROBABILITY_SCALE) {
            throw new IllegalArgumentException(
                    "Bundle chance must be between 0% and 100%, got " + (basisPoints / 100.0) + "%"
            );
        }
        bundleChanceBasisPoints = basisPoints;
    }

    public static synchronized void setBundleChancePercent(double percent) {
        setBundleChanceBasisPoints(percentToBasisPoints(percent));
    }

    /**
     * Category weights for the given Luck of the Sea level, clamped to 0..3.
     * The returned array is a defensive copy in basis points.
     */
    public static synchronized int[] categoryWeights(int luckLevel) {
        int level = FishingProbabilityManager.clampLuckLevel(luckLevel);
        return categoryWeights[level].clone();
    }

    /**
     * Sets all three category percentages for one Luck of the Sea level.
     *
     * @throws IllegalArgumentException if the level is outside 0..3, any value is
     *                                  outside 0..100, or the rounded basis
     *                                  points do not sum to exactly 100%
     */
    public static synchronized void setCategoryWeightsPercent(
            int luckLevel,
            double junkPercent,
            double treasuresPercent,
            double fishPercent
    ) {
        requireLevel(luckLevel);
        int junk = percentToBasisPoints(junkPercent);
        int treasures = percentToBasisPoints(treasuresPercent);
        int fish = percentToBasisPoints(fishPercent);
        int sum = junk + treasures + fish;
        if (sum != FishingLootConfig.PROBABILITY_SCALE) {
            throw new IllegalArgumentException(String.format(
                    java.util.Locale.ROOT,
                    "Category percentages must sum to 100%%, got %.2f%%",
                    sum / 100.0
            ));
        }
        int[] weights = categoryWeights[luckLevel];
        weights[FishingCategory.JUNK.ordinal()] = junk;
        weights[FishingCategory.TREASURES.ordinal()] = treasures;
        weights[FishingCategory.FISH.ordinal()] = fish;
    }

    private static void requireLevel(int luckLevel) {
        if (luckLevel < 0 || luckLevel > FishingLootConfig.MAX_LUCK_LEVEL) {
            throw new IllegalArgumentException(
                    "Luck level must be between 0 and " + FishingLootConfig.MAX_LUCK_LEVEL
                            + ", got " + luckLevel
            );
        }
    }

    /** One consistent copy of the current probabilities for a single roll. */
    public static synchronized Snapshot snapshot() {
        int[][] copy = new int[categoryWeights.length][];
        for (int level = 0; level < categoryWeights.length; level++) {
            copy[level] = categoryWeights[level].clone();
        }
        return new Snapshot(bundleChanceBasisPoints, copy);
    }

    /** Immutable view of the settings taken at the start of a roll. */
    public static final class Snapshot {
        private final int bundleChanceBasisPoints;
        private final int[][] categoryWeights;

        private Snapshot(int bundleChanceBasisPoints, int[][] categoryWeights) {
            this.bundleChanceBasisPoints = bundleChanceBasisPoints;
            this.categoryWeights = categoryWeights;
        }

        public int bundleChanceBasisPoints() {
            return bundleChanceBasisPoints;
        }

        public double bundleChancePercent() {
            return bundleChanceBasisPoints / 100.0;
        }

        /** Defensive copy of the category weights for the clamped luck level. */
        public int[] categoryWeights(int luckLevel) {
            return categoryWeights[FishingProbabilityManager.clampLuckLevel(luckLevel)].clone();
        }
    }
}
