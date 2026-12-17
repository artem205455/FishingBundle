package dev.fishingbundle;

import dev.fishingbundle.loot.FishingLootConfig;
import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Common entry point of Fishing Bundle Overhaul.
 *
 * <p>The fishing hook itself is installed by {@code dev.fishingbundle.mixin.FishingHookMixin}.
 * This initializer only validates the single centralized configuration and logs the loaded
 * mechanics, so there is exactly one active fishing loot handler in the mod.
 */
public final class FishingBundleMod implements ModInitializer {
    public static final String MOD_ID = "fishingbundle";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        FishingLootConfig.validate();
        LOGGER.info(
                "Fishing Bundle Overhaul loaded: Luck of the Sea tables 0-III, {}% treasure bundle chance",
                FishingLootConfig.BUNDLE_CHANCE_PERCENT
        );
    }
}
