package dev.fishingbundle.loot;

import java.util.List;

/**
 * The content plan for one treasure bundle.
 *
 * <p>{@code totalCount} is the number of individual resource units from the
 * separate 5-6 / 7-9 / 10 / 11 distribution; it is not the number of resource
 * types. The constructor enforces a non-empty bundle and that the sum of the
 * planned stacks equals {@code totalCount}.
 */
public record BundlePlan(List<ResourceStack> stacks, int totalCount) {
    public BundlePlan {
        if (stacks == null) {
            throw new IllegalArgumentException("stacks are required");
        }
        stacks = List.copyOf(stacks);
        if (stacks.isEmpty()) {
            throw new IllegalArgumentException("A treasure bundle must not be empty");
        }
        int sum = 0;
        for (ResourceStack stack : stacks) {
            sum += stack.count();
        }
        if (sum != totalCount) {
            throw new IllegalArgumentException(
                    "totalCount " + totalCount + " does not match stack counts " + sum
            );
        }
    }
}
