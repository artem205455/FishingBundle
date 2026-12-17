package dev.fishingbundle.compat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.fishingbundle.loot.BundlePlan;
import dev.fishingbundle.loot.FishingLootConfig;
import dev.fishingbundle.loot.ItemResource;
import dev.fishingbundle.loot.ResourceStack;
import dev.fishingbundle.loot.TreasureBundleGenerator;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.minecraft.SharedConstants;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.BundleItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.BundleContents;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

class MinecraftBundleIntegrationTest {
    @BeforeAll
    static void bootstrapMinecraftRegistries() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();

        // 26.x binds item prototypes from the server resource reload. Bare JVM
        // tests never run that reload, so bind the relevant items explicitly
        // before constructing ItemStacks (otherwise: "Components not bound yet").
        DataComponentMap defaults = DataComponentMap.builder()
                .set(DataComponents.MAX_STACK_SIZE, 64)
                .build();
        for (ItemResource resource : FishingLootConfig.resources()) {
            bindItem(MinecraftItems.itemFor(resource.id()), defaults);
        }
        bindItem(Items.BUNDLE, defaults);
        bindItem(Items.FISHING_ROD, defaults);
    }

    private static void bindItem(Item item, DataComponentMap defaults) {
        Holder.Reference<Item> holder = item.builtInRegistryHolder();
        if (!holder.areComponentsBound()) {
            holder.bindComponents(defaults);
        }
    }

    private static Map<Item, String> allowedItemsById() {
        Map<Item, String> result = new LinkedHashMap<>();
        for (ItemResource resource : FishingLootConfig.resources()) {
            Item item = MinecraftItems.itemFor(resource.id());
            assertNotNull(item, "missing Minecraft item for " + resource.id());
            result.put(item, resource.id());
        }
        return result;
    }

    @Test
    void allConfiguredResourcesMapToMinecraftItems() {
        Map<Item, String> allowed = allowedItemsById();
        assertEquals(FishingLootConfig.resources().size(), allowed.size());

        assertEquals(Items.DIAMOND, MinecraftItems.itemFor("minecraft:diamond"));
        assertEquals(Items.IRON_INGOT, MinecraftItems.itemFor("minecraft:iron_ingot"));
        assertEquals(Items.COPPER_INGOT, MinecraftItems.itemFor("minecraft:copper_ingot"));
        assertEquals(Items.IRON_NUGGET, MinecraftItems.itemFor("minecraft:iron_nugget"));
        assertEquals(Items.KELP, MinecraftItems.itemFor("minecraft:kelp"));
        assertEquals(Items.SUGAR, MinecraftItems.itemFor("minecraft:sugar"));
        assertEquals(Items.GOLD_INGOT, MinecraftItems.itemFor("minecraft:gold_ingot"));
    }

    @Test
    void unknownResourceIdIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> MinecraftItems.itemFor("minecraft:stick"));
        assertThrows(IllegalArgumentException.class, () -> MinecraftItems.itemFor("minecraft:diamond_block"));
        assertThrows(IllegalArgumentException.class, () -> MinecraftItems.itemFor("fishingbundle:not_an_item"));
    }

    @Test
    void unenchantedAndEmptyRodsCorrectlyUseLuckLevelZero() {
        assertEquals(0, LuckOfTheSeaCompat.level(new ItemStack(Items.FISHING_ROD)));
        assertEquals(0, LuckOfTheSeaCompat.level(null));
        assertEquals(0, LuckOfTheSeaCompat.level(ItemStack.EMPTY));
    }

    @Test
    void generatedBundleIsAStandardMinecraftBundleWithAllowedItemsOnly() {
        Map<Item, String> allowed = allowedItemsById();
        for (int seed = 0; seed < 500; seed++) {
            Random random = new Random(seed);
            BundlePlan plan = TreasureBundleGenerator.generate(random::nextInt);
            BundleFillResult fill = MinecraftBundleFactory.create(plan);
            ItemStack bundle = fill.bundle();

            assertFalse(bundle.isEmpty());
            assertEquals(Items.BUNDLE, bundle.getItem());
            assertTrue(bundle.is(Items.BUNDLE));
            assertInstanceOf(BundleItem.class, bundle.getItem());

            BundleContents contents = bundle.get(DataComponents.BUNDLE_CONTENTS);
            assertNotNull(contents, "standard bundle must store DataComponents.BUNDLE_CONTENTS");
            List<ItemStack> bundleItems = BundleContentsCompat.itemCopies(contents);
            assertFalse(bundleItems.isEmpty(), "bundle must not be empty");
            assertEquals(plan.totalCount(), countStacks(bundleItems) + countStacks(fill.overflow()));

            for (ItemStack stack : bundleItems) {
                assertTrue(allowed.containsKey(stack.getItem()), "foreign item inside bundle: " + stack);
            }
            for (ItemStack stack : fill.overflow()) {
                assertTrue(allowed.containsKey(stack.getItem()), "foreign item in overflow: " + stack);
            }
        }
    }

    private static int countStacks(List<ItemStack> stacks) {
        int count = 0;
        for (ItemStack stack : stacks) {
            count += stack.getCount();
        }
        return count;
    }

    @Test
    void bundleCapacityOverflowIsKeptInsteadOfLosingItems() {
        ItemResource gold = FishingLootConfig.resources().stream()
                .filter(resource -> resource.id().equals("minecraft:gold_ingot"))
                .findFirst()
                .orElseThrow();

        List<ResourceStack> stacks = new ArrayList<>();
        for (int i = 0; i < 11; i++) {
            stacks.add(new ResourceStack(gold, gold.maxCount()));
        }
        int plannedTotal = 11 * gold.maxCount();
        assertEquals(66, plannedTotal);
        BundlePlan oversizedPlan = new BundlePlan(stacks, plannedTotal);

        BundleFillResult fill = MinecraftBundleFactory.create(oversizedPlan);
        BundleContents contents = fill.bundle().get(DataComponents.BUNDLE_CONTENTS);
        assertNotNull(contents);
        List<ItemStack> bundleItems = BundleContentsCompat.itemCopies(contents);
        assertFalse(bundleItems.isEmpty());

        int insideBundle = countStacks(bundleItems);
        int overflowCount = countStacks(fill.overflow());
        assertEquals(64, insideBundle, "standard bundle holds 64 weight units");
        assertEquals(2, overflowCount, "the remaining 2 items must be returned as overflow");
        assertEquals(plannedTotal, insideBundle + overflowCount, "capacity handling must not lose items");

        for (ItemStack stack : bundleItems) {
            assertEquals(Items.GOLD_INGOT, stack.getItem());
        }
        for (ItemStack stack : fill.overflow()) {
            assertEquals(Items.GOLD_INGOT, stack.getItem());
        }
    }

    @Test
    void fishingHookAndBundleBytecodeExposeTheRequiredHooks() throws IOException {
        ClassNode hook = readClass("net/minecraft/world/entity/projectile/FishingHook");
        MethodNode retrieve = findMethod(
                hook,
                "retrieve",
                "(Lnet/minecraft/world/item/ItemStack;)I"
        );
        assertNotNull(retrieve, "FishingHook.retrieve(ItemStack) must exist");

        int lootCalls = 0;
        for (var instruction : retrieve.instructions) {
            if (instruction instanceof MethodInsnNode call
                    && call.owner.equals("net/minecraft/world/level/storage/loot/LootTable")
                    && call.name.equals("getRandomItems")
                    && call.desc.equals(
                            "(Lnet/minecraft/world/level/storage/loot/LootParams;)Lit/unimi/dsi/fastutil/objects/ObjectArrayList;"
                    )) {
                lootCalls++;
            }
        }
        assertEquals(1, lootCalls, "the mixin must replace the single vanilla fishing loot call");
        assertNotNull(findMethod(hook, "isOpenWaterFishing", "()Z"));

        ClassNode bundleContents = readClass("net/minecraft/world/item/component/BundleContents");
        assertNotNull(bundleContents);
        ClassNode mutable = readClass("net/minecraft/world/item/component/BundleContents$Mutable");
        assertNotNull(
                findMethod(mutable, "tryInsert", "(Lnet/minecraft/world/item/ItemStack;)I")
        );
        assertNotNull(
                findMethod(mutable, "toImmutable", "()Lnet/minecraft/world/item/component/BundleContents;")
        );

        ClassNode items = readClass("net/minecraft/world/item/Items");
        assertTrue(items.fields.stream().anyMatch(field -> field.name.equals("BUNDLE")));

        ClassNode bundleItem = readClass("net/minecraft/world/item/BundleItem");
        assertNotNull(bundleItem);
    }

    private static ClassNode readClass(String internalName) throws IOException {
        try (InputStream input = MinecraftBundleIntegrationTest.class
                .getClassLoader()
                .getResourceAsStream(internalName + ".class")) {
            assertNotNull(input, "missing Minecraft class " + internalName);
            ClassNode node = new ClassNode();
            new ClassReader(input).accept(node, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            return node;
        }
    }

    private static MethodNode findMethod(ClassNode node, String name, String descriptor) {
        return node.methods.stream()
                .filter(method -> method.name.equals(name) && method.desc.equals(descriptor))
                .findFirst()
                .orElse(null);
    }
}
