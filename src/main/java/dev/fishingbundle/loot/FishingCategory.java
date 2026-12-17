package dev.fishingbundle.loot;

/**
 * The three vanilla fishing loot categories.
 *
 * <p>The declaration order is the index used by {@link FishingLootConfig} and
 * {@link FishingProbabilityManager}: JUNK, TREASURES, FISH.
 */
public enum FishingCategory {
    JUNK("junk"),
    TREASURES("treasure"),
    FISH("fish");

    private final String lootTablePath;

    FishingCategory(String lootTablePath) {
        this.lootTablePath = lootTablePath;
    }

    public String lootTablePath() {
        return this.lootTablePath;
    }
}
