package dev.fishingbundle.loot;

import java.util.Objects;

/**
 * One allowed resource entry of the treasure bundle.
 *
 * @param id       registry id of the Minecraft item (for example {@code minecraft:diamond})
 * @param minCount minimum number of individual items when this resource is selected
 * @param maxCount maximum number of individual items when this resource is selected
 * @param weight   relative selection weight (the configured weights sum to 102, not 100)
 */
public record ItemResource(String id, int minCount, int maxCount, int weight) {
    public ItemResource {
        Objects.requireNonNull(id, "id");
        if (id.isBlank()) {
            throw new IllegalArgumentException("Resource id must not be blank");
        }
        if (minCount < 1) {
            throw new IllegalArgumentException("minCount must be >= 1 for " + id);
        }
        if (maxCount < minCount) {
            throw new IllegalArgumentException("maxCount must be >= minCount for " + id);
        }
        if (weight < 1) {
            throw new IllegalArgumentException("weight must be >= 1 for " + id);
        }
    }
}
