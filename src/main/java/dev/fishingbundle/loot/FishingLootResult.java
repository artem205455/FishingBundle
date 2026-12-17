package dev.fishingbundle.loot;

/**
 * Result of one fishing loot roll.
 *
 * <p>{@code bundlePlan} is only allowed for a TREASURES catch; the constructor
 * enforces this so a bundle can never be awarded for junk or fish.
 */
public record FishingLootResult(FishingCategory category, BundlePlan bundlePlan) {
    public FishingLootResult {
        if (category == null) {
            throw new IllegalArgumentException("category is required");
        }
        if (bundlePlan != null && category != FishingCategory.TREASURES) {
            throw new IllegalArgumentException("Treasure bundles are only awarded for TREASURES catches");
        }
    }

    public boolean hasTreasureBundle() {
        return this.bundlePlan != null;
    }
}
