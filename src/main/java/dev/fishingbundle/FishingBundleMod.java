package dev.fishingbundle;

import dev.fishingbundle.command.FishingBundleCommand;
import dev.fishingbundle.loot.FishingLootConfig;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Common entry point of Fishing Bundle Overhaul.
 *
 * <p>The fishing hook itself is installed by {@code dev.fishingbundle.mixin.FishingHookMixin}.
 * This initializer validates the single centralized configuration, logs the loaded
 * mechanics and registers the {@code /fishingbundle} command, so there is exactly
 * one active fishing loot handler in the mod.
 */
public final class FishingBundleMod implements ModInitializer {
    public static final String MOD_ID = "fishingbundle";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        FishingLootConfig.validate();
        CommandRegistrationCallback.EVENT.register(
                (dispatcher, buildContext, selection) -> FishingBundleCommand.register(dispatcher)
        );
        LOGGER.info(
                "Fishing Bundle Overhaul loaded: Luck of the Sea tables 0-III, {}% treasure bundle chance",
                FishingLootConfig.BUNDLE_CHANCE_PERCENT
        );
    }
}
