package dev.fishingbundle.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import dev.fishingbundle.loot.FishingCategory;
import dev.fishingbundle.loot.FishingLootConfig;
import dev.fishingbundle.loot.FishingLootHandler;
import dev.fishingbundle.loot.FishingLootResult;
import dev.fishingbundle.loot.FishingLootSettings;
import dev.fishingbundle.loot.FishingRandom;
import java.util.Locale;
import net.fabricmc.fabric.api.permission.v1.PermissionPredicates;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.permissions.PermissionLevel;
import net.minecraft.util.RandomSource;

/**
 * In-game operator command for viewing and tweaking fishing chances.
 *
 * <p>Changes are applied to {@link FishingLootSettings} and last until the
 * server stops or {@code /fishingbundle reset} is run. Access requires the
 * permission node {@code fishingbundle:command/admin}, falling back to
 * {@link PermissionLevel#GAMEMASTERS} (vanilla permission level 2, operators).
 */
public final class FishingBundleCommand {
    private static final int DEFAULT_TEST_ROLLS = 10_000;
    private static final int MAX_TEST_ROLLS = 100_000;
    private static final Identifier PERMISSION = Identifier.fromNamespaceAndPath("fishingbundle", "command/admin");

    private FishingBundleCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
                Commands.literal("fishingbundle")
                        .requires(PermissionPredicates.require(PERMISSION, PermissionLevel.GAMEMASTERS))
                        .executes(context -> show(context.getSource()))
                        .then(Commands.literal("show")
                                .executes(context -> show(context.getSource())))
                        .then(Commands.literal("bundle")
                                .then(Commands.argument("percent", DoubleArgumentType.doubleArg(0.0, 100.0))
                                        .executes(FishingBundleCommand::setBundleChance)))
                        .then(Commands.literal("weights")
                                .then(Commands.argument(
                                                "luck",
                                                IntegerArgumentType.integer(0, FishingLootConfig.MAX_LUCK_LEVEL)
                                        )
                                        .then(Commands.argument("junk", DoubleArgumentType.doubleArg(0.0, 100.0))
                                                .then(Commands.argument(
                                                                "treasures",
                                                                DoubleArgumentType.doubleArg(0.0, 100.0)
                                                        )
                                                        .then(Commands.argument(
                                                                        "fish",
                                                                        DoubleArgumentType.doubleArg(0.0, 100.0)
                                                                )
                                                                .executes(FishingBundleCommand::setWeights))))))
                        .then(Commands.literal("reset")
                                .executes(context -> {
                                    FishingLootSettings.reset();
                                    return success(
                                            context.getSource(),
                                            "Fishing chances reset to defaults: "
                                                    + formatPercent(FishingLootConfig.BUNDLE_CHANCE_BASIS_POINTS)
                                                    + " bundle chance."
                                    );
                                }))
                        .then(Commands.literal("test")
                                .executes(context -> test(context.getSource(), 0, DEFAULT_TEST_ROLLS))
                                .then(Commands.argument(
                                                "luck",
                                                IntegerArgumentType.integer(0, FishingLootConfig.MAX_LUCK_LEVEL)
                                        )
                                        .executes(context -> test(
                                                context.getSource(),
                                                IntegerArgumentType.getInteger(context, "luck"),
                                                DEFAULT_TEST_ROLLS
                                        ))
                                        .then(Commands.argument(
                                                        "rolls",
                                                        IntegerArgumentType.integer(1, MAX_TEST_ROLLS)
                                                )
                                                .executes(context -> test(
                                                        context.getSource(),
                                                        IntegerArgumentType.getInteger(context, "luck"),
                                                        IntegerArgumentType.getInteger(context, "rolls")
                                                )))))
        );
    }

    private static int show(CommandSourceStack source) {
        StringBuilder message = new StringBuilder();
        message.append("Fishing Bundle Overhaul: bundle chance ")
                .append(formatPercent(FishingLootSettings.bundleChanceBasisPoints()))
                .append(" (rolled only after a TREASURES catch).");
        message.append("\nCategory weights in open water:");
        for (int luck = 0; luck <= FishingLootConfig.MAX_LUCK_LEVEL; luck++) {
            int[] weights = FishingLootSettings.categoryWeights(luck);
            message.append("\n luck ").append(luck).append(": junk ")
                    .append(formatPercent(weights[FishingCategory.JUNK.ordinal()]))
                    .append(", treasures ")
                    .append(formatPercent(weights[FishingCategory.TREASURES.ordinal()]))
                    .append(", fish ")
                    .append(formatPercent(weights[FishingCategory.FISH.ordinal()]));
        }
        message.append("\nOutside open water treasures are disabled and junk/fish are renormalized to 100%.");
        return success(source, message.toString());
    }

    private static int setBundleChance(CommandContext<CommandSourceStack> context) {
        double percent = DoubleArgumentType.getDouble(context, "percent");
        try {
            FishingLootSettings.setBundleChancePercent(percent);
        } catch (IllegalArgumentException e) {
            return fail(context.getSource(), e.getMessage());
        }
        return success(
                context.getSource(),
                "Bundle chance set to " + formatPercent(FishingLootSettings.bundleChanceBasisPoints())
                        + " (rolled only after a TREASURES catch)."
        );
    }

    private static int setWeights(CommandContext<CommandSourceStack> context) {
        int luck = IntegerArgumentType.getInteger(context, "luck");
        double junk = DoubleArgumentType.getDouble(context, "junk");
        double treasures = DoubleArgumentType.getDouble(context, "treasures");
        double fish = DoubleArgumentType.getDouble(context, "fish");
        try {
            FishingLootSettings.setCategoryWeightsPercent(luck, junk, treasures, fish);
        } catch (IllegalArgumentException e) {
            return fail(context.getSource(), e.getMessage());
        }
        int[] weights = FishingLootSettings.categoryWeights(luck);
        return success(
                context.getSource(),
                "Luck level " + luck + " weights set: junk "
                        + formatPercent(weights[FishingCategory.JUNK.ordinal()])
                        + ", treasures " + formatPercent(weights[FishingCategory.TREASURES.ordinal()])
                        + ", fish " + formatPercent(weights[FishingCategory.FISH.ordinal()]) + "."
        );
    }

    private static int test(CommandSourceStack source, int luckLevel, int rolls) {
        FishingRandom random = RandomSource.create()::nextInt;
        int[] categoryCounts = new int[FishingCategory.values().length];
        int bundleCount = 0;
        for (int i = 0; i < rolls; i++) {
            FishingLootResult result = FishingLootHandler.roll(luckLevel, true, random);
            categoryCounts[result.category().ordinal()]++;
            if (result.hasTreasureBundle()) {
                bundleCount++;
            }
        }

        int treasures = categoryCounts[FishingCategory.TREASURES.ordinal()];
        StringBuilder message = new StringBuilder();
        message.append("Simulated ").append(rolls)
                .append(" open-water catches at luck level ").append(luckLevel).append(':');
        for (FishingCategory category : FishingCategory.values()) {
            int count = categoryCounts[category.ordinal()];
            message.append("\n ").append(category.name().toLowerCase(Locale.ROOT))
                    .append(": ").append(count)
                    .append(" (").append(formatPercentRounded(count * 100.0 / rolls)).append(')');
        }
        message.append("\n bundles: ").append(bundleCount)
                .append(" (").append(formatPercentRounded(bundleCount * 100.0 / rolls))
                .append(" of all catches");
        if (treasures > 0) {
            message.append(", ").append(formatPercentRounded(bundleCount * 100.0 / treasures))
                    .append(" of TREASURES");
        }
        message.append(')');
        return success(source, message.toString());
    }

    private static int success(CommandSourceStack source, String message) {
        source.sendSuccess(() -> Component.literal(message), false);
        return 1;
    }

    private static int fail(CommandSourceStack source, String message) {
        source.sendFailure(Component.literal(message));
        return 0;
    }

    private static String formatPercent(int basisPoints) {
        return formatPercentRounded(basisPoints / 100.0);
    }

    private static String formatPercentRounded(double percent) {
        return String.format(Locale.ROOT, "%.2f%%", percent);
    }
}
