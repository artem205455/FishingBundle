package dev.fishingbundle.loot;

import java.util.Objects;

/**
 * A planned stack of one allowed treasure resource.
 *
 * <p>The constructor refuses a count outside the resource's configured range,
 * so "every selected resource count is inside its range" is an invariant of the
 * planned bundle, not only a statistical property.
 */
public record ResourceStack(ItemResource resource, int count) {
    public ResourceStack {
        Objects.requireNonNull(resource, "resource");
        if (count < resource.minCount() || count > resource.maxCount()) {
            throw new IllegalArgumentException(
                    "Count " + count + " is outside " + resource.minCount() + ".." + resource.maxCount()
                            + " for " + resource.id()
            );
        }
    }
}
