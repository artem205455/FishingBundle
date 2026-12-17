package dev.fishingbundle.loot;

/**
 * Fixed-range random source used by the pure loot logic.
 *
 * <p>Keeping this tiny interface instead of using Minecraft classes allows every
 * probability rule to be unit-tested with a seeded {@link java.util.Random}.
 */
@FunctionalInterface
public interface FishingRandom {
    /**
     * @param bound exclusive upper bound, must be positive
     * @return a value in {@code [0, bound)}
     */
    int nextInt(int bound);
}
