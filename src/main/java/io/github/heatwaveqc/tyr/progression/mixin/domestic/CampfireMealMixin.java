package io.github.heatwaveqc.tyr.progression.mixin.domestic;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.heatwaveqc.tyr.progression.runtime.paths.domestic.Kitchen;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Match each campfire output to the hand that actually filled its cooking slot. */
@Mixin(CampfireBlockEntity.class)
abstract class CampfireMealMixin {
    @WrapOperation(method="placeFood",at=@At(value="INVOKE",
            target="Lnet/minecraft/world/item/ItemStack;consumeAndReturn(ILnet/minecraft/world/entity/LivingEntity;)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack tyr$cook(ItemStack stack,int count,LivingEntity actor,Operation<ItemStack> original,@Local(ordinal=1) int index) {
        var data=((CampfireBlockEntity)(Object)this).getPersistentData();
        String key="tyr_progression:cook_"+index;
        if (actor instanceof ServerPlayer p) data.putUUID(key,p.getUUID());
        else data.remove(key);
        return original.call(stack,count,actor);
    }

    @WrapOperation(method="cookTick",at=@At(value="INVOKE",
            target="Lnet/minecraft/world/Containers;dropItemStack(Lnet/minecraft/world/level/Level;DDDLnet/minecraft/world/item/ItemStack;)V"))
    private static void tyr$serve(Level level,double x,double y,double z,ItemStack output,Operation<Void> original,
            @Local(argsOnly=true) CampfireBlockEntity fire,@Local int index,@Local SingleRecipeInput input) {
        String key="tyr_progression:cook_"+index;
        var data=fire.getPersistentData();
        if (level instanceof ServerLevel server && data.hasUUID(key) && server.getPlayerByUUID(data.getUUID(key)) instanceof ServerPlayer p)
            level.getRecipeManager().getRecipeFor(RecipeType.CAMPFIRE_COOKING,input,level)
                    .ifPresent(recipe -> Kitchen.cooked(p,fire.getBlockPos(),output,recipe.id().toString()));
        data.remove(key);
        original.call(level,x,y,z,output);
    }
}
