package dev.fishingbundle.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.fishingbundle.compat.FishingHookAccess;
import dev.fishingbundle.compat.FishingLootHook;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Replaces the vanilla root fishing table roll with the mod's single
 * category/bundle decision, while keeping vanilla's sub-table loot generation.
 */
@Mixin(FishingHook.class)
public abstract class FishingHookMixin implements FishingHookAccess {
    @Unique
    private ItemStack fishingbundle$rod;

    @Inject(method = "retrieve", at = @At("HEAD"))
    private void fishingbundle$captureRod(ItemStack rod, CallbackInfoReturnable<Integer> cir) {
        this.fishingbundle$rod = rod;
    }

    @Inject(method = "retrieve", at = @At("RETURN"))
    private void fishingbundle$releaseRod(ItemStack rod, CallbackInfoReturnable<Integer> cir) {
        this.fishingbundle$rod = null;
    }

    @Override
    public ItemStack fishingbundle$getRod() {
        return this.fishingbundle$rod;
    }

    @WrapOperation(
            method = "retrieve",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/storage/loot/LootTable;getRandomItems(Lnet/minecraft/world/level/storage/loot/LootParams;)Lit/unimi/dsi/fastutil/objects/ObjectArrayList;"
            )
    )
    private ObjectArrayList<ItemStack> fishingbundle$overhaulFishingLoot(
            LootTable originalTable,
            LootParams params,
            Operation<ObjectArrayList<ItemStack>> original
    ) {
        return FishingLootHook.resolve((FishingHook) (Object) this, params);
    }
}
